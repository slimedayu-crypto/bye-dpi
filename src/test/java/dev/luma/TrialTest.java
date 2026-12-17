package dev.luma;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class TrialTest {
    @Test public void checkedBeforeFast() {
        Trial.Score steady=new Trial.Score(Strategy.CENTER);
        steady.attempts=steady.rounds=3; steady.samples.addAll(Arrays.asList(140,150,215));
        Trial.Score flaky=new Trial.Score(Strategy.EDGE);
        flaky.attempts=flaky.rounds=3;flaky.samples.add(44);
        assertTrue(steady.confirmed());
        assertFalse(flaky.confirmed());
        assertTrue(Trial.RANK.compare(steady,flaky)<0);
        assertEquals(215,steady.p(90));
        assertEquals(150,steady.p(50));
    }
    @Test public void parsesSiteNamesOnly() {
        assertEquals("www.tiktok.com",Trial.domain(" HTTPS://WWW.TikTok.COM/aa?token=123 "));
        assertEquals("xn--e1afmkfd.xn--p1ai",Trial.domain("пример.рф"));
        for (String bad:new String[]{"file:///abc","a b.c","http://127.0.0.1","a.com:123","x@bad.com","host","a.com\r\nX:1"})
            assertThrows(IllegalArgumentException.class,()->Trial.domain(bad));
    }
    @Test public void parsesCompressedDnsAnswer() throws Exception {
        byte[] dns={0,0,(byte)129,(byte)128,0,1,0,1,0,0,0,0,1,'a',0,0,1,0,1,(byte)192,12,0,1,0,1,0,0,0,30,0,4,1,2,3,4};
        assertEquals("1.2.3.4",Dns.answers(dns,1).get(0).getHostAddress());
        assertTrue(Dns.answers(dns,28).isEmpty());
    }
}
