package dev.luma;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class Trial {
    static final int LIMIT=8, GOAL=200, MAX_MS=500;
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
        int worst() { return p(100); }
        boolean eligible() { return attempts>0 && successes()==attempts && worst()<=MAX_MS; }
        boolean confirmed() { return rounds>=3 && eligible(); }
        final Map<String,List<Integer>> perSite=new LinkedHashMap<>();
        String sites() {
            StringBuilder result=new StringBuilder();
            for (Map.Entry<String,List<Integer>> site:perSite.entrySet()) {
                List<Integer> times=site.getValue();
                result.append(site.getKey()).append("  ·  ").append(times.size()).append("/").append(rounds);
                if (!times.isEmpty()) result.append("  ·  макс. ").append(Collections.max(times)).append(" мс");
                result.append("\n");
            }
            return result.toString();
        }
        String summary() {
            return successes()+"/"+attempts+"  ·  "+(samples.isEmpty()?"нет ответа 2xx":
                "медиана "+p(50)+" мс  ·  p90 "+p(90)+" мс  ·  макс. "+worst()+" мс");
        }
    }

    static final Comparator<Score> RANK=Comparator
            .comparingInt((Score s)->s.confirmed()?0:1)
            .thenComparingInt(s->s.eligible()?0:1)
            .thenComparingInt(s->-s.rate())
            .thenComparingInt(s->-s.rounds)
            .thenComparingInt(Score::worst)
            .thenComparingInt(s->s.p(90))
            .thenComparingInt(s->s.p(50));

    static final int ALL=(1<<Strategy.values().length)-1;
    final List<Strategy> profiles=new ArrayList<>();
    final List<String> targets;
    final Routes routes=new Routes(true);
    final boolean survey;
    String comparison="";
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
        survey=probe==null;
        check=survey?(host,relay)->new HttpProbe(this,host,relay,null).measure():probe;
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
            if (survey) compareAddresses();
            for (Strategy s:profiles) {
                Score score=new Score(s);
                round(score, (all.size()+1)+" из "+profiles.size());
                all.add(score);
            }
            all.sort(RANK);
            int finalists=0;
            for (Score score:all) {
                if (!score.eligible() || score.strategy==Strategy.PLAIN) continue;
                for (int i=2;i<=3 && score.eligible();i++) round(score,"Повтор "+i+" из 3");
                if (score.confirmed() && ++finalists==2) break;
            }
            all.sort(RANK);
            return all;
        } finally { pool.shutdownNow(); timer.shutdownNow(); }
    }

    static int faster(Sample first,Sample second) {
        if (!first.ok && !second.ok) return -1;
        return !first.ok || (second.ok && second.elapsed<first.elapsed)?1:0;
    }

    // This preliminary comparison is separate from the three timed rounds. Only
    // ordinary DNS answers for the selected site are used, with the original SNI.
    private void compareAddresses() throws Exception {
        if (cancelled) throw new CancellationException();
        Strategy profile=profiles.contains(Strategy.EARLY)?Strategy.EARLY:profiles.get(0);
        progress.accept("Сравнение адресов  ·  "+profile.title);
        StringBuilder lines=new StringBuilder("Адреса · "+profile.title+" · без времени DNS\n");
        try (Relay relay=new Relay(0,UUID.randomUUID().toString(),profile,ipv6,false,dns,443,x->cancel())) {
            // A blocked system resolver may ignore thread interruption. Do not let
            // DNS workers occupy the slots needed by the timed HTTPS checks.
            Map<String,Future<List<InetAddress>>> queries=new LinkedHashMap<>();
            ExecutorService resolver=Executors.newFixedThreadPool(Math.min(targets.size(),4));
            for (String host:targets) queries.put(host,resolver.submit(()->{
                if (cancelled) return Collections.emptyList();
                return Routes.order(dns.resolve(host,ipv6),ipv6,null);
            }));
            resolver.shutdown();
            long end=Pump.now()+3500;
            Map<String,List<InetAddress>> pairs=new LinkedHashMap<>();
            Map<String,List<Future<Sample>>> probes=new LinkedHashMap<>();
            for (String host:targets) {
                if (cancelled) throw new CancellationException();
                List<InetAddress> addresses;
                try { addresses=queries.get(host).get(Math.max(1,end-Pump.now()),TimeUnit.MILLISECONDS); }
                catch (ExecutionException | TimeoutException e) {
                    queries.get(host).cancel(true);
                    lines.append(host).append(" · сравнение DNS недоступно\n");
                    continue;
                }
                if (addresses.size()<2) {
                    lines.append(host).append(addresses.isEmpty()?" · нет адресов\n":" · один адрес\n");
                    continue;
                }
                pairs.put(host,addresses);
                List<Future<Sample>> parallel=new ArrayList<>();
                for (InetAddress address:addresses.subList(0,2)) parallel.add(pool.submit(()->
                    new HttpProbe(this,host,relay,address).measure()));
                probes.put(host,parallel);
            }
            for (String host:pairs.keySet()) {
                Sample a=probes.get(host).get(0).get(), b=probes.get(host).get(1).get();
                if (cancelled) throw new CancellationException();
                int winner=faster(a,b);
                if (winner>=0) routes.hints.put(host,pairs.get(host).get(winner));
                lines.append(host).append("\n");
                for (int i=0;i<2;i++) {
                    Sample s=i==0?a:b;
                    lines.append(i==winner?"✓ ":"  ").append(pairs.get(host).get(i).getHostAddress())
                            .append(" · ").append(s.status).append(" · ").append(s.elapsed).append(" мс\n");
                }
            }
        }
        comparison=lines.toString();
    }

    private void round(Score score,String step) throws Exception {
        if (cancelled) throw new CancellationException();
        progress.accept(step+"  ·  "+score.strategy.title);
        String password=UUID.randomUUID().toString();
        try (Relay r=new Relay(0,password,score.strategy,ipv6,false,dns,443,x->cancel(),routes)) {
            List<Future<Sample>> jobs=new ArrayList<>();
            for (String host:targets) jobs.add(pool.submit(()->cancelled?null:check.request(host,r)));
            for (int i=0;i<jobs.size();i++) {
                Sample s=jobs.get(i).get();
                if (cancelled) throw new CancellationException();
                score.attempts++;
                List<Integer> times=score.perSite.computeIfAbsent(targets.get(i),key->new ArrayList<>());
                if (s.ok) {score.samples.add(s.elapsed);times.add(s.elapsed);}
                score.series.append(!s.ok?'-':s.elapsed<=GOAL?'+':s.elapsed<=MAX_MS?'~':'!');
                score.log.append(targets.get(i)).append("  ·  ").append(s.status).append("  ·  ")
                        .append(s.elapsed).append(" мс").append(s.ok && s.elapsed>MAX_MS?" · выше 500 мс":"").append("\n");
                if (!s.detail.isEmpty()) score.log.append("  ").append(s.detail).append("\n");
            }
            score.rounds++;
        }
    }

    static final class Sample {
        final int elapsed;
        final String status;
        final String detail;
        final boolean ok;
        Sample(long start, String status, boolean ok) {
            this((int)(Pump.now()-start),status,ok,"");
        }
        Sample(int elapsed, String status, boolean ok,String detail) {
            this.elapsed=elapsed;this.status=status;this.ok=ok;this.detail=detail;
        }
    }

}
