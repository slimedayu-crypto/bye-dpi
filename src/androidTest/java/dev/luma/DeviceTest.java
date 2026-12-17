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
                        try (Socket client=new Socket(Relay.LOOP,prefs.port())) {
                            client.setSoTimeout(2000);
                            client.getOutputStream().write(new byte[]{5,1,0});
                            assertEquals(1280,new DataInputStream(client.getInputStream()).readUnsignedShort());
                        }
                    } else assertTrue(Tunnel.ready());
                } finally {
                    inst.runOnMainSync(()->{ if (Session.current!=null) Session.current.shutdown(""); });
                    waitFor(inst,Session.Stage.OFF);
                }
            }
        } finally { inst.runOnMainSync(activity::finish); }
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
