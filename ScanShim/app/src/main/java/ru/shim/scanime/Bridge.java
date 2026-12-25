package ru.shim.scanime;

import android.app.Service;
import android.content.*;
import android.os.IBinder;

/** Постоянная служба пересылки сканов: работает независимо от того, открыта ли клавиатура. */
public class Bridge extends Service {
    private BroadcastReceiver rx;
    private SharedPreferences p;

    @Override public void onCreate() {
        super.onCreate();
        p = getSharedPreferences("c", 0);
        rx = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
            String s = i.getStringExtra(p.getString("extra", "com.hht.datawedge.data_string"));
            if (s == null) return;
            while (s.endsWith("\n") || s.endsWith("\r")) s = s.substring(0, s.length() - 1);
            if (!s.isEmpty()) Fwd.forward(Bridge.this, p, s, Fwd.kind(i, s));
        } };
        IntentFilter f = new IntentFilter(p.getString("action", "com.hht.scanwedge"));
        f.addCategory(Intent.CATEGORY_DEFAULT);
        registerReceiver(rx, f);
    }
    @Override public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }
    @Override public void onDestroy() { try { unregisterReceiver(rx); } catch (Exception e) { } super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
