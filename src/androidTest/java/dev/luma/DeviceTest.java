package dev.luma;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.system.*;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.atomic.*;

public class DeviceTest {
    private static InetAddress localV4() throws Exception {
        // lwIP does not route a packet addressed to 127.0.0.1 on a TUN interface.
        // Both ends still stay on this emulator. No public destination is used.
        for (NetworkInterface net:Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!net.isUp() || net.isLoopback()) continue;
            for (InetAddress ip:Collections.list(net.getInetAddresses())) {
                if (ip instanceof Inet4Address && !ip.isLoopbackAddress() && !ip.isLinkLocalAddress()) return ip;
            }
        }
        throw new IllegalStateException("Emulator needs a local IPv4 interface");
    }

    @Test public void addressFallbackAndAuthenticatedProbes() throws Exception {
        InetAddress loop=InetAddress.getByName(Relay.LOOP);
        Routes routes=new Routes(true);
        try (ServerSocket endpoint=new ServerSocket(0,4,loop);
             Relay relay=new Relay(0,"probe",Strategy.EARLY,false,true,Dns.SYSTEM,443,s->fail(s),routes)) {
            endpoint.setSoTimeout(3000);
            int port=endpoint.getLocalPort();
            // If the first IP refuses, the other must be usable for real data on Android.
            java.nio.channels.SocketChannel ch=routes.race(relay,
                    Arrays.asList(InetAddress.getByName("127.0.0.2"),loop),port);
            try (Socket dest=endpoint.accept()) {
                dest.setSoTimeout(3000);
                ch.configureBlocking(true);
                ch.socket().getOutputStream().write(65);
                assertEquals(65,dest.getInputStream().read());
            } finally {relay.discard(ch);}
            for (InetAddress fixed:new InetAddress[]{loop,null}) {
                try (Socket client=new Socket(loop,relay.port)) {
                    client.setSoTimeout(3000);
                    HttpProbe.login(client,relay.password,"localhost",fixed,port);
                    try (Socket dest=endpoint.accept()) {
                        dest.setSoTimeout(3000);
                        client.getOutputStream().write(66);
                        assertEquals(66,dest.getInputStream().read());
                        dest.getOutputStream().write(67);
                        assertEquals(67,client.getInputStream().read());
                    }
                }
            }
            assertEquals(loop,routes.traces.get("localhost").connected);
        }
    }

    @Test public void nativePacketRoundTripAndRestart() throws Exception {
        for (int i=0;i<2;i++) {
            ParcelFileDescriptor[] pair=ParcelFileDescriptor.createSocketPair();
            AtomicBoolean died=new AtomicBoolean();
            try (ParcelFileDescriptor app=pair[0]; ParcelFileDescriptor tun=pair[1];
                 DatagramSocket endpoint=new DatagramSocket(0,localV4());
                 Relay relay=new Relay(0,"testpass",Strategy.CENTER,false,true,Dns.SYSTEM,443,s->died.set(true))) {
                Os.fcntlInt(tun.getFileDescriptor(),OsConstants.F_SETFL,OsConstants.O_NONBLOCK);
                try (Tunnel tunnel=new Tunnel(tun.getFd(),relay.port,relay.password,()->died.set(true))) {
                    tunnel.awaitReady();
                    endpoint.setSoTimeout(4000);
                    // Synthetic IPv4 datagram on an isolated descriptor. The receiver is on this device.
                    byte[] data=ByteBuffer.allocate(32).putInt(0x45000020).putInt(0).putInt(0x40110000)
                            .putInt(0x0aa20001).put(endpoint.getLocalAddress().getAddress()).putShort((short)30503)
                            .putShort((short)endpoint.getLocalPort()).putShort((short)12).putShort((short)0)
                            .putInt(0x4c756d61).array();
                    int sum=0;
                    for (int k=0;k<20;k+=2) sum+=(data[k]&255)*256+(data[k+1]&255);
                    while (sum>65535) sum=(sum&65535)+(sum>>16);
                    data[10]=(byte)(~sum>>8);data[11]=(byte)~sum;
                    Os.write(app.getFileDescriptor(),data,0,data.length);
                    DatagramPacket packet=new DatagramPacket(new byte[256],256);
                    endpoint.receive(packet);
                    assertEquals(4,packet.getLength());
                    endpoint.send(packet);
                    StructPollfd poll=new StructPollfd();poll.fd=app.getFileDescriptor();poll.events=(short)OsConstants.POLLIN;
                    assertEquals(1,Os.poll(new StructPollfd[]{poll},4000));
                    byte[] reply=new byte[256];
                    assertEquals(32,Os.read(poll.fd,reply,0,256));
                    assertEquals(0x4c756d61,ByteBuffer.wrap(reply).getInt(28));
                }
                assertFalse(Tunnel.ready());
                assertFalse(died.get());
            }
        }
    }

    @Test public void proxyServiceAndPermissionedVpn() throws Exception {
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        Context context=inst.getTargetContext();
        Activity activity=inst.startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            for (boolean vpn:new boolean[]{false,true}) {
                if (vpn && VpnService.prepare(activity)!=null) {
                    if ("yes".equals(InstrumentationRegistry.getArguments().getString("requireVpn")))
                        fail("VPN consent unavailable");
                    continue;
                }
                Prefs prefs=new Prefs(context);
                prefs.put("vpn",vpn);
                inst.runOnMainSync(()->Session.launch(activity));
                try {
                    waitFor(inst,Session.Stage.ON);
                    if (!vpn) {
                        assertFalse(Session.current.relay.pump.quicOff);
                        exerciseProxy(prefs.port());
                        ProxyStats stats=Session.current.relay.pump.stats;
                        assertEquals(1,stats.replies.get());
                        assertEquals(1,stats.udpReplies.get());
                        assertEquals("Есть ответы",stats.status());
                    } else assertTrue(Tunnel.ready());
                } finally {
                    inst.runOnMainSync(()->{ if (Session.current!=null) Session.current.shutdown(""); });
                    waitFor(inst,Session.Stage.OFF);
                }
            }
        } finally { inst.runOnMainSync(activity::finish); }
    }

    // Connect as a real client to the public local SOCKS5 service. Both targets
    // live on the emulator. A successful greeting alone cannot pass this test.
    private static void exerciseProxy(int port) throws Exception {
        InetAddress loop=InetAddress.getByName(Relay.LOOP);
        try (ServerSocket server=new ServerSocket(0,2,loop);
             Socket client=new Socket(loop,port)) {
            server.setSoTimeout(4000);
            client.setSoTimeout(4000);
            DataOutputStream out=new DataOutputStream(client.getOutputStream());
            DataInputStream in=new DataInputStream(client.getInputStream());
            out.write(new byte[]{5,1,0,5,1,0,3,9});
            out.writeBytes("localhost"); out.writeShort(server.getLocalPort());
            assertEquals(1280,in.readUnsignedShort());
            assertEquals(1280,in.readUnsignedShort());
            in.readLong();
            try (Socket peer=server.accept()) {
                peer.setSoTimeout(4000);
                out.writeInt(42);
                assertEquals(42,new DataInputStream(peer.getInputStream()).readInt());
                new DataOutputStream(peer.getOutputStream()).writeInt(88);
                assertEquals(88,in.readInt());
            }
        }
        try (DatagramSocket server=new DatagramSocket(0,loop);
             DatagramSocket client=new DatagramSocket(0,loop);
             Socket control=new Socket(loop,port)) {
            server.setSoTimeout(4000);client.setSoTimeout(4000);control.setSoTimeout(4000);
            control.getOutputStream().write(new byte[]{5,1,0,5,3,0,1,0,0,0,0,0,0});
            DataInputStream in=new DataInputStream(control.getInputStream());
            assertEquals(1280,in.readUnsignedShort());
            assertEquals(1280,in.readUnsignedShort());
            in.readInt();in.readShort();
            int relayPort=in.readUnsignedShort();
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            DataOutputStream datagram=new DataOutputStream(bytes);
            datagram.write(new byte[]{0,0,0,3,9});datagram.writeBytes("localhost");
            datagram.writeShort(server.getLocalPort());datagram.writeByte(89);
            client.send(new DatagramPacket(bytes.toByteArray(),bytes.size(),loop,relayPort));
            DatagramPacket p=new DatagramPacket(new byte[64],64);
            server.receive(p);
            assertEquals(1,p.getLength());
            assertEquals(89,p.getData()[0]);
            server.send(p);p.setLength(64);
            client.receive(p);
            assertEquals(11,p.getLength());
            assertEquals(89,p.getData()[10]);
        }
    }

    private void waitFor(Instrumentation inst,Session.Stage target) throws Exception {
        AtomicReference<Session.Stage> stage=new AtomicReference<>();
        for (int i=0;i<100;i++) {
            inst.runOnMainSync(()->stage.set(Session.stage));
            if (stage.get()==target) return;
            Thread.sleep(80);
        }
        assertEquals(Session.error,target,stage.get());
    }
}
