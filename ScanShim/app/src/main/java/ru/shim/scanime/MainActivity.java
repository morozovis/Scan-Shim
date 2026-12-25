package ru.shim.scanime;

import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class MainActivity extends Activity {
    SharedPreferences p;
    EditText a, e, b, nat;
    CheckBox en, fw;
    RadioButton rc, rp, n1, n2, n3, n4, t1, t2, t3, t4;
    TextView last;

    EditText field(LinearLayout l, String label, String v) {
        TextView t = new TextView(this); t.setText(label); l.addView(t);
        EditText x = new EditText(this); x.setText(v); x.setSingleLine(); l.addView(x);
        return x;
    }
    Button btn(LinearLayout l, String t, View.OnClickListener c) {
        Button x = new Button(this); x.setText(t); x.setOnClickListener(c); l.addView(x); return x;
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = getSharedPreferences("c", 0);
        try { startService(new Intent(this, Bridge.class)); } catch (Exception ex) { }
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setPadding(24, 24, 24, 24);
        sv.addView(l);

        btn(l, "1. Включить клавиатуру Scan Shim", v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        btn(l, "2. Выбрать её активной", v -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());

        a = field(l, "Broadcast action (из BROADCAST INTENT SETUP на Атоле)", p.getString("action", "com.hht.scanwedge"));
        e = field(l, "String extra", p.getString("extra", "com.hht.datawedge.data_string"));
        b = field(l, "Bytes extra", p.getString("bytes", "scandata_array"));

        RadioGroup rg = new RadioGroup(this);
        rc = new RadioButton(this); rc.setText("Режим: вставить текстом (commit)"); rc.setId(1);
        rp = new RadioButton(this); rp.setText("Режим: через буфер обмена (как Миндео)"); rp.setId(2);
        rg.addView(rc); rg.addView(rp); l.addView(rg);
        (p.getString("mode", "commit").equals("paste") ? rp : rc).setChecked(true);

        en = new CheckBox(this); en.setText("Нажимать Enter после кода");
        en.setChecked(p.getBoolean("enter", true)); l.addView(en);

        fw = new CheckBox(this); fw.setText("Пересылать скан программам со своим драйвером сканера (форматы DataWedge и АТОЛ, с GS)");
        fw.setChecked(p.getBoolean("fwd", true)); l.addView(fw);
        nat = field(l, "Эти программы (через запятую): в них Scan Shim не печатает, а пересылает скан их драйверу", p.getString("native", "ru.axelot.wmsx5"));
        TextView fh = new TextView(this); fh.setText("\nФормат кода маркировки для этих программ:"); l.addView(fh);
        RadioGroup ng = new RadioGroup(this);
        n1 = new RadioButton(this); n1.setText("(01)…(21)… — без хвостов 91/92/93 (как ждёт 1С)"); n1.setId(11);
        n2 = new RadioButton(this); n2.setText("(01)…(21)…(91)…(92)… — все элементы в скобках"); n2.setId(12);
        n3 = new RadioButton(this); n3.setText("как есть, с символами GS"); n3.setId(13);
        n4 = new RadioButton(this); n4.setText("GTIN + серийный номер, без 01/21, скобок и хвостов"); n4.setId(14);
        ng.addView(n1); ng.addView(n2); ng.addView(n3); ng.addView(n4); l.addView(ng);
        String fn = p.getString("fmt_native", "short"); (fn.equals("plain") ? n4 : fn.equals("full") ? n2 : fn.equals("raw") ? n3 : n1).setChecked(true);
        TextView th = new TextView(this); th.setText("Формат при вводе в остальные программы (как клавиатура):"); l.addView(th);
        RadioGroup tg = new RadioGroup(this);
        t1 = new RadioButton(this); t1.setText("как есть, с символами GS"); t1.setId(21);
        t2 = new RadioButton(this); t2.setText("(01)…(21)… без хвостов"); t2.setId(22);
        t3 = new RadioButton(this); t3.setText("все элементы в скобках"); t3.setId(23);
        t4 = new RadioButton(this); t4.setText("GTIN + серийный номер, без 01/21, скобок и хвостов"); t4.setId(24);
        tg.addView(t1); tg.addView(t2); tg.addView(t3); tg.addView(t4); l.addView(tg);
        String ft = p.getString("fmt_type", "raw"); (ft.equals("plain") ? t4 : ft.equals("short") ? t2 : ft.equals("full") ? t3 : t1).setChecked(true);
        TextView hint = new TextView(this); hint.setText("Axelot WMS: в настройках программы выберите тип сканера DataWedge (или ATOL)."); hint.setTextSize(12); l.addView(hint);

        btn(l, "Сохранить", v -> {
            p.edit().putString("action", a.getText().toString().trim())
                .putString("extra", e.getText().toString().trim())
                .putString("bytes", b.getText().toString().trim())
                .putString("mode", rp.isChecked() ? "paste" : "commit")
                .putBoolean("enter", en.isChecked())
                .putBoolean("fwd", fw.isChecked())
                .putString("native", nat.getText().toString().trim())
                .putString("fmt_native", n4.isChecked() ? "plain" : n2.isChecked() ? "full" : n3.isChecked() ? "raw" : "short")
                .putString("fmt_type", t4.isChecked() ? "plain" : t2.isChecked() ? "short" : t3.isChecked() ? "full" : "raw").apply();
            stopService(new Intent(this, Bridge.class)); startService(new Intent(this, Bridge.class));
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show();
        });

        TextView h = new TextView(this); h.setText("\nПоследний принятый скан:"); l.addView(h);
        last = new TextView(this); l.addView(last);
        btn(l, "Обновить", v -> show());
        setContentView(sv);
    }

    void show() { last.setText(p.getString("last", "—")); }
    @Override protected void onResume() { super.onResume(); show(); }
}
