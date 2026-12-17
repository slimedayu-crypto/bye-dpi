package dev.luma;

import java.io.*;
import java.net.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Loopback-only SOCKS5 listener. Only the handshake and name lookup use workers. */
final class Relay implements Closeable {
    static final String LOOP="127.0.0.1";
    private final ServerSocketChannel listener;
    private final Set<Closeable> pending = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(12,12,10,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(96), r -> new Thread(r,"Luma setup"));
    final Pump pump;
    final String password;
    final int port;
    private volatile boolean closed;

    Relay(int port, String password, Strategy strategy, boolean v6, boolean blockQuic,
          Dns dns, int tlsPort, Consumer<String> failure) throws IOException {
        this.password=password;
        workers.allowCoreThreadTimeOut(true);
        listener=ServerSocketChannel.open();
        try {
            listener.bind(new InetSocketAddress(LOOP,port),128);
            this.port=listener.socket().getLocalPort();
            pump=new Pump(strategy,v6,blockQuic,dns,workers,tlsPort,failure);
        } catch (IOException e) {
            listener.close();
            throw e;
        }
        new Thread(()->{
            try {
                while (!closed) {
                    SocketChannel c=listener.accept();
                    pending.add(c);
                    try { workers.execute(()->setup(c)); }
                    catch (RejectedExecutionException e) { discard(c); }
                }
            } catch (IOException e) { if (!closed) failure.accept("SOCKS5 остановлен"); }
        },"Luma accept").start();
    }

    @Override public void close() {
        closed=true;
        Pump.closeQuietly(listener);
        workers.shutdownNow();
        for (Closeable c:pending) discard(c);
        pump.close();
    }

    void discard(Closeable c) {
        if (c!=null) { pending.remove(c); Pump.closeQuietly(c); }
    }

    static boolean allowed(InetAddress addr,boolean ipv6) {
        return (ipv6 || addr instanceof Inet4Address) && !addr.isAnyLocalAddress()
                && !addr.isMulticastAddress() && !addr.isLinkLocalAddress();
    }

    private static byte[] read(DataInputStream in,int len) throws IOException {
        byte[] b = new byte[len];
        in.readFully(b);
        return b;
    }
    private static byte[] readString(DataInputStream in) throws IOException {
        return read(in,in.readUnsignedByte());
    }

    private boolean authenticate(DataInputStream in, OutputStream out) throws IOException {
        if (in.readUnsignedByte()!=5) return false;
        byte method=(byte)(password==null?0:2);
        boolean offered=false;
        for (byte m:readString(in)) if (m==method) offered=true;
        out.write(new byte[]{5,offered?method:(byte)255});
        if (!offered || method==0) return offered;
        if (in.readUnsignedByte()!=1) return false;
        byte[] user=readString(in), pass=readString(in);
        boolean ok=Arrays.equals(user,new byte[]{'l','u','m','a'}) &&
                MessageDigest.isEqual(pass,password.getBytes(StandardCharsets.UTF_8));
        out.write(new byte[]{1,(byte)(ok?0:1)});
        return ok;
    }

    private static void reply(OutputStream out,int status,int port) throws IOException {
        out.write(new byte[]{5,(byte)status,0,1,127,0,0,1,(byte)(port>>8),(byte)port});
    }

    private void setup(SocketChannel c) {
        SocketChannel r=null;
        DatagramChannel local=null,remote=null;
        boolean answered=false, transferred=false;
        try {
            if (closed) return;
            Socket sock=c.socket();
            sock.setTcpNoDelay(true);
            sock.setSoTimeout(6000);
            DataInputStream in=new DataInputStream(sock.getInputStream());
            OutputStream out=sock.getOutputStream();
            if (!authenticate(in,out) || in.readUnsignedByte()!=5) return;
            int cmd=in.readUnsignedByte();
            if (in.readUnsignedByte()!=0) return;
            int type=in.readUnsignedByte();
            String name=null;
            InetAddress ip=null;
            if (type==3) name=new String(readString(in),StandardCharsets.US_ASCII);
            else if (type==1 || type==4) ip=InetAddress.getByAddress(read(in,type==1?4:16));
            else { reply(out,8,0); return; }
            int dst=in.readUnsignedShort();
            if (cmd==3) {
                local=DatagramChannel.open();
                local.bind(new InetSocketAddress(LOOP,0));
                remote=DatagramChannel.open();
                remote.bind(new InetSocketAddress(0));
                reply(out,0,local.socket().getLocalPort());
                answered=true;
                pump.post(pump.new Udp(c,local,remote)::start);
                transferred=true;
                return;
            }
            if (cmd!=1 || dst==0) { reply(out,7,0); return; }
            if (ip!=null && dst==53 && pump.dns!=Dns.SYSTEM && Dns.GATEWAY.equals(ip.getHostAddress())) {
                reply(out,0,0);
                answered=true;
                byte[] response=pump.dns.exchange(read(in,in.readUnsignedShort()));
                new DataOutputStream(out).writeShort(response.length);
                out.write(response);
                return;
            }
            List<InetAddress> addresses=ip!=null?Collections.singletonList(ip):pump.dns.resolve(name,pump.ipv6);
            long until=Pump.now()+4700;
            for (InetAddress address:addresses) {
                if (closed || Pump.now()>=until) break;
                if (!allowed(address,pump.ipv6) || address.isLoopbackAddress() && dst==port) continue;
                r=SocketChannel.open();
                pending.add(r);
                try {
                    r.socket().setTcpNoDelay(true);
                    r.socket().connect(new InetSocketAddress(address,dst),
                            (int)Math.max(1,Math.min(until-Pump.now(),addresses.size()>1?1600:4300)));
                    break;
                } catch (IOException e) { discard(r); r=null; }
            }
            if (r==null) { reply(out,4,0); return; }
            reply(out,0,r.socket().getLocalPort());
            answered=true;
            pump.post(pump.new Tcp(c,r,dst)::start);
            transferred=true;
        } catch (IOException | RuntimeException ignored) {
            if (!answered) try { reply(c.socket().getOutputStream(),1,0); } catch (Exception ignore) {}
        } finally {
            if (!transferred) {
                discard(c); discard(r);
                Pump.closeQuietly(local); Pump.closeQuietly(remote);
            } else {
                pending.remove(c);
                if (r!=null) pending.remove(r);
            }
        }
    }
}
