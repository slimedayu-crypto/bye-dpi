package dev.luma;

import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class ProxyTest {
    static byte[] named(int port,byte value) throws IOException {
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(buf);
        out.write(new byte[]{0,0,0,3,9});
        out.writeBytes("localhost");
        out.writeShort(port);
        out.writeByte(value);
        return buf.toByteArray();
    }

    @Test(timeout=8000) public void datagramsWithDomainAndImmediateBurst() throws Exception {
        InetAddress loop=InetAddress.getByName(Relay.LOOP);
        try (DatagramSocket target=new DatagramSocket(0,loop);
             Relay r=RelayTest.open(443,Strategy.EARLY);
             Socket ctrl=RelayTest.connect(r.port,0,true);
             DatagramSocket client=new DatagramSocket(0,loop)) {
            target.setSoTimeout(1800);client.setSoTimeout(1800);
            int local=new DataInputStream(ctrl.getInputStream()).readUnsignedShort();
            for (byte value=1;value<=4;value++) {
                byte[] body=named(target.getLocalPort(),value);
                client.send(new DatagramPacket(body,body.length,loop,local));
            }
            for (byte expected=1;expected<=4;expected++) {
                DatagramPacket p=new DatagramPacket(new byte[128],128);
                target.receive(p);
                assertEquals(1,p.getLength());assertEquals(expected,p.getData()[0]);
                target.send(p);p.setLength(128);
                client.receive(p);
                assertEquals(11,p.getLength());assertEquals(expected,p.getData()[10]);
            }
            assertEquals(4,r.pump.stats.udp.get());
            assertEquals(4,r.pump.stats.udpReplies.get());
            assertEquals(0,r.pump.stats.dnsErrors.get());
        }
    }

    @Test(timeout=7000) public void ordinarySocksClientCanUseNamesAndReceiveBytes() throws Exception {
        InetAddress loop=InetAddress.getByName(Relay.LOOP);
        try (ServerSocket site=new ServerSocket(0,2,loop);
             Relay r=RelayTest.open(443,Strategy.EARLY);
             Socket client=new Socket(Proxy.NO_PROXY)) {
            site.setSoTimeout(2000);
            client.connect(new InetSocketAddress(loop,r.port),2000); client.setSoTimeout(2000);
            DataOutputStream out=new DataOutputStream(client.getOutputStream());
            DataInputStream in=new DataInputStream(client.getInputStream());
            out.write(new byte[]{5,2,0,2});
            assertEquals(1280,in.readUnsignedShort());
            out.write(new byte[]{5,1,0,3,9});out.writeBytes("localhost");out.writeShort(site.getLocalPort());
            out.writeBytes("ping");
            assertEquals(1280,in.readUnsignedShort());
            in.readLong();
            try(Socket source=site.accept()) {
                source.setSoTimeout(2000);
                assertEquals("ping",new String(source.getInputStream().readNBytes(4),"US-ASCII"));
                source.getOutputStream().write(17);
                assertEquals(17,in.readUnsignedByte());
                assertEquals(1,r.pump.stats.replies.get());
                assertEquals("Есть ответы",r.pump.stats.status());
            }
        }
    }

    @Test(timeout=6000) public void quicRestrictionSkipsUdp443WithoutKillingAssociation() throws Exception {
        InetAddress loop=InetAddress.getByName(Relay.LOOP);
        try (DatagramSocket dest=new DatagramSocket(0,loop);
             Relay r=new Relay(0,null,Strategy.EARLY,false,true,Dns.SYSTEM,443,s->fail(s));
             Socket ctrl=RelayTest.connect(r.port,0,true);
             DatagramSocket client=new DatagramSocket(0,loop)) {
            dest.setSoTimeout(2000);
            int local=new DataInputStream(ctrl.getInputStream()).readUnsignedShort();
            for (int port:new int[]{443,dest.getLocalPort()}) {
                byte[] body=named(port,(byte)5);
                client.send(new DatagramPacket(body,body.length,loop,local));
            }
            dest.receive(new DatagramPacket(new byte[40],40));
            assertEquals(1,r.pump.stats.quicBlocked.get());
            assertTrue(r.pump.stats.details().contains("UDP 443"));
        }
    }

    @Test public void numericDomainsAreLocalEvenWithCustomDns() throws IOException {
        assertEquals("192.0.2.3",Dns.CLOUD.resolve("192.0.2.3",false).get(0).getHostAddress());
        assertEquals(InetAddress.getByName("::1"),Dns.GOOGLE.resolve("::1",true).get(0));
        assertThrows(UnknownHostException.class,()->Dns.SYSTEM.resolve("",false));
        assertThrows(UnknownHostException.class,()->Dns.CLOUD.resolve("999.0.2.3",false));
    }

    @Test public void disabledV6ReturnsAddressTypeUnsupported() throws Exception {
        try (Relay r=RelayTest.open(443,Strategy.EARLY);Socket s=new Socket(Relay.LOOP,r.port)) {
            s.setSoTimeout(2000);
            DataOutputStream out=new DataOutputStream(s.getOutputStream());
            out.write(new byte[]{5,1,0,5,1,0,4});
            out.write(InetAddress.getByName("::1").getAddress());
            out.writeShort(443);
            DataInputStream in=new DataInputStream(s.getInputStream());
            assertEquals(1280,in.readUnsignedShort());
            assertEquals(1288,in.readUnsignedShort());
            assertEquals(1,r.pump.stats.ipv6Blocked.get());
        }
    }
}
