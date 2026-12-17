package dev.luma;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

public final class LocalProxy extends Service {
    @Override public int onStartCommand(Intent i,int flags,int id) { return Session.command(this,i); }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onDestroy() { Session.destroyed(this); super.onDestroy(); }
}
