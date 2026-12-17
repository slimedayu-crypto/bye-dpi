package dev.luma;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

final class Session {
    enum Stage { OFF, STARTING, ON, STOPPING }
    static Stage stage=Stage.OFF;
    static String error="";
    static long since;
    static Runnable listener;
    static final Handler main=new Handler(Looper.getMainLooper());
    static final ExecutorService serial=Executors.newSingleThreadExecutor();
    // Only retained while the foreground service owns the sockets.
    // shutdown() clears the reference, including in onDestroy and onRevoke.
    @android.annotation.SuppressLint("StaticFieldLeak")
    static Session current;
    static final String END="dev.luma.stop";
    static final int ID=157;
    static void update(Stage s) {
        stage=s;
        if (listener!=null) listener.run();
    }

    static void launch(Context c) {
        if (stage!=Stage.OFF) return;
        Prefs p=new Prefs(c);
        error="";
        update(Stage.STARTING);
        try {
            c.startForegroundService(new Intent(c,p.vpn()?Gateway.class:LocalProxy.class));
        } catch (RuntimeException ex) {
            error="Android запретил запуск. Открой Luma и попробуй снова.";
            update(Stage.OFF);
        }
    }

    final Service service;
    final Prefs p;
    final boolean vpn;
    final Strategy strategy;
    volatile Relay relay;
    Tunnel tunnel;
    ParcelFileDescriptor fd;
    volatile boolean closing;

    Session(Service s) {
        service=s; p=new Prefs(s); vpn=s instanceof Gateway; strategy=p.profile();
    }

    static int command(Service service,Intent i) {
        if (i==null || END.equals(i.getAction())) {
            if (current!=null && current.service==service) current.shutdown("");
            else service.stopSelf();
        } else if (current==null) {
            Session s=new Session(service);
            current=s;
            try {
                service.startForeground(ID,s.notification("Подключение…"));
                serial.execute(s::start);
            } catch (RuntimeException e) { s.shutdown("Не удалось запустить службу"); }
        }
        return Service.START_NOT_STICKY;
    }

    static void destroyed(Service s) {
        main.post(()->{ if (current!=null && current.service==s) current.shutdown(""); });
    }

    Notification notification(String status) {
        NotificationManager m=service.getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("connection","Подключение",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(service,0,
                new Intent(service,service.getClass()).setAction(END),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open=PendingIntent.getActivity(service,0,new Intent(service,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(service,"connection").setSmallIcon(R.drawable.ic_line)
                .setContentTitle("Luma  ·  "+(vpn?"VPN":"SOCKS5")).setContentText(status)
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open)
                .addAction(new Notification.Action.Builder(null,"Отключить",stop).build()).build();
    }

    private void start() {
        try {
            String password=vpn?UUID.randomUUID().toString():null;
            relay=new Relay(vpn?0:p.port(),password,strategy,p.ipv6(),p.bool("noquic",true),p.dns(),443,
                            e->main.post(()->shutdown(e)),Routes.live(service.getSystemService(ConnectivityManager.class)::getActiveNetwork));
            if (vpn && !closing) {
                Gateway gateway=(Gateway)service;
                fd=gateway.open(p);
                if (fd==null) throw new IOException("Android отозвал доступ к VPN");
                tunnel=new Tunnel(fd.getFd(),relay.port,password,()->main.post(()->shutdown("Туннель остановлен")));
                tunnel.awaitReady();
            }
            main.post(()->{
                if (closing) return;
                since=SystemClock.elapsedRealtime();
                String status=vpn?p.selection():Relay.LOOP+":"+relay.port;
                service.startForeground(ID,notification(strategy.title+"  ·  "+status));
                update(Stage.ON);
            });
        } catch (BindException e) { main.post(()->shutdown("Порт занят. Выбери другой порт в настройках.")); }
        catch (Exception | LinkageError e) {
            String reason=e instanceof IOException && e.getMessage()!=null?e.getMessage():"Не удалось запустить соединение";
            main.post(()->shutdown(reason));
        }
    }

    void shutdown(String message) {
        if (closing) return;
        closing=true;
        error=message;
        update(Stage.STOPPING);
        serial.execute(()->{
            if (tunnel!=null) tunnel.close();
            Pump.closeQuietly(fd);
            Pump.closeQuietly(relay);
            main.post(()->{
                service.stopForeground(Service.STOP_FOREGROUND_REMOVE);
                service.stopSelf();
                if (current==this) {
                    current=null;
                    update(Stage.OFF);
                }
            });
        });
    }
}
