package dev.luma;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import static java.nio.channels.SelectionKey.*;

/** One selector per session. Each TCP direction has a single pending buffer.
 * Back pressure disables reads until the matching socket accepts that buffer. */
final class Pump implements Closeable {
    interface Flow {
        void handle(SelectionKey key) throws IOException;
        void end();
        long lastUse();
    }
    interface Job { void run() throws IOException; }

    private static final java.util.regex.Pattern HOST=java.util.regex.Pattern.compile("[a-z0-9_.:-]{1,253}");
    final ProxyStats stats=new ProxyStats();
    final Selector selector = Selector.open();
    final Queue<Job> queue = new ConcurrentLinkedQueue<>();
    final Set<Flow> flows = new HashSet<>();
    final AtomicLong up = new AtomicLong(), down = new AtomicLong();
    private final ByteBuffer packet = ByteBuffer.allocate(65536);
    private final Thread thread;
    final Strategy strategy;
    final boolean ipv6, quicOff;
    final Dns dns;
    final Executor executor;
    volatile boolean closed;
    final Consumer<String> failure;
    final int tlsPort;

    Pump(Strategy strategy, boolean ipv6, boolean quicOff, Dns dns, Executor executor,
         int tlsPort, Consumer<String> failure) throws IOException {
        this.strategy=strategy;
        this.ipv6=ipv6;
        this.quicOff=quicOff;
        this.dns=dns;
        this.executor=executor;
        this.failure=failure;
        this.tlsPort=tlsPort;
        thread = new Thread(this::loop, "Luma traffic");
        thread.start();
    }

    synchronized void post(Job job) throws IOException {
        if (closed) throw new IOException("Stopped");
        queue.offer(job);
        selector.wakeup();
    }

    static long now() { return System.nanoTime()/1_000_000L; }

    private void loop() {
        long sweep = now();
        try {
            while (!closed || !queue.isEmpty()) {
                for (Job job; (job=queue.poll())!=null;) {
                    try { job.run(); } catch (IOException | RuntimeException ignored) {}
                }
                if (closed) break;
                selector.select(10000);
                for (SelectionKey key : selector.selectedKeys()) {
                    if (!key.isValid()) continue;
                    Flow f = (Flow)key.attachment();
                    try { f.handle(key); } catch (IOException | RuntimeException e) { f.end(); }
                }
                selector.selectedKeys().clear();
                long time = now();
                if (time-sweep>=10000) {
                    sweep=time;
                    for (Flow f:new ArrayList<>(flows)) {
                        if (time-f.lastUse() > (f instanceof Tcp ? 900000L : 180000L)) f.end();
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            if (!closed) failure.accept("Ошибка передачи данных");
        } finally {
            for (Flow f:new ArrayList<>(flows)) f.end();
            closeQuietly(selector);
        }
    }

    static void closeQuietly(Closeable c) {
        if (c!=null) try { c.close(); } catch (IOException ignored) {}
    }

    @Override public void close() {
        synchronized (this) { closed=true; selector.wakeup(); }
        if (thread!=Thread.currentThread()) {
            try { thread.join(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    final class Tcp implements Flow {
        final SocketChannel local, remote;
        SelectionKey client, server;
        ByteBuffer uploading, downloading;
        boolean inspect, localEof, remoteEof, responded;
        long touched = now();
        Tcp(SocketChannel local, SocketChannel remote, int port) {
            this.local=local;
            this.remote=remote;
            inspect=port==tlsPort && strategy!=Strategy.PLAIN;
        }
        void start() {
            try {
                if (closed || flows.size()>=256) { end(); return; }
                client=local.configureBlocking(false).register(selector,OP_READ,this);
                server=remote.configureBlocking(false).register(selector,OP_READ,this);
                flows.add(this);
                stats.tcp.incrementAndGet();
            } catch (IOException | RuntimeException e) { end(); }
        }
        @Override public long lastUse() { return touched; }
        @Override public void end() {
            flows.remove(this);
            closeQuietly(local);
            closeQuietly(remote);
        }

        @Override public void handle(SelectionKey key) throws IOException {
            if (key.isReadable()) read(key==client);
            if (key.isValid() && key.isWritable()) flush(key==server);
        }

        void read(boolean outbound) throws IOException {
            ByteBuffer b = outbound ? uploading : downloading;
            if (b==null) b = ByteBuffer.allocate(outbound?20480:32768);
            int n=(outbound?local:remote).read(b);
            if (n==0) return;
            touched=now();
            SelectionKey from = outbound?client:server;
            if (n<0) {
                if (outbound) localEof=true; else remoteEof=true;
                from.interestOps(from.interestOps() & ~OP_READ);
                if (b.position()==0) { finish(outbound); return; }
            } else (outbound?up:down).addAndGet(n);
            if (!outbound && n>0 && !responded) {responded=true;stats.replies.incrementAndGet();}
            if (outbound && inspect) {
                int need=strategy.needed(b);
                if (need==0 && n>=0) { uploading=b; return; }
                b = strategy.frame(b,need==0?-1:need);
                inspect=false;
            } else b.flip();
            if (outbound) uploading=b; else downloading=b;
            from.interestOps(from.interestOps() & ~OP_READ);
            flush(outbound);
        }

        void finish(boolean outbound) throws IOException {
            (outbound?remote:local).shutdownOutput();
            if (localEof && remoteEof) end();
        }

        void flush(boolean outbound) throws IOException {
            ByteBuffer b = outbound?uploading:downloading;
            SelectionKey dest = outbound?server:client, from = outbound?client:server;
            if ((outbound?remote:local).write(b)>0) touched=now();
            if (b.hasRemaining()) {
                dest.interestOps(dest.interestOps()|OP_WRITE);
            } else {
                dest.interestOps(dest.interestOps() & ~OP_WRITE);
                // Reuse large buffers, discard one-off small TLS frames.
                if (b.capacity()<16389) uploading=null;
                else b.clear();
                if (outbound?localEof:remoteEof) finish(outbound);
                else from.interestOps(from.interestOps()|OP_READ);
            }
        }
    }

    final class Udp implements Flow {
        final SocketChannel control;
        final DatagramChannel local, remote;
        final Map<InetSocketAddress,Boolean> targets = new LinkedHashMap<>();
        InetSocketAddress owner;
        UdpNames names;
        long touched=now();

        Udp(SocketChannel control,DatagramChannel local,DatagramChannel remote) {
            this.control=control; this.local=local; this.remote=remote;
        }
        void start() {
            try {
                if (closed || flows.size()>=256) { end(); return; }
                for (SelectableChannel c:new SelectableChannel[]{local,remote,control})
                    c.configureBlocking(false).register(selector,OP_READ,this);
                flows.add(this);
            } catch (IOException | RuntimeException e) { end(); }
        }
        @Override public long lastUse() { return touched; }
        @Override public void end() {
            flows.remove(this);
            closeQuietly(local); closeQuietly(remote); closeQuietly(control);
        }

        @Override public void handle(SelectionKey key) throws IOException {
            if (key.channel()==control) { end(); return; }
            boolean outgoing=key.channel()==local;
            packet.clear();
            if (!outgoing) packet.position(22);
            InetSocketAddress from=(InetSocketAddress)((DatagramChannel)key.channel()).receive(packet);
            if (from==null) return;
            touched=now();
            packet.flip();
            if (!outgoing) {
                if (!targets.containsKey(from)) return;
                packet.position(22);
                stats.udpReplies.incrementAndGet();
                down.addAndGet(packet.remaining());
                reply(from,packet);
                return;
            }
            if (!from.getAddress().isLoopbackAddress() || (owner!=null && !owner.equals(from))) return;
            if (packet.remaining()<4 || packet.getShort()!=0 || packet.get()!=0) {
                stats.dropped.incrementAndGet();return;
            }
            int type=packet.get()&255;
            int length=type==1?4:type==4?16:type==3 && packet.hasRemaining()?packet.get()&255:0;
            if (length==0 || packet.remaining()<length+2) {stats.dropped.incrementAndGet();return;}
            byte[] raw=new byte[length];
            packet.get(raw);
            int port=packet.getShort()&65535;
            if (port==0) {stats.dropped.incrementAndGet();return;}
            if (owner==null) owner=from;
            if (quicOff && port==443) {stats.quicBlocked.incrementAndGet();return;}
            if (type==3) {
                String name=new String(raw,StandardCharsets.US_ASCII).toLowerCase(Locale.ROOT);
                if (!HOST.matcher(name).matches()) {stats.dropped.incrementAndGet();return;}
                if (names==null) names=new UdpNames(Pump.this,this);
                names.send(name,port,packet);
            } else forward(InetAddress.getByAddress(raw),port,packet);
        }

        void forward(InetAddress addr,int port,ByteBuffer payload) throws IOException {
            if (!ipv6 && addr instanceof Inet6Address) {stats.ipv6Blocked.incrementAndGet();return;}
            if (!Relay.allowed(addr,ipv6) || (addr.isLoopbackAddress() &&
                    (port==local.socket().getLocalPort() || port==remote.socket().getLocalPort()))) {
                stats.dropped.incrementAndGet();return;
            }
            InetSocketAddress dst = new InetSocketAddress(addr,port);
            if (port==53 && dns!=Dns.SYSTEM && Dns.GATEWAY.equals(addr.getHostAddress())) {
                byte[] body = new byte[payload.remaining()];
                payload.get(body);
                up.addAndGet(body.length);
                try {
                    executor.execute(()->{
                        try {
                            byte[] answer=dns.exchange(body);
                            post(()->{ if (flows.contains(this)) reply(dst,ByteBuffer.wrap(answer)); });
                        } catch (IOException ignored) {}
                    });
                } catch (RejectedExecutionException ignored) {}
                return;
            }
            int size=payload.remaining();
            try {
                if (remote.send(payload,dst)!=size) {stats.dropped.incrementAndGet();return;}
            } catch (IOException e) {stats.dropped.incrementAndGet();return;}
            targets.remove(dst);
            if (targets.size()>=64) targets.remove(targets.keySet().iterator().next());
            targets.put(dst,true);
            up.addAndGet(size);
            stats.udp.incrementAndGet();
        }

        void reply(InetSocketAddress from, ByteBuffer b) throws IOException {
            byte[] ip=from.getAddress().getAddress();
            int prefix=6+ip.length;
            if (b.remaining()+prefix>65507) return;
            int start;
            if (b==packet) start=22-prefix;
            else { packet.clear(); packet.position(prefix); packet.put(b); packet.flip(); start=0; }
            packet.position(start);
            packet.putShort((short)0).put((byte)0).put((byte)(ip.length==4?1:4)).put(ip).putShort((short)from.getPort());
            packet.position(start);
            local.send(packet,owner);
        }
    }
}
