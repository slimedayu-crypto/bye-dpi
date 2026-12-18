package dev.luma;

import android.content.*;
import android.net.*;
import java.util.*;

final class Prefs {
    final SharedPreferences p;
    final Context context;
    Prefs(Context c) { context=c.getApplicationContext(); p=context.getSharedPreferences("luma",0); }
    boolean bool(String key,boolean fallback) { return p.getBoolean(key,fallback); }
    int number(String key,int fallback) { return p.getInt(key,fallback); }
    String text(String key,String fallback) { return p.getString(key,fallback); }
    Set<String> list(String key) { return new TreeSet<>(p.getStringSet(key,Collections.emptySet())); }
    void put(String key,Object value) {
        SharedPreferences.Editor e=p.edit();
        if (value instanceof Integer) e.putInt(key,(Integer)value);
        else if (value instanceof Boolean) e.putBoolean(key,(Boolean)value);
        else e.putString(key,String.valueOf(value));
        e.apply();
    }
    void save(String key,Set<String> set) { p.edit().putStringSet(key,new HashSet<>(set)).apply(); }
    boolean vpn() { return bool("vpn",true); }
    boolean ipv6() { return bool("v6",false); }
    String quicKey() {return vpn()?"noquic":"proxyNoQuic";}
    boolean quicOff() {return bool(quicKey(),vpn());}
    int port() { return number("port",1080); }
    Dns dns() { return Dns.values()[number("dns",0)]; }
    int filter() { return number("filter",0); }
    String network() {
        ConnectivityManager m=context.getSystemService(ConnectivityManager.class);
        NetworkCapabilities caps=m.getNetworkCapabilities(m.getActiveNetwork());
        if (caps==null) return "Нет сети";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "Мобильная";
        return "Другая сеть";
    }
    String profileKey() { return "profile."+network(); }
    Strategy profile() { return Strategy.values()[number(profileKey(),Strategy.EARLY.ordinal())]; }
    String selection() {
        if (filter()==0) return "Все приложения";
        return (filter()==1?"Выбрано  ·  ":"Исключено  ·  ")+list("apps").size();
    }
}
