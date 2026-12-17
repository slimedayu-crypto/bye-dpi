package dev.luma;

import java.io.*;
import java.net.*;
import java.nio.channels.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** Hints reorder fresh DNS answers. They can never introduce another destination. */
final class Routes {
    static final class Trace {
        final long dnsMs;
        volatile long tcpMs=-1;
        volatile InetAddress connected;
        Trace(long dnsMs) {
            this.dnsMs=dnsMs;
        }
    }

    final Map<String,InetAddress> hints=new ConcurrentHashMap<>();
    final Map<String,Trace> traces=new ConcurrentHashMap<>();
    private final boolean record;
    Routes(boolean record) { this.record=record; }

    private static final class Saved {
        final Object network;
        final Dns dns;
        final boolean ipv6;
        final long expires=Pump.now()+300_000;
        final Map<String,InetAddress> hints;
        Saved(Object network,Dns dns,boolean ipv6,Map<String,InetAddress> hints) {
            this.network=network; this.dns=dns; this.ipv6=ipv6;
            this.hints=new HashMap<>(hints);
        }
    }
    private static volatile Saved saved;
    void remember(Object network,Dns dns,boolean ipv6) {
        saved=new Saved(network,dns,ipv6,hints);
    }

    private Supplier<Object> network;
    static Routes live(Supplier<Object> network) {
        Routes routes=new Routes(false);
        routes.network=network;
        return routes;
    }
    InetAddress hint(String host,Dns dns,boolean v6) {
        if (record) return hints.get(host);
        Saved snapshot=saved;
        if (snapshot==null || network==null || snapshot.expires<=Pump.now() ||
            dns!=snapshot.dns || v6!=snapshot.ipv6) return null;
        InetAddress result=snapshot.hints.get(host);
        return result!=null && snapshot.network.equals(network.get())?result:null;
    }

    static List<InetAddress> order(List<InetAddress> raw,boolean v6,InetAddress preferred) {
        List<InetAddress> sorted=new ArrayList<>();
        for (InetAddress addr:raw) if (Relay.allowed(addr,v6) && !sorted.contains(addr)) sorted.add(addr);
        if (preferred!=null && sorted.remove(preferred)) sorted.add(0,preferred);
        return sorted;
    }

    SocketChannel connect(Relay relay,String host,InetAddress literal,int port) throws IOException {
        long start=Pump.now();
        Dns dns=relay.pump.dns;
        boolean v6=relay.pump.ipv6;
        String key=literal==null?host.toLowerCase(Locale.ROOT):null;
        List<InetAddress> addresses=literal!=null?Collections.singletonList(literal):dns.resolve(key,v6);
        List<InetAddress> options=order(addresses,v6,key!=null && port==443?hint(key,dns,v6):null);
        options.removeIf(addr->addr.isLoopbackAddress() && port==relay.port);
        if (options.isEmpty()) throw new UnknownHostException();
        long tcpStart=Pump.now();
        Trace trace=null;
        if (record && key!=null) {
            trace=new Trace(tcpStart-start);
            traces.put(key,trace);
        }
        SocketChannel result;
        if (options.size()==1) {
            result=relay.openRemote();
            try {
                result.socket().connect(new InetSocketAddress(options.get(0),port),4300);
            } catch (IOException | RuntimeException e) { relay.discard(result); throw e; }
        } else result=race(relay,options,port);
        if (trace!=null) {
            trace.connected=result.socket().getInetAddress();
            trace.tcpMs=Pump.now()-tcpStart;
        }
        return result;
    }

    // A stalled first TCP connect used to block all alternatives for 1600 ms.
    // Race at most two sockets and send application data only on the winner.
    SocketChannel race(Relay relay,List<InetAddress> addresses,int port) throws IOException {
        long end=Pump.now()+4700, next=0;
        Map<SocketChannel,Long> active=new LinkedHashMap<>();
        int index=0;
        SocketChannel winner=null;
        try (Selector selector=Selector.open()) {
            relay.pending.add(selector);
            try {
                while (!relay.closed && Pump.now()<end) {
                    long now=Pump.now();
                    Iterator<Map.Entry<SocketChannel,Long>> it=active.entrySet().iterator();
                    while (it.hasNext()) {
                        Map.Entry<SocketChannel,Long> e=it.next();
                        if (e.getValue()<=now && index<addresses.size()) {
                            it.remove();relay.discard(e.getKey());
                        }
                    }
                    if (active.size()<2 && index<addresses.size() && (active.isEmpty() || now>=next)) {
                        InetSocketAddress dest=new InetSocketAddress(addresses.get(index++),port);
                        SocketChannel channel=relay.openRemote();
                        active.put(channel,now+1600);
                        try {
                            channel.configureBlocking(false);
                            if (channel.connect(dest)) {winner=channel;break;}
                            channel.register(selector,SelectionKey.OP_CONNECT);
                            next=now+150;
                        } catch (IOException ex) {
                            active.remove(channel);relay.discard(channel);next=0;
                        }
                        continue;
                    }
                    if (active.isEmpty()) break;
                    long wake=end;
                    if (index<addresses.size()) {
                        if (active.size()<2) wake=Math.min(wake,next);
                        else wake=Math.min(wake,Collections.min(active.values()));
                    }
                    selector.select(Math.max(1,wake-Pump.now()));
                    for (SelectionKey key:selector.selectedKeys()) {
                        SocketChannel channel=(SocketChannel)key.channel();
                        if (!key.isValid()) continue;
                        try {
                            if (channel.finishConnect()) {winner=channel;break;}
                        } catch (IOException ex) {
                            active.remove(channel);relay.discard(channel);next=0;
                        }
                    }
                    selector.selectedKeys().clear();
                    if (winner!=null) break;
                }
            } finally {
                relay.pending.remove(selector);
                for (SocketChannel c:active.keySet()) if (c!=winner) relay.discard(c);
            }
        }
        if (winner==null) throw new ConnectException();
        return winner;
    }
}
