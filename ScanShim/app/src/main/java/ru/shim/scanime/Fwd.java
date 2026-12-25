package ru.shim.scanime;

import android.content.*;
import java.util.*;

/** Тип кода, формат GS1 и пересылка скана программам со своим драйвером сканера (Axelot WMS и т.п.). */
final class Fwd {
    // ---- пересылка скана программам со своим драйвером сканера (Axelot WMS и т.п.) ----
    // Тип кода: 193 у ScanWedge — DataMatrix; остальное определяем по содержимому.
    static String kind(Intent i, String s) {
        int t = i.getIntExtra("com.hht.datawedge.label_type", -1);
        boolean gs1 = s.indexOf('\u001d') >= 0 || (s.startsWith("01") && s.length() > 16 && s.substring(2, 16).matches("\\d{14}"));
        if (t == 193) return gs1 ? "GS1DM" : "DM";
        if (s.matches("\\d{13}")) return "EAN13";
        if (s.matches("\\d{8}")) return "EAN8";
        if (s.matches("\\d{12}")) return "UPCA";
        if (gs1) return "GS1128";
        return "C128";
    }
    static String dwLabel(String k) {
        switch (k) { case "GS1DM": return "LABEL-TYPE-GS1-DATAMATRIX"; case "DM": return "LABEL-TYPE-DATAMATRIX";
            case "EAN13": return "LABEL-TYPE-EAN13"; case "EAN8": return "LABEL-TYPE-EAN8"; case "UPCA": return "LABEL-TYPE-UPCA";
            case "GS1128": return "LABEL-TYPE-EAN128"; default: return "LABEL-TYPE-CODE128"; }
    }
    static String atolLabel(String k) {
        switch (k) { case "GS1DM": case "DM": return "Data Matrix"; case "EAN13": return "EAN-13"; case "EAN8": return "EAN-8";
            case "UPCA": return "UPC-A"; case "GS1128": return "EAN-128"; default: return "Code 128"; }
    }
    // ---- GS1: сырой код с GS -> "(01)...(21)..." ----
    // AI с фиксированной длиной данных (без учёта самого AI)
    static int fixedLen(String ai) {
        switch (ai) {
            case "00": return 18; case "01": case "02": return 14; case "20": return 2;
            case "11": case "12": case "13": case "15": case "16": case "17": return 6;
            case "8005": return 6; case "7003": return 10; case "410": case "411": case "412": case "413": case "414": return 13;
        }
        if (ai.length() == 4 && ai.charAt(0) == '3' && ai.charAt(1) >= '1' && ai.charAt(1) <= '6') return 6;   // 31xx..36xx вес/размеры
        return 0;   // переменная длина: до GS или до конца
    }
    // распознать AI в позиции i
    static String aiAt(String s, int i) {
        String[] four = {"8005", "7003", "3103", "3100", "3101", "3102", "3104", "3105", "3300", "3301", "3302", "3303", "3304", "3305"};
        for (String a : four) if (s.startsWith(a, i)) return a;
        if (i + 2 <= s.length() && s.charAt(i) == '3' && s.charAt(i + 1) >= '1' && s.charAt(i + 1) <= '6' && i + 4 <= s.length() && s.substring(i, i + 4).matches("\\d{4}")) return s.substring(i, i + 4);
        String[] three = {"240", "241", "250", "251", "253", "254", "410", "411", "412", "413", "414", "420", "421", "422"};
        for (String a : three) if (s.startsWith(a, i)) return a;
        String[] two = {"00", "01", "02", "10", "11", "12", "13", "15", "16", "17", "20", "21", "22", "30", "37", "90", "91", "92", "93", "94", "95", "96", "97", "98", "99"};
        for (String a : two) if (s.startsWith(a, i)) return a;
        return null;
    }
    /** full=false: только (01) и (21), как ждёт 1С/Axelot; full=true: все элементы. Не GS1 — без изменений. */
    static String gs1Brackets(String s, boolean full) {
        if (s.length() < 18 || !s.startsWith("01") || !s.substring(2, 16).matches("\\d{14}")) return s;
        StringBuilder out = new StringBuilder(); int i = 0;
        while (i < s.length()) {
            if (s.charAt(i) == 29) { i++; continue; }
            String ai = aiAt(s, i); if (ai == null) return s;
            i += ai.length();
            int fl = fixedLen(ai); String v;
            if (fl > 0) { if (i + fl > s.length()) return s; v = s.substring(i, i + fl); i += fl; }
            else {
                int e = s.indexOf(29, i); boolean noGs = e < 0; if (noGs) e = s.length();
                if ("21".equals(ai) && (noGs || e - i > 20)) {   // GS пропущен производителем: серийник ЧЗ обычно 13, 7 или 6 символов
                    int n = MarkCode.serialEnd(s.substring(i, e)), cut = n > 0 ? i + n : -1;
                    if (cut > 0) e = cut;
                }
                if ("91".equals(ai) && noGs && e - i > 26 && s.startsWith("92", i + 4)) e = i + 4;   // 91 (4 знака) и 92 без GS между ними
                v = s.substring(i, e); i = e;
            }
            if (full || "01".equals(ai) || "21".equals(ai)) out.append('(').append(ai).append(')').append(v);
        }
        return out.length() > 0 ? out.toString() : s;
    }
    static String fmt(String s, String mode) {
        if ("full".equals(mode)) return gs1Brackets(s, true);
        if ("short".equals(mode)) return gs1Brackets(s, false);
        if ("plain".equals(mode)) return MarkCode.plain(s);
        return s;
    }

    static Set<String> natives(SharedPreferences p) {
        Set<String> r = new HashSet<>();
        for (String x : p.getString("native", "ru.axelot.wmsx5").split("[,;\\s]+")) if (!x.isEmpty()) r.add(x);
        return r;
    }
    static void forward(Context ctx, SharedPreferences p, String raw, String k) {
        if (!p.getBoolean("fwd", true)) return;
        String s = fmt(raw, p.getString("fmt_native", "short"));
        long now = System.currentTimeMillis();
        for (String pkg : natives(p)) {
            // формат Zebra DataWedge (Axelot: тип сканера DataWedge, action ru.axelot.dw)
            Intent dw = new Intent(p.getString("dw_action", "ru.axelot.dw"));
            dw.addCategory(Intent.CATEGORY_DEFAULT); dw.setPackage(pkg);
            dw.putExtra("com.symbol.datawedge.data_string", s);
            dw.putExtra("com.symbol.datawedge.label_type", dwLabel(k));
            dw.putExtra("com.symbol.datawedge.source", "scanner");
            dw.putExtra("com.symbol.datawedge.data_dispatch_time", String.valueOf(now));
            ctx.sendBroadcast(dw);
            // формат новых АТОЛ (Axelot: тип сканера ATOL)
            Intent at = new Intent("com.xcheng.scanner.action.BARCODE_DECODING_BROADCAST");
            at.setPackage(pkg);
            at.putExtra("EXTRA_BARCODE_DECODING_DATA", s);
            at.putExtra("EXTRA_BARCODE_DECODING_SYMBOLE", atolLabel(k));
            ctx.sendBroadcast(at);
        }
    }

}
