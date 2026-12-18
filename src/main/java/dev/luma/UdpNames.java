package dev.luma;

import java.io.IOException;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.RejectedExecutionException;

/** Per UDP association. The selector owns all state, workers only resolve names. */
final class UdpNames {
    private static final class Packet {
        final int port;
        final byte[] data;
        Packet(int port,ByteBuffer b) {this.port=port; data=new byte[b.remaining()];b.get(data);}
    }
    private static final class Entry {
        InetAddress address;
        long expires;
        final List<Packet> queue=new ArrayList<>();
    }
    private final Pump pump;
    private final Pump.Udp flow;
    private final Map<String,Entry> entries=new LinkedHashMap<>();
    private int pending, bytes;
    UdpNames(Pump pump,Pump.Udp flow) {this.pump=pump;this.flow=flow;}

    void send(String name,int port,ByteBuffer payload) throws IOException {
        long now=Pump.now();
        Entry entry=entries.get(name);
        if (entry!=null && entry.expires>now) {
            if (entry.address!=null) flow.forward(entry.address,port,payload);
            else pump.stats.dropped.incrementAndGet();
            return;
        }
        if (pending>=32 || bytes+payload.remaining()>131072) {
            pump.stats.dropped.incrementAndGet();
            return;
        }
        if (entry!=null && !entry.queue.isEmpty()) { enqueue(entry,port,payload); return; }
        if (entries.size()>=64) {
            for (Iterator<Entry> it=entries.values().iterator();it.hasNext();) {
                if (it.next().queue.isEmpty()) {it.remove();break;}
            }
        }
        Entry fresh=new Entry();
        entries.put(name,fresh);
        enqueue(fresh,port,payload);
        try {
            pump.executor.execute(()->{
                InetAddress first=null;
                try {
                    List<InetAddress> options=Routes.order(pump.dns.resolve(name,pump.ipv6),pump.ipv6,null);
                    if (!options.isEmpty()) first=options.get(0);
                } catch (IOException | RuntimeException ignored) {}
                InetAddress result=first;
                try {pump.post(()->complete(fresh,result));} catch (IOException ignored) {}
            });
        } catch (RejectedExecutionException e) {complete(fresh,null);}
    }

    private void enqueue(Entry entry,int port,ByteBuffer payload) {
        pending++; bytes+=payload.remaining();
        entry.queue.add(new Packet(port,payload));
    }
    private void complete(Entry entry,InetAddress result) {
        if (!pump.flows.contains(flow)) return;
        entry.address=result;
        entry.expires=Pump.now()+(result==null?2000:30000);
        if (result==null) pump.stats.dnsErrors.incrementAndGet();
        for (Packet packet:entry.queue) {
            pending--; bytes-=packet.data.length;
            if (result==null) {pump.stats.dropped.incrementAndGet();continue;}
            try {flow.forward(result,packet.port,ByteBuffer.wrap(packet.data));}
            catch (IOException | RuntimeException e) {pump.stats.dropped.incrementAndGet();}
        }
        entry.queue.clear();
    }
}
