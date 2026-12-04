package ru.kazan.weapons.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.Locale;

public final class Text {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private Text() {}

    public static MiniMessage mm() {
        return MM;
    }

    public static Component noItalic(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** 6.0 -> "6", 2.25 -> "2.25". */
    public static String num(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) {
            return Long.toString((long) Math.rint(v));
        }
        String s = String.format(Locale.US, "%.2f", v);
        s = s.replaceAll("0+$", "");
        s = s.replaceAll("\\.$", "");
        return s;
    }

    public static String num1(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    /** Полоска прогресса в формате MiniMessage. */
    public static String bar(double ratio, int segments) {
        int filled = (int) Math.round(MathUtil.clamp(ratio, 0, 1) * segments);
        StringBuilder sb = new StringBuilder("<green>");
        for (int i = 0; i < filled; i++) sb.append('▮');
        sb.append("<dark_gray>");
        for (int i = filled; i < segments; i++) sb.append('▯');
        return sb.toString();
    }
}
