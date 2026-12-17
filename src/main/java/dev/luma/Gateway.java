package dev.luma;

import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.os.*;
import java.io.IOException;
import java.util.*;

public final class Gateway extends VpnService {
    @Override public int onStartCommand(Intent i,int flags,int id) { return Session.command(this,i); }
    @Override public void onDestroy() { Session.destroyed(this); super.onDestroy(); }
    @Override public void onRevoke() { Session.destroyed(this); super.onRevoke(); }

    ParcelFileDescriptor open(Prefs p) throws Exception {
        Builder b=new Builder().setSession("Luma").setMtu(1500)
                .addAddress("10.162.0.1",32).addRoute("0.0.0.0",0);
        if (Build.VERSION.SDK_INT>=29) b.setMetered(false);
        if (p.ipv6()) b.addAddress("fd14:62::1",128).addRoute("::",0);
        if (p.dns()!=Dns.SYSTEM) b.addDnsServer(Dns.GATEWAY);
        int filter=p.filter();
        if (filter!=1) b.addDisallowedApplication(getPackageName());
        int found=0;
        if (filter!=0) for (String pkg:p.list("apps")) {
            if (pkg.equals(getPackageName())) continue;
            try {
                if (filter==1) b.addAllowedApplication(pkg);
                else b.addDisallowedApplication(pkg);
                found++;
            } catch (PackageManager.NameNotFoundException missing) {
                // An uninstalled app must never turn an allowlist into a device-wide VPN.
            }
        }
        if (filter==1 && found==0) throw new IOException("Выбери установленные приложения для VPN");
        return b.establish();
    }
}
