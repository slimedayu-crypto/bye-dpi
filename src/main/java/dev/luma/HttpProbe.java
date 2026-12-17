package dev.luma;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import javax.net.ssl.*;

/** Measure a fresh HTTPS request. Never send cookies or fetch a cross-origin redirect. */
final class HttpProbe {
    static final int TOTAL_MS=4500, TLS_IDLE_MS=1800;
    final Trial trial;
    final String host;
    final Relay relay;
    final InetAddress fixed;
    long start;
    long setupMs, tlsMs, httpMs;
    String redirects="", phase="Подключение";
    StringBuilder address=new StringBuilder();

    HttpProbe(Trial trial,String host,Relay relay,InetAddress fixed) {
        this.trial=trial; this.host=host; this.relay=relay; this.fixed=fixed;
    }

    static final class Reply {
        final int code;
        final String location;
        Reply(int code,String location) {this.code=code;this.location=location;}
        boolean redirect() {return code==301 || code==302 || code==303 || code==307 || code==308;}
    }

    static String safeRedirect(String host,String value) {
        if (value==null || value.length()>2048 || value.indexOf('\\')>=0) return null;
        try {
            URI url=URI.create("https://"+host+"/").resolve(value);
            if (!"https".equalsIgnoreCase(url.getScheme()) || !host.equalsIgnoreCase(url.getHost())
                || url.getRawUserInfo()!=null || (url.getPort()!=-1 && url.getPort()!=443)) return null;
            String path=url.getRawPath();
            if (path==null || path.isEmpty()) path="/";
            if (!path.startsWith("/") || path.startsWith("//")) return null;
            if (url.getRawQuery()!=null) path+="?"+url.getRawQuery();
            if (path.equals("/") || !path.matches("[!-~]+")) return null;
            return path;
        } catch (IllegalArgumentException e) {return null;}
    }

    private static String line(InputStream in,int limit) throws IOException {
        StringBuilder value=new StringBuilder();
        while (value.length()<limit) {
            int b=in.read();
            if (b<0) throw new EOFException();
            if (b=='\n') return value.toString().trim();
            value.append((char)b);
        }
        throw new IOException("HTTP header too long");
    }

    static Reply readReply(InputStream in) throws IOException {
        String status=line(in,512);
        if (!status.matches("HTTP/1\\.[01] [1-5][0-9]{2}( .*)?")) throw new IOException("HTTP");
        Reply reply=new Reply(Integer.parseInt(status.substring(9,12)),null);
        if (!reply.redirect()) return reply;
        for (int n=0,total=0;n<96 && total<32768;n++) {
            String header=line(in,8192);
            total+=header.length();
            if (header.isEmpty()) break;
            if (header.regionMatches(true,0,"Location:",0,9))
                return new Reply(reply.code,header.substring(9).trim());
        }
        return reply;
    }

    static void login(Socket socket,String password,String host,InetAddress fixed,int port) throws IOException {
        DataInputStream in=new DataInputStream(socket.getInputStream());
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(),512));
        out.write(new byte[]{5,1,2});out.flush();
        if (in.readUnsignedShort()!=1282) throw new IOException("SOCKS5");
        out.write(new byte[]{1,4,'l','u','m','a'});
        out.writeByte(password.length());out.writeBytes(password);out.flush();
        if (in.readUnsignedShort()!=256) throw new IOException("SOCKS5");
        out.write(new byte[]{5,1,0});
        if (fixed!=null) {
            out.writeByte(fixed instanceof Inet4Address?1:4);
            out.write(fixed.getAddress());
        } else {
            out.writeByte(3);out.writeByte(host.length());out.writeBytes(host);
        }
        out.writeShort(port);out.flush();
        if (in.readUnsignedShort()!=1280) throw new ConnectException();
        in.readLong();
    }

    private Reply request(String path) throws IOException {
        phase="Подключение";
        long begin=Pump.now();
        long left=TOTAL_MS-(begin-start);
        if (left<=0) throw new SocketTimeoutException();
        Socket raw=new Socket(Proxy.NO_PROXY);
        trial.active.add(raw);
        ScheduledFuture<?> deadline=trial.timer.schedule(()->Pump.closeQuietly(raw),left,TimeUnit.MILLISECONDS);
        try {
            if (trial.cancelled) throw new CancellationException();
            raw.connect(new InetSocketAddress(Relay.LOOP,relay.port),1000);
            raw.setSoTimeout(TOTAL_MS);
            raw.setTcpNoDelay(true);
            login(raw,relay.password,host,fixed,443);
            long connected=Pump.now();
            setupMs+=connected-begin;
            Routes.Trace trace=fixed==null?trial.routes.traces.get(host):null;
            if (fixed!=null) address.append(fixed.getHostAddress());
            else if (trace!=null && trace.connected!=null) {
                if (address.length()>0) address.append(" → ");
                address.append(trace.connected.getHostAddress()).append(" · DNS ").append(trace.dnsMs)
                        .append(" · TCP ").append(trace.tcpMs).append(" мс");
            }
            phase="TLS";
            SSLSocketFactory factory=(SSLSocketFactory)SSLSocketFactory.getDefault();
            SSLSocket tls=(SSLSocket)factory.createSocket(raw,host,443,true);
            SSLParameters params=tls.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            tls.setSSLParameters(params);
            tls.setSoTimeout(TLS_IDLE_MS);
            tls.startHandshake();
            if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host,tls.getSession()))
                throw new SSLHandshakeException("Имя сервера");
            long secured=Pump.now();
            tlsMs+=secured-connected;
            phase="Ответ HTTP";
            tls.setSoTimeout(TOTAL_MS);
            tls.getOutputStream().write(("GET "+path+" HTTP/1.1\r\nHost: "+host+
                    "\r\nUser-Agent: Luma/1.0 Android\r\nAccept: */*\r\nAccept-Encoding: gzip\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            tls.getOutputStream().flush();
            Reply result=readReply(new BufferedInputStream(tls.getInputStream(),2048));
            httpMs+=Pump.now()-secured;
            return result;
        } catch (IOException e) {
            long remaining=Math.max(0,Pump.now()-start-setupMs-tlsMs-httpMs);
            if (phase.equals("TLS")) tlsMs+=remaining;
            else if (phase.equals("Ответ HTTP")) httpMs+=remaining;
            else setupMs+=remaining;
            throw e;
        } finally {
            deadline.cancel(false);trial.active.remove(raw);Pump.closeQuietly(raw);
        }
    }

    Trial.Sample measure() {
        start=Pump.now();
        try {
            Reply reply=request("/");
            if (reply.redirect()) {
                String path=safeRedirect(host,reply.location);
                if (path!=null) {
                    redirects="HTTP "+reply.code+" → ";
                    reply=request(path);
                }
            }
            boolean ok=reply.code>=200 && reply.code<300;
            String status="HTTP "+reply.code+(reply.redirect()?" · перенаправление не подтверждено":"");
            return result(status,ok);
        } catch (IOException e) {
            boolean timeout=e instanceof SocketTimeoutException || Pump.now()-start>=TOTAL_MS-30;
            return result(phase+(timeout?" · таймаут":" · ошибка"),false);
        }
    }

    private Trial.Sample result(String status,boolean ok) {
        String detail="Подключение "+setupMs+" · TLS "+tlsMs+" · HTTP "+httpMs+" мс"+
            (address.length()==0?"":"\n  "+address);
        return new Trial.Sample((int)(Pump.now()-start),redirects+status,ok,detail);
    }
}
