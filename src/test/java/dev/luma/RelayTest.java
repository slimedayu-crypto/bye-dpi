package dev.luma;

import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.nio.*;
import java.util.concurrent.*;
import java.security.KeyStore;
import javax.net.ssl.*;

public class RelayTest {
    static Relay open(int tlsPort, Strategy strategy) throws Exception {
        return new Relay(0,null,strategy,false,false,Dns.SYSTEM,tlsPort, s -> fail(s));
    }
    static Socket connect(int localPort,int destPort,boolean udp) throws Exception {
        Socket s=new Socket(Relay.LOOP,localPort);
        s.setSoTimeout(5000);
        s.getOutputStream().write(new byte[]{5,1,0,5,(byte)(udp?3:1),0,1,127,0,0,1,(byte)(destPort>>8),(byte)destPort});
        DataInputStream in=new DataInputStream(s.getInputStream());
        assertEquals(1280,in.readUnsignedShort());
        assertEquals(1280,in.readUnsignedShort());
        byte[] bound=new byte[6]; in.readFully(bound);
        if (!udp) in.readUnsignedShort();
        return s;
    }

    @Test public void shortInputAndMalformedRecordsAreSafe() {
        Random rng=new Random(74);
        for (int i=0;i<5000;i++) {
            byte[] b=new byte[10+rng.nextInt(512)];
            rng.nextBytes(b);
            b[0]=22; b[1]=3; b[3]=(byte)((b.length-5)>>8); b[4]=(byte)(b.length-5); b[5]=1;
            Strategy s=Strategy.values()[i%5];
            ByteBuffer buf=ByteBuffer.allocate(b.length);
            buf.put(b,0,7);
            assertEquals(0,s.needed(buf));
            buf.put(b,7,b.length-7);
            ByteBuffer result=s.frame(buf,s.needed(buf));
            ByteArrayOutputStream decoded=new ByteArrayOutputStream();
            while (result.hasRemaining()) {
                assertEquals(22,result.get());
                result.getShort();
                byte[] part=new byte[result.getShort()&65535];
                result.get(part); decoded.write(part,0,part.length);
            }
            assertArrayEquals(Arrays.copyOfRange(b,5,b.length),decoded.toByteArray());
        }
    }

    @Test(timeout=20000) public void largeDuplexAndHalfClose() throws Exception {
        try (ServerSocket target=new ServerSocket(0,4,InetAddress.getByName(Relay.LOOP));
             Relay r=open(target.getLocalPort(),Strategy.EDGE);
             Socket client=connect(r.port,target.getLocalPort(),false);
             Socket server=target.accept()) {
            byte[] b=new byte[4*1024*1024+5]; new Random(643).nextBytes(b);
            b[0]=12;
            CompletableFuture<Void> echo=CompletableFuture.runAsync(()->{
                try { server.getInputStream().transferTo(server.getOutputStream()); server.shutdownOutput(); }
                catch (IOException e) { throw new CompletionException(e); }
            });
            CompletableFuture<Void> send=CompletableFuture.runAsync(()->{
                try { client.getOutputStream().write(b); client.shutdownOutput(); }
                catch (IOException e) { throw new CompletionException(e); }
            });
            assertArrayEquals(b,client.getInputStream().readAllBytes());
            send.get(); echo.get();
            assertEquals(b.length,r.pump.up.get());
            assertEquals(b.length,r.pump.down.get());
        }
    }

    @Test public void udpRoundTrip() throws Exception {
        try (DatagramSocket echo=new DatagramSocket(0,InetAddress.getByName(Relay.LOOP));
             Relay r=open(443,Strategy.PLAIN);
             Socket control=connect(r.port,0,true);
             DatagramSocket client=new DatagramSocket()) {
            int port=new DataInputStream(control.getInputStream()).readUnsignedShort();
            int dst=echo.getLocalPort();
            byte[] body={0,0,0,1,127,0,0,1,(byte)(dst>>8),(byte)dst,65,66,67};
            echo.setSoTimeout(3000); client.setSoTimeout(3000);
            client.send(new DatagramPacket(body,body.length,InetAddress.getByName(Relay.LOOP),port));
            DatagramPacket p=new DatagramPacket(new byte[100],100);
            echo.receive(p);
            assertEquals(3,p.getLength());
            echo.send(p); p.setLength(100); client.receive(p);
            assertArrayEquals(body,Arrays.copyOf(p.getData(),p.getLength()));
        }
    }

    @Test public void privateProxyRejectsNoAuthAndReleasesPort() throws Exception {
        int p;
        try (Relay r=new Relay(0,"secret",Strategy.EDGE,false,true,Dns.SYSTEM,443,s->{}); Socket client=new Socket(Relay.LOOP,r.port)) {
            p=r.port;
            client.setSoTimeout(2000);
            client.getOutputStream().write(new byte[]{5,1,0});
            assertEquals(1535,new DataInputStream(client.getInputStream()).readUnsignedShort());
        }
        try (Relay r=new Relay(p,null,Strategy.EDGE,false,true,Dns.SYSTEM,443,s->{})) { assertEquals(p,r.port); }
    }

    @Test(timeout=30000) public void verifiedTlsThroughEveryProfile() throws Exception {
        File file=new File("build/local-cert.p12");
        file.delete();
        Process testKey = new ProcessBuilder(System.getProperty("java.home")+"/bin/keytool","-genkeypair",
            "-keystore",file.getAbsolutePath(),"-storetype","pkcs12","-storepass","unitTestsOnly",
            "-keyalg","EC","-alias","local","-dname","CN=luma.test","-ext","SAN=DNS:luma.test","-validity","1").start();
        assertEquals(0,testKey.waitFor());
        KeyStore store=KeyStore.getInstance("PKCS12");
        try (FileInputStream in=new FileInputStream(file)) { store.load(in,"unitTestsOnly".toCharArray()); }
        file.delete();
        KeyManagerFactory keys=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store,"unitTestsOnly".toCharArray());
        TrustManagerFactory trust=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        SSLContext tls=SSLContext.getInstance("TLS");
        tls.init(keys.getKeyManagers(),trust.getTrustManagers(),null);
        for (String protocol:new String[]{"TLSv1.2","TLSv1.3"}) for (Strategy mode:Strategy.values()) {
            try (SSLServerSocket dest=(SSLServerSocket)tls.getServerSocketFactory().createServerSocket(0,1,InetAddress.getByName(Relay.LOOP));
                 Relay r=open(dest.getLocalPort(),mode);
                 Socket link=connect(r.port,dest.getLocalPort(),false);
                 SSLSocket browser=(SSLSocket)tls.getSocketFactory().createSocket(link,"luma.test",443,true)) {
                browser.setEnabledProtocols(new String[]{protocol});
                SSLParameters params=browser.getSSLParameters();
                params.setEndpointIdentificationAlgorithm("HTTPS");
                browser.setSSLParameters(params);
                CompletableFuture<Void> server=CompletableFuture.runAsync(()->{
                    try (Socket s=dest.accept()) {
                        s.setSoTimeout(4000);
                        s.getOutputStream().write(99);
                        s.getOutputStream().flush();
                        assertEquals(42,s.getInputStream().read());
                    } catch (IOException e) { throw new CompletionException(e); }
                });
                assertEquals(99,browser.getInputStream().read());
                browser.getOutputStream().write(42);
                browser.getOutputStream().flush();
                browser.close();
                server.get();
            }
        }
    }
}
