package dev.luma;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.net.ssl.*;

final class Trial {
    static final int LIMIT=8, GOAL=200;
    static final String[][] APPS={
        {"TikTok","www.tiktok.com","com.zhiliaoapp.musically","com.ss.android.ugc.trill"},
        {"YouTube","www.youtube.com","com.google.android.youtube"},
        {"Telegram","web.telegram.org","org.telegram.messenger"},
        {"Instagram","www.instagram.com","com.instagram.android"},
        {"Discord","discord.com","com.discord"},
        {"WhatsApp","web.whatsapp.com","com.whatsapp"},
        {"Twitch","www.twitch.tv","tv.twitch.android.app"},
        {"Reddit","www.reddit.com","com.reddit.frontpage"}
    };

    static String domain(String raw) {
        String value=raw.trim().toLowerCase(Locale.ROOT).replaceFirst("^https?://","");
        int slash=value.indexOf('/');
        if (slash>=0) value=value.substring(0,slash);
        String idn=IDN.toASCII(value,IDN.USE_STD3_ASCII_RULES);
        if (idn.length()>253 || !idn.matches("([a-z0-9-]+\\.)+[a-z][a-z0-9-]+") ||
                idn.endsWith(".local") || idn.endsWith(".localhost")) throw new IllegalArgumentException();
        return idn;
    }

    static final class Score {
        final Strategy strategy;
        final List<Integer> samples=new ArrayList<>();
        int rounds, attempts;
        final StringBuilder log=new StringBuilder(),series=new StringBuilder();
        Score(Strategy strategy) { this.strategy=strategy; }
        int successes() { return samples.size(); }
        int p(int percent) {
            if (samples.isEmpty()) return Integer.MAX_VALUE;
            List<Integer> sorted=new ArrayList<>(samples);
            Collections.sort(sorted);
            return sorted.get((sorted.size()*percent+99)/100-1);
        }
        int rate() { return attempts==0?0:successes()*100/attempts; }
        boolean confirmed() { return rounds>=3 && rate()==100; }
        String summary() {
            return successes()+"/"+attempts+"  ·  "+(samples.isEmpty()?"нет ответа 2xx":
                "медиана "+p(50)+" мс  ·  p90 "+p(90)+" мс");
        }
    }

    static final Comparator<Score> RANK=Comparator
            .comparingInt((Score s)->s.confirmed()?0:1)
            .thenComparingInt(s->-s.rate())
            .thenComparingInt(s->-s.rounds)
            .thenComparingInt(s->s.p(90))
            .thenComparingInt(s->s.p(50));

    static final int ALL=(1<<Strategy.values().length)-1;
    final List<Strategy> profiles=new ArrayList<>();
    final List<String> targets;
    interface Probe { Sample request(String host, Relay relay); }
    private final Probe check;
    final boolean ipv6;
    final Dns dns;
    final Consumer<String> progress;
    final ExecutorService pool=Executors.newFixedThreadPool(4);
    final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
    final Set<Socket> active=ConcurrentHashMap.newKeySet();
    volatile boolean cancelled;

    Trial(Collection<String> targets,boolean ipv6,Dns dns,int enabled,Consumer<String> progress,Probe probe) {
        for (Strategy s:Strategy.values()) if ((enabled & (1<<s.ordinal()))!=0) profiles.add(s);
        if (profiles.isEmpty()) throw new IllegalArgumentException();
        check=probe==null?this::measure:probe;
        if (targets.isEmpty() || targets.size()>LIMIT) throw new IllegalArgumentException();
        this.targets=new ArrayList<>(targets);
        this.ipv6=ipv6; this.dns=dns; this.progress=progress;
    }

    void cancel() {
        cancelled=true;
        for (Socket s:active) Pump.closeQuietly(s);
    }

    List<Score> run() throws Exception {
        List<Score> all=new ArrayList<>();
        try {
            for (Strategy s:profiles) {
                Score score=new Score(s);
                round(score, (all.size()+1)+" из "+profiles.size());
                all.add(score);
            }
            all.sort(RANK);
            int finalists=0;
            for (Score score:all) {
                if (score.successes()==0 || score.strategy==Strategy.PLAIN) continue;
                if (++finalists>2) break;
                for (int i=2;i<=3;i++) round(score,"Повтор "+i+" из 3");
            }
            all.sort(RANK);
            return all;
        } finally { pool.shutdownNow(); timer.shutdownNow(); }
    }

    private void round(Score score,String step) throws Exception {
        if (cancelled) throw new CancellationException();
        progress.accept(step+"  ·  "+score.strategy.title);
        String password=UUID.randomUUID().toString();
        try (Relay r=new Relay(0,password,score.strategy,ipv6,false,dns,443,x->cancel())) {
            List<Future<Sample>> jobs=new ArrayList<>();
            for (String host:targets) jobs.add(pool.submit(()->cancelled?null:check.request(host,r)));
            for (int i=0;i<jobs.size();i++) {
                Sample s=jobs.get(i).get();
                if (cancelled) throw new CancellationException();
                score.attempts++;
                if (s.ok) score.samples.add(s.elapsed);
                score.series.append(!s.ok?'-':s.elapsed<=GOAL?'+':'~');
                score.log.append(targets.get(i)).append("  ·  ").append(s.status).append("  ·  ")
                        .append(s.elapsed).append(" мс\n");
            }
            score.rounds++;
        }
    }

    static final class Sample {
        final int elapsed;
        final String status;
        final boolean ok;
        Sample(long start, String status, boolean ok) {
            elapsed=(int)(Pump.now()-start); this.status=status; this.ok=ok;
        }
    }

    static void login(Socket socket, String password, String host) throws IOException {
        DataInputStream in=new DataInputStream(socket.getInputStream());
        DataOutputStream out=new DataOutputStream(socket.getOutputStream());
        out.write(new byte[]{5,1,2});
        if (in.readUnsignedShort()!=1282) throw new IOException("SOCKS5");
        out.write(new byte[]{1,4,'l','u','m','a'});
        out.writeByte(password.length()); out.writeBytes(password);
        if (in.readUnsignedShort()!=256) throw new IOException("SOCKS5");
        out.write(new byte[]{5,1,0,3});
        out.writeByte(host.length()); out.writeBytes(host); out.writeShort(443);
        if (in.readUnsignedShort()!=1280) throw new ConnectException();
        in.readLong();
    }

    private Sample measure(String host,Relay r) {
        long start=Pump.now();
        Socket raw=new Socket(Proxy.NO_PROXY);
        active.add(raw);
        ScheduledFuture<?> watchdog=timer.schedule(()->Pump.closeQuietly(raw),4500,TimeUnit.MILLISECONDS);
        String phase="Подключение";
        try {
            if (cancelled) throw new CancellationException();
            raw.connect(new InetSocketAddress(Relay.LOOP,r.port),1000);
            raw.setSoTimeout(4500);
            raw.setTcpNoDelay(true);
            login(raw,r.password,host);
            phase="TLS";
            SSLSocketFactory factory=(SSLSocketFactory)SSLSocketFactory.getDefault();
            SSLSocket tls=(SSLSocket)factory.createSocket(raw,host,443,true);
            SSLParameters params=tls.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            tls.setSSLParameters(params);
            tls.startHandshake();
            if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host,tls.getSession())) throw new SSLHandshakeException("Имя сервера");
            phase="Ответ HTTP";
            tls.getOutputStream().write(("GET / HTTP/1.1\r\nHost: "+host+
                    "\r\nUser-Agent: Luma/1.0 Android\r\nAccept: */*\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            tls.getOutputStream().flush();
            InputStream in=new BufferedInputStream(tls.getInputStream(),2048);
            StringBuilder line=new StringBuilder();
            int b;
            while (line.length()<256 && (b=in.read())!=-1 && b!='\n') line.append((char)b);
            if (!line.toString().matches("HTTP/1\\.[01] [0-9]{3}.*\\r?")) throw new IOException();
            int code=Integer.parseInt(line.substring(9,12));
            return new Sample(start,"HTTP "+code,code>=200 && code<300);
        } catch (IOException e) {
            return new Sample(start,phase+(Pump.now()-start>=4400?" · таймаут":" · ошибка"),false);
        } finally {
            watchdog.cancel(false); active.remove(raw); Pump.closeQuietly(raw);
        }
    }
}
