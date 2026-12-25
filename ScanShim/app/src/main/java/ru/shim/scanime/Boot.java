package ru.shim.scanime;

import android.content.*;

/** Запуск службы пересылки при загрузке ТСД и после обновления Scan Shim. */
public class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        try { c.startService(new Intent(c, Bridge.class)); } catch (Exception e) { }
    }
}
