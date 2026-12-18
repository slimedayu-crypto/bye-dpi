package dev.luma;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

enum Dns {
    SYSTEM("Системный", null), CLOUD("Cloudflare","1.1.1.1"), GOOGLE("Google","8.8.8.8");

    static final String GATEWAY = "192.0.2.53";
    final String title, ip;
    Dns(String title, String ip) { this.title = title; this.ip = ip; }

    byte[] exchange(byte[] wire) throws IOException {
        if (wire.length < 12 || wire.length > 4096 || (wire[2]&128)!=0) throw new IOException("DNS");
        HttpsURLConnection c = (HttpsURLConnection)new URL("https://"+ip+"/dns-query").openConnection(Proxy.NO_PROXY);
        try {
            c.setConnectTimeout(2800);
            c.setReadTimeout(3200);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Content-Type","application/dns-message");
            c.setRequestProperty("Accept","application/dns-message");
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(wire.length);
            try (OutputStream os = c.getOutputStream()) { os.write(wire); }
            if (c.getResponseCode()!=200) throw new IOException("DoH "+c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream reply = new ByteArrayOutputStream();
                byte[] buf = new byte[2048];
                for (int n; (n=in.read(buf))!=-1;) {
                    if (reply.size()+n > 65535) throw new IOException("DNS");
                    reply.write(buf,0,n);
                }
                byte[] bytes = reply.toByteArray();
                if (bytes.length<12 || bytes[0]!=wire[0] || bytes[1]!=wire[1] || (bytes[2]&128)==0)
                    throw new IOException("DNS ID");
                return bytes;
            }
        } finally { c.disconnect(); }
    }

    List<InetAddress> resolve(String host, boolean ipv6) throws IOException {
        // Some clients put an already resolved IP in a SOCKS domain field.
        // Never turn that IP into a DNS-over-HTTPS question.
        if (host.isEmpty() || host.indexOf(0)>=0) throw new UnknownHostException();
        if (host.indexOf(':')>=0 || (host.charAt(0)>='0' && host.charAt(0)<='9' &&
                host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))) {
            if (host.indexOf(':')>=0) {
                if (!host.matches("[0-9a-fA-F:.]+|\\[[0-9a-fA-F:.]+\\]")) throw new UnknownHostException();
                return Collections.singletonList(InetAddress.getByName(host));
            }
            String[] pieces=host.split("\\.");
            byte[] address=new byte[4];
            for (int i=0;i<4;i++) {
                int value=Integer.parseInt(pieces[i]);
                if (value>255) throw new UnknownHostException();
                address[i]=(byte)value;
            }
            return Collections.singletonList(InetAddress.getByAddress(address));
        }
        if (this==SYSTEM) return Arrays.asList(InetAddress.getAllByName(host));
        List<InetAddress> ips = query(host,1);
        if (ips.isEmpty() && ipv6) ips = query(host,28);
        return ips;
    }

    private List<InetAddress> query(String host, int kind) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.write(new byte[]{0,0,1,0,0,1,0,0,0,0,0,0});
        for (String name : IDN.toASCII(host,IDN.USE_STD3_ASCII_RULES).split("\\.")) {
            byte[] b = name.getBytes(StandardCharsets.US_ASCII);
            if (b.length<1 || b.length>63) throw new UnknownHostException();
            out.writeByte(b.length);
            out.write(b);
        }
        out.writeByte(0);
        out.writeShort(kind);
        out.writeShort(1);
        return answers(exchange(bytes.toByteArray()),kind);
    }

    private static void skipName(DataInputStream in) throws IOException {
        int n;
        while ((n=in.readUnsignedByte())!=0) {
            if ((n&192)==192) { in.readUnsignedByte(); break; }
            if (n>63 || in.skipBytes(n)!=n) throw new IOException("DNS name");
        }
    }

    static List<InetAddress> answers(byte[] data, int kind) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        in.readUnsignedShort();
        if ((in.readUnsignedShort() & 0x820f)!=0x8000 || in.readUnsignedShort()!=1)
            throw new UnknownHostException();
        int count = in.readUnsignedShort();
        in.readInt();
        skipName(in);
        in.readInt();
        List<InetAddress> ips = new ArrayList<>();
        for (int i=0;i<count;i++) {
            skipName(in);
            int type = in.readUnsignedShort(), cls = in.readUnsignedShort();
            in.readInt();
            int n = in.readUnsignedShort();
            if (type==kind && cls==1 && n==(type==1?4:16)) {
                byte[] address = new byte[n];
                in.readFully(address);
                ips.add(InetAddress.getByAddress(address));
            } else if (in.skipBytes(n)!=n) throw new EOFException();
        }
        return ips;
    }
}
