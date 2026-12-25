package ru.shim.scanime;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Код маркировки Честного знака: короткий вид «GTIN + серийный номер» и поиск конца серии, если нет GS. */
final class MarkCode {
    private static final char GS = 29;
    private static final Pattern HEAD = Pattern.compile("^(?:\\(01\\)|01)([0-9]{14})(?:\\(21\\)|21)(.+)$", Pattern.DOTALL);
    /** Хвост проверки: 91+4 знака+92+подпись либо 93+4 знака в самом конце. */
    private static final Pattern TAIL = Pattern.compile("^(?:91.{4}92.{20,}|93.{4})$", Pattern.DOTALL);
    /** Длины серийного номера; 13 — самая частая, проверяется первой. */
    private static final int[] SERIAL = {13, 7, 6, 8, 5, 12, 20};

    private MarkCode() {}

    /** Серия и всё за ней без GS -> длина серии или -1, если хвоста нет. */
    static int serialEnd(String s) {
        if (s.length() == 13 || s.length() == 20) return -1;   // это серия целиком
        for (int n : SERIAL) if (s.length() > n && (TAIL.matcher(s.substring(n)).matches() || s.startsWith("8005", n))) return n;
        return -1;
    }

    /** 01 GTIN 21 СЕРИЯ [хвост] -> GTIN + СЕРИЯ без 01, 21, скобок и GS. Остальные коды — без изменений. */
    static String plain(String code) {
        String s = code;
        if (s.startsWith("]d2") || s.startsWith("]C1") || s.startsWith("]Q3")) s = s.substring(3);
        while (!s.isEmpty() && s.charAt(0) == GS) s = s.substring(1);
        Matcher m = HEAD.matcher(s);
        if (!m.matches()) return code;
        String serial = m.group(2);
        int e = serial.indexOf(GS);
        if (e == 0) return code;
        if (e < 0) e = serialEnd(serial);
        return m.group(1) + (e > 0 ? serial.substring(0, e) : serial);
    }
}
