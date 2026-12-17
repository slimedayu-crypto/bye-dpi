package dev.luma;

import java.io.*;
import java.net.*;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

import static org.junit.Assert.*;

public class LatencyTest {
    static Trial.Sample sample(int ms,boolean success) {
        return new Trial.Sample(ms,success?"HTTP 200":"HTTP 302",success,"");
    }

    @Test public void exactLimitPassesButOutlierEvenAboveP90Disqualifies() {
        Trial.Score score=new Trial.Score(Strategy.EARLY);
        score.rounds=3;
        score.attempts=24;
        score.samples.addAll(Collections.nCopies(24,200));
        score.samples.set(23,500);
        assertTrue(score.confirmed());
        score.samples.set(23,501);
        assertEquals(200,score.p(90));
        assertEquals(501,score.worst());
        assertFalse(score.confirmed());
    }

    @Test public void measuredServerMustBeSuccessfulAndFastest() {
        assertEquals(1,Trial.faster(sample(747,true),sample(388,true)));
        assertEquals(0,Trial.faster(sample(747,true),sample(277,false)));
        assertEquals(1,Trial.faster(sample(277,false),sample(336,true)));
        assertEquals(-1,Trial.faster(sample(277,false),sample(283,false)));
    }

    @Test public void recordedSlowAndRedirectedResponsesNeverPromote() throws Exception {
        Trial tr=new Trial(Arrays.asList("www.tiktok.com","www.youtube.com"),
            false,Dns.SYSTEM,1<<Strategy.EARLY.ordinal(),step->{},
            (host,r)->host.equals("www.tiktok.com")?sample(747,true):sample(277,false));
        Trial.Score score=tr.run().get(0);
        assertEquals(2,score.attempts);
        assertFalse(score.confirmed());
        assertEquals("!-",score.series.toString());
        assertTrue(score.sites().contains("747 мс"));
        assertTrue(score.log.toString().contains("HTTP 302"));
        assertTrue(score.log.toString().contains("277 мс"));
    }

    @Test public void failedFinalistAllowsNextProfileToQualify() throws Exception {
        AtomicInteger calls=new AtomicInteger();
        Trial tr=new Trial(Collections.singleton("demo.test"),false,Dns.SYSTEM,7,step->{},(host,r)->{
            if (r.pump.strategy==Strategy.EDGE) return sample(calls.incrementAndGet()==1?99:520,true);
            return sample(180+r.pump.strategy.ordinal(),true);
        });
        List<Trial.Score> scores=tr.run();
        assertEquals(Strategy.CENTER,scores.get(0).strategy);
        assertTrue(scores.get(0).confirmed());
        assertTrue(scores.get(1).confirmed());
        assertFalse(scores.get(2).confirmed());
        assertEquals(2,calls.get());
    }

    @Test public void noLeakingHintsAcrossNetworksOrDnsChanges() throws Exception {
        Routes r=new Routes(true);
        InetAddress a=InetAddress.getByName("192.0.2.1"), b=InetAddress.getByName("192.0.2.2");
        r.hints.put("demo.test",b);
        r.remember("wifi",Dns.SYSTEM,false);
        Routes live=Routes.live(()->"wifi");
        assertEquals(b,live.hint("demo.test",Dns.SYSTEM,false));
        assertNull(live.hint("demo.test",Dns.GOOGLE,false));
        assertNull(live.hint("demo.test",Dns.SYSTEM,true));
        assertNull(live.hint("other.test",Dns.SYSTEM,false));
        assertNull(Routes.live(()->"other wifi").hint("demo.test",Dns.SYSTEM,false));
        assertEquals(Arrays.asList(b,a),Routes.order(Arrays.asList(a,b,a),false,b));
        assertEquals(Collections.singletonList(a),Routes.order(Collections.singletonList(a),false,b));
        assertTrue(Routes.order(Collections.singletonList(InetAddress.getByName("::1")),false,null).isEmpty());
    }

    @Test public void onlyOneOriginAllowedAndRedirectAloneIsNotSuccess() throws Exception {
        String host="www.youtube.com";
        String response="HTTP/1.1 302 Found\r\nServer: test\r\nLoCaTiOn: https://www.youtube.com/watch?v=7\r\n\r\n";
        HttpProbe.Reply r=HttpProbe.readReply(new ByteArrayInputStream(response.getBytes(StandardCharsets.US_ASCII)));
        assertTrue(r.redirect());
        assertEquals("/watch?v=7",HttpProbe.safeRedirect(host,r.location));
        assertEquals("/next",HttpProbe.safeRedirect(host,"/next#test"));
        for (String url:new String[]{null,"/","http://www.youtube.com/","//x.test/","https://user@www.youtube.com/ok",
                "https://www.youtube.com:444/","/a\r\nX: value","https://www.youtube.com.example.org/fake","javascript:abc","/\\different"})
            assertNull(url,HttpProbe.safeRedirect(host,url));
    }

    @Test(timeout=5000) public void multiAddressTcpFallbackAndCleanup() throws Exception {
        InetAddress loop=InetAddress.getByName("127.0.0.1");
        InetAddress unused=InetAddress.getByName("127.0.0.2");
        try (ServerSocket endpoint=new ServerSocket(0,2,loop);
             Relay r=new Relay(0,null,Strategy.EARLY,false,true,Dns.SYSTEM,443,s->fail(s))) {
            endpoint.setSoTimeout(2000);
            SocketChannel ch=r.routes.race(r,Arrays.asList(unused,loop),endpoint.getLocalPort());
            try (Socket target=endpoint.accept()) {
                assertTrue(ch.isConnected());
                assertEquals(loop,ch.socket().getInetAddress());
                assertFalse(ch.isRegistered());
                assertEquals(1,r.pending.size());
                ch.configureBlocking(true);
                ch.socket().getOutputStream().write(32);
                assertEquals(32,target.getInputStream().read());
            } finally { r.discard(ch); }
            assertTrue(r.pending.isEmpty());
        }
    }
}
