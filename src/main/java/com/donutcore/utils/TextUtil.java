package com.donutcore.utils;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextUtil {
    private static final Pattern HEX_AMP = Pattern.compile("(?i)&#([0-9A-F]{6})");
    private static final Pattern HEX_BRACKET = Pattern.compile("(?i)<#([0-9A-F]{6})>");
    private static final Pattern HEX_BARE = Pattern.compile("(?i)#([0-9A-F]{6})");
    private static final Pattern GRADIENT = Pattern.compile("(?i)<#([0-9A-F]{6})>(.*?)</#([0-9A-F]{6})>");

    private TextUtil() {}

    public static String color(String text) {
        if (text == null || text.isEmpty()) return "";
        String s = text;

        Matcher gm = GRADIENT.matcher(s);
        StringBuffer gb = new StringBuffer();
        while (gm.find()) {
            String out = applyGradient(gm.group(2), gm.group(1), gm.group(3));
            gm.appendReplacement(gb, Matcher.quoteReplacement(out));
        }
        gm.appendTail(gb);
        s = gb.toString();

        Matcher bm = HEX_BRACKET.matcher(s);
        StringBuffer bb = new StringBuffer();
        while (bm.find()) {
            bm.appendReplacement(bb, Matcher.quoteReplacement(toSectionHex(bm.group(1))));
        }
        bm.appendTail(bb);
        s = bb.toString();

        Matcher am = HEX_AMP.matcher(s);
        StringBuffer ab = new StringBuffer();
        while (am.find()) {
            am.appendReplacement(ab, Matcher.quoteReplacement(toSectionHex(am.group(1))));
        }
        am.appendTail(ab);
        s = ab.toString();

        Matcher hm = HEX_BARE.matcher(s);
        StringBuffer hb = new StringBuffer();
        while (hm.find()) {
            hm.appendReplacement(hb, Matcher.quoteReplacement(toSectionHex(hm.group(1))));
        }
        hm.appendTail(hb);
        s = hb.toString();

        return translateAlternateColorCodes('&', s);
    }

    private static String applyGradient(String text, String startHex, String endHex) {
        if (text == null || text.isEmpty()) return "";
        Color start = new Color(Integer.parseInt(startHex, 16));
        Color end = new Color(Integer.parseInt(endHex, 16));
        String stripped = stripForLength(text);
        int len = Math.max(1, stripped.length());
        StringBuilder out = new StringBuilder();
        StringBuilder fmt = new StringBuilder();
        int visible = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '&' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                if ("0123456789abcdefklmnorx".indexOf(code) >= 0) {

                    if ("klmnor".indexOf(code) >= 0) {
                        if (code == 'r') fmt.setLength(0); else fmt.append('§').append(code);
                    }
                    i++;
                    continue;
                }
            }
            if (c == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                if ("0123456789abcdefklmnorx".indexOf(code) >= 0) {
                    if ("klmnor".indexOf(code) >= 0) {
                        if (code == 'r') fmt.setLength(0); else fmt.append('§').append(code);
                    }
                    i++;
                    continue;
                }
            }
            float ratio = len <= 1 ? 0f : (float) visible / (float) (len - 1);
            int r = (int) (start.getRed() + (end.getRed() - start.getRed()) * ratio);
            int g = (int) (start.getGreen() + (end.getGreen() - start.getGreen()) * ratio);
            int b = (int) (start.getBlue() + (end.getBlue() - start.getBlue()) * ratio);
            String hex = String.format("%02X%02X%02X", clamp(r), clamp(g), clamp(b));
            out.append(toSectionHex(hex)).append(fmt).append(c);
            visible++;
        }
        return out.toString();
    }

    private static String stripForLength(String text) {
        String s = text.replaceAll("(?i)<#[0-9A-F]{6}>", "")
                .replaceAll("(?i)</#[0-9A-F]{6}>", "")
                .replaceAll("(?i)&#[0-9A-F]{6}", "");
        s = s.replaceAll("(?i)[&§][0-9A-FK-ORX]", "");
        return s;
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    private static String toSectionHex(String hex) {
        StringBuilder sb = new StringBuilder("§x");
        for (char c : hex.toUpperCase(Locale.ROOT).toCharArray()) sb.append('§').append(c);
        return sb.toString();
    }

    private static String translateAlternateColorCodes(char altColorChar, String textToTranslate) {
        if (textToTranslate == null) return "";
        char[] b = textToTranslate.toCharArray();
        for (int i = 0; i < b.length - 1; i++) {
            if (b[i] == altColorChar && "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx".indexOf(b[i + 1]) > -1) {
                b[i] = '§';
                b[i + 1] = Character.toLowerCase(b[i + 1]);
            }
        }
        return new String(b);
    }

    public static String apply(String text, Map<String, String> placeholders) {
        if (text == null) return "";
        String result = text;
        if (placeholders != null) {
            for (Map.Entry<String, String> e : placeholders.entrySet()) {
                String key = e.getKey();
                String val = e.getValue() == null ? "" : e.getValue();
                if (key == null) continue;
                result = replaceToken(result, key, val);
                String clean = stripTokenWrappers(key);
                if (!clean.equals(key)) result = replaceToken(result, clean, val);
            }
        }
        return color(result);
    }

    private static String replaceToken(String text, String key, String val) {
        String result = text;
        result = result.replace("{" + key + "}", val);
        result = result.replace("%" + key + "%", val);

        if (key.startsWith("%") && key.endsWith("%") && key.length() > 2) {
            String k = key.substring(1, key.length() - 1);
            result = result.replace("%" + k + "%", val).replace("{" + k + "}", val);
        }
        return result;
    }

    private static String stripTokenWrappers(String key) {
        String k = key;
        if (k.startsWith("%") && k.endsWith("%") && k.length() > 2) k = k.substring(1, k.length() - 1);
        if (k.startsWith("{") && k.endsWith("}") && k.length() > 2) k = k.substring(1, k.length() - 1);
        return k;
    }

    public static List<String> applyList(List<String> lines, Map<String, String> placeholders) {
        List<String> out = new ArrayList<>();
        if (lines == null) return out;
        for (String line : lines) out.add(apply(line, placeholders));
        return out;
    }

    public static String formatCompact(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return "0";
        double abs = Math.abs(value);
        if (abs >= 1_000_000_000_000_000_000D) return trimCompact(value / 1_000_000_000_000_000_000D) + "qi";
        if (abs >= 1_000_000_000_000_000D) return trimCompact(value / 1_000_000_000_000_000D) + "qa";
        if (abs >= 1_000_000_000_000D) return trimCompact(value / 1_000_000_000_000D) + "q";
        if (abs >= 1_000_000_000D) return trimCompact(value / 1_000_000_000D) + "b";
        if (abs >= 1_000_000D) return trimCompact(value / 1_000_000D) + "m";
        if (abs >= 1_000D) return trimCompact(value / 1_000D) + "k";
        if (value == (long) value) return String.format(Locale.US, "%d", (long) value);
        return trimCompact(value);
    }

    private static String trimCompact(double v) {
        double rounded = Math.round(v * 10.0) / 10.0;
        if (rounded == (long) rounded) return String.format(Locale.US, "%d", (long) rounded);
        String s = String.format(Locale.US, "%.1f", rounded);
        if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
        return s;
    }

    private static String trimTrailing(String s) {
        if (s.indexOf('.') < 0) return s;
        String r = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return r.isEmpty() ? "0" : r;
    }

    public static String formatMoney(double value) {
        return formatCompact(value);
    }

    public static String formatMoneyPlain(double value) {
        return formatCompact(value);
    }
}
