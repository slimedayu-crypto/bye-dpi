package dev.luma;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/** In-memory configuration. The descriptor remains owned by the VPN service. */
final class Tunnel implements AutoCloseable {
    static { System.loadLibrary("luma"); }
    private static native int run(String settings,int fd);
    static native boolean ready();
    private static native void stop();
    private static final AtomicBoolean busy=new AtomicBoolean();
    private final Thread worker;
    private volatile boolean stopping;

    Tunnel(int fd, int port, String password, Runnable onExit) throws IOException {
        if (!busy.compareAndSet(false,true)) throw new IOException("Туннель ещё закрывается");
        String config="tunnel:\n  mtu: 1500\nsocks5:\n  address: 127.0.0.1\n  port: "+port+
            "\n  username: luma\n  password: '"+password+"'\n  udp: 'udp'\nmisc:\n  log-level: error\n"+
            "  tcp-buffer-size: 32768\n  read-write-timeout: 900000\n";
        worker=new Thread(()->{
            try { run(config,fd); }
            finally {
                busy.set(false);
                if (!stopping) onExit.run();
            }
        },"Luma VPN");
        worker.start();
    }

    void awaitReady() throws Exception {
        long end=Pump.now()+3000;
        while (!ready() && worker.isAlive() && Pump.now()<end) Thread.sleep(8);
        if (!ready()) throw new IOException("Туннель не запустился");
    }

    @Override public void close() {
        stopping=true;
        if (!worker.isAlive()) return;
        try {
            long end=Pump.now()+3000;
            while (!ready() && worker.isAlive() && Pump.now()<end) Thread.sleep(10);
            if (worker.isAlive()) stop();
            worker.join(2500);
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
