package com.tacz.guns.client.tuning.foreign;

import javax.annotation.Nullable;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Counter-Strike crosshair share codes and console commands. Byte layouts follow the public format
 * descriptions; this is an independent implementation.
 *
 * <p>Both code families hold one big number written in base 57, least significant character first,
 * whose bytes are {@code [checksum, version, ...]} with {@code checksum = sum(bytes[1..]) mod 256}.
 */
public final class Cs2Codes {
    static final String DICTIONARY = "ABCDEFGHJKLMNOPQRSTUVWXYZabcdefhijkmnopqrstuvwxyz23456789";
    private static final BigInteger BASE = BigInteger.valueOf(DICTIONARY.length());
    private static final Pattern CURRENT = Pattern.compile("CS[" + DICTIONARY + "]{44}");
    private static final Pattern LEGACY = Pattern.compile("CSGO(-?[" + DICTIONARY + "]{5}){5}");
    /** {@code name value} pairs, optionally quoted, separated by new lines or semicolons. */
    private static final Pattern COMMAND = Pattern.compile("(?i)\\b((?:cl_crosshair|cl_fixedcrosshairgap|cl_ironsight)[a-z_]*)\\s+\"?(-?[0-9]*\\.?[0-9]+)\"?");

    public static boolean looksLikeCode(String text) {
        return CURRENT.matcher(text).matches() || LEGACY.matcher(text).matches();
    }

    /** {@code CS…} or {@code CSGO-…}; null when the game itself would refuse the code. */
    @Nullable
    public static Cs2Crosshair decode(String text) {
        String code = text.strip();
        if (CURRENT.matcher(code).matches()) {
            int[] b = bytes(code.substring(2), 32);
            if (b == null || !checksum(b) || b[1] != 1) return null;
            return current(b);
        }
        if (LEGACY.matcher(code).matches()) {
            int[] b = bytes(code.substring(4).replace("-", ""), 18);
            if (b == null || !checksum(b)) return null;
            return switch (b[1]) {
                case 1 -> classic(b);
                case 3, 4 -> pixel(b, b[1]);
                // There is no published version 2 layout; CS2 refuses those codes.
                default -> null;
            };
        }
        return null;
    }

    /** The {@code CS…} code CS2 writes since its 2026-10 update. Values are clamped to what the code can hold. */
    public static String encode(Cs2Crosshair c) {
        int[] b = new int[32];
        b[1] = 1;
        int height = clamp(c.screenHeight, 240, 65535);
        b[2] = height & 0xFF; b[3] = height >> 8;
        b[4] = clamp(c.style, 0, 9) | (c.followRecoil ? 0x20 : 0) | (c.dot ? 0x40 : 0) | (c.tStyle ? 0x80 : 0);
        b[5] = clamp(c.red, 0, 255); b[6] = clamp(c.green, 0, 255); b[7] = clamp(c.blue, 0, 255); b[8] = clamp(c.alpha, 0, 255);
        b[9] = clamp(c.outlineRed, 0, 255); b[10] = clamp(c.outlineGreen, 0, 255);
        b[11] = clamp(c.outlineBlue, 0, 255); b[12] = clamp(c.outlineAlpha, 0, 255);
        b[13] = clamp(c.thickness, 0, 32) | clamp(c.outlineMode, 0, 2) << 6;
        int gap = clamp(c.gap, -3840, 3840);
        b[14] = gap & 0xFF; b[15] = (gap >> 8) & 0xFF;
        b[16] = clamp(c.length, 0, 255);
        b[17] = clamp(c.spreadLimit, 0, 255);
        long bits = clamp(c.splitDistance, 0, 127)
                | (long) steps(c.innerSplitAlpha, 0, 1, 0) << 7
                | (long) steps(c.outerSplitAlpha, .3, 1, 30) << 14
                | (long) steps(c.splitRatio, 0, 1, 0) << 21
                | (c.scopeDotUsesColor ? 1L : 0) << 28;
        for (int i = 0; i < 4; i++) b[18 + i] = (int) (bits >>> 8 * i) & 0xFF;
        b[22] = steps(c.scopeDotScale, .1, 2, 10);
        b[0] = sum(b) & 0xFF;
        return "CS" + chars(b, 44);
    }

    // ---- console commands -------------------------------------------------------------------------

    /** True when the text contains at least one crosshair command. */
    public static boolean looksLikeCommands(String text) { return COMMAND.matcher(text).find(); }

    /**
     * A pasted autoexec or console line. Names the player did not list keep the game's defaults. Null when no
     * crosshair command is present. Uses the newer pixel family as soon as any of its names appears.
     */
    @Nullable
    public static Cs2Crosshair parseCommands(String text) {
        Map<String, Double> values = new HashMap<>();
        Matcher m = COMMAND.matcher(text);
        while (m.find()) {
            try { values.put(m.group(1).toLowerCase(Locale.ROOT), Double.parseDouble(m.group(2))); }
            catch (NumberFormatException ignored) { return null; }
        }
        if (values.isEmpty()) return null;
        boolean pixel = values.containsKey("cl_crosshair_length") || values.containsKey("cl_crosshair_gap")
                || values.containsKey("cl_crosshair_thickness") || values.containsKey("cl_crosshair_screen_height")
                || values.containsKey("cl_crosshaircolor_a") || values.containsKey("cl_crosshairoutline_a");
        Cs2Crosshair c = pixel ? Cs2Crosshair.pixelDefaults() : Cs2Crosshair.classicDefaults();
        var v = new Commands(values);
        c.style = v.integer("cl_crosshairstyle", c.style, 0, pixel ? 9 : 5);
        c.dot = v.flag("cl_crosshairdot", c.dot);
        c.tStyle = v.flag("cl_crosshair_t", c.tStyle);
        c.followRecoil = v.flag("cl_crosshair_recoil", c.followRecoil);
        c.red = v.integer("cl_crosshaircolor_r", c.red, 0, 255);
        c.green = v.integer("cl_crosshaircolor_g", c.green, 0, 255);
        c.blue = v.integer("cl_crosshaircolor_b", c.blue, 0, 255);
        c.splitDistance = v.integer("cl_crosshair_dynamic_splitdist", c.splitDistance, 0, 127);
        c.innerSplitAlpha = v.number("cl_crosshair_dynamic_splitalpha_innermod", c.innerSplitAlpha, 0, 1);
        c.outerSplitAlpha = v.number("cl_crosshair_dynamic_splitalpha_outermod", c.outerSplitAlpha, .3, 1);
        c.splitRatio = v.number("cl_crosshair_dynamic_maxdist_splitratio", c.splitRatio, 0, 1);
        if (pixel) {
            c.version = 0;
            // In the console these commands keep the player's own cl_crosshair_screen_height, which the settings
            // menu records as the resolution they were set at. Without it, the sizes are pixels of this screen.
            c.screenHeight = values.containsKey("cl_crosshair_screen_height")
                    ? v.integer("cl_crosshair_screen_height", c.screenHeight, 240, 65535) : 0;
            if (c.screenHeight == 0) c.assumed.add("screen_height");
            c.alpha = v.integer("cl_crosshaircolor_a", c.alpha, 0, 255);
            c.outlineMode = v.integer("cl_crosshair_drawoutline", c.outlineMode, 0, 2);
            c.outlineRed = v.integer("cl_crosshairoutline_r", c.outlineRed, 0, 255);
            c.outlineGreen = v.integer("cl_crosshairoutline_g", c.outlineGreen, 0, 255);
            c.outlineBlue = v.integer("cl_crosshairoutline_b", c.outlineBlue, 0, 255);
            c.outlineAlpha = v.integer("cl_crosshairoutline_a", c.outlineAlpha, 0, 255);
            c.gap = v.integer("cl_crosshair_gap", c.gap, -3840, 3840);
            c.length = v.integer("cl_crosshair_length", c.length, 0, 255);
            c.thickness = v.integer("cl_crosshair_thickness", c.thickness, 0, 32);
            c.spreadLimit = v.integer("cl_crosshair_dynamic_spread_limit", c.spreadLimit, 0, 255);
            c.scopeDotScale = v.number("cl_ironsight_dot_scale", c.scopeDotScale, .1, 2);
            c.scopeDotUsesColor = v.flag("cl_ironsight_usecrosshaircolor", c.scopeDotUsesColor);
            boolean bars = c.style == 0 || c.style == 2 || c.style == 4 || c.style == 5 || c.style == 7;
            boolean gapped = c.style != 0 && c.style != 1 && c.style != 6;
            assume(c, values, "cl_crosshair_length", bars, "length", c.length);
            assume(c, values, "cl_crosshair_gap", gapped, "gap", c.gap);
            assume(c, values, "cl_crosshair_thickness", true, "thickness", c.thickness);
        } else {
            c.colorIndex = v.integer("cl_crosshaircolor", c.colorIndex, 0, 5);
            c.alpha = v.integer("cl_crosshairalpha", c.alpha, 0, 255);
            c.alphaEnabled = v.flag("cl_crosshairusealpha", c.alphaEnabled);
            c.classicGap = v.number("cl_crosshairgap", c.classicGap, -100, 100);
            c.classicLength = v.number("cl_crosshairsize", c.classicLength, 0, 100);
            c.classicThickness = v.number("cl_crosshairthickness", c.classicThickness, 0, 100);
            c.outlineEnabled = v.flag("cl_crosshair_drawoutline", c.outlineEnabled);
            c.outlineThickness = v.number("cl_crosshair_outlinethickness", c.outlineThickness, .1, 3);
            c.weaponGap = v.flag("cl_crosshairgap_useweaponvalue", c.weaponGap);
            c.fixedGap = v.number("cl_fixedcrosshairgap", c.fixedGap, -100, 100);
            assume(c, values, "cl_crosshairsize", true, "length", c.classicLength);
            assume(c, values, "cl_crosshairgap", true, "gap", c.classicGap);
            assume(c, values, "cl_crosshairthickness", true, "thickness", c.classicThickness);
        }
        return c;
    }

    /** Notes a size the commands left at the game's default, when the style draws it. */
    private static void assume(Cs2Crosshair c, Map<String, Double> values, String name, boolean used, String id, double value) {
        if (!used || values.containsKey(name)) return;
        String text = value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
        c.assumed.add(id + ":" + text);
    }

    /** The console commands for a pixel crosshair, one per line, in the order CS2's export uses. */
    public static String commands(Cs2Crosshair c) {
        var s = new StringBuilder();
        line(s, "cl_crosshair_drawoutline", c.outlineMode);
        line(s, "cl_crosshair_dynamic_maxdist_splitratio", fmt(c.splitRatio));
        line(s, "cl_crosshair_dynamic_splitalpha_innermod", fmt(c.innerSplitAlpha));
        line(s, "cl_crosshair_dynamic_splitalpha_outermod", fmt(c.outerSplitAlpha));
        line(s, "cl_crosshair_dynamic_splitdist", c.splitDistance);
        line(s, "cl_crosshair_dynamic_spread_limit", c.spreadLimit);
        line(s, "cl_crosshair_gap", c.gap);
        line(s, "cl_crosshair_length", c.length);
        line(s, "cl_crosshair_recoil", c.followRecoil ? 1 : 0);
        line(s, "cl_crosshair_screen_height", c.screenHeight);
        line(s, "cl_crosshair_t", c.tStyle ? 1 : 0);
        line(s, "cl_crosshair_thickness", c.thickness);
        line(s, "cl_crosshaircolor_a", c.alpha);
        line(s, "cl_crosshaircolor_b", c.blue);
        line(s, "cl_crosshaircolor_g", c.green);
        line(s, "cl_crosshaircolor_r", c.red);
        line(s, "cl_crosshairdot", c.dot ? 1 : 0);
        line(s, "cl_crosshairoutline_a", c.outlineAlpha);
        line(s, "cl_crosshairoutline_b", c.outlineBlue);
        line(s, "cl_crosshairoutline_g", c.outlineGreen);
        line(s, "cl_crosshairoutline_r", c.outlineRed);
        line(s, "cl_crosshairstyle", c.style);
        return s.toString().strip();
    }

    private static void line(StringBuilder s, String name, Object value) { s.append(name).append(" \"").append(value).append("\"\n"); }
    private static String fmt(double v) {
        String text = String.format(Locale.ROOT, "%.2f", v);
        return text.contains(".") ? text.replaceAll("0+$", "").replaceAll("\\.$", "") : text;
    }

    private record Commands(Map<String, Double> values) {
        int integer(String name, int fallback, int min, int max) {
            Double v = values.get(name);
            return v == null ? fallback : clamp((int) Math.round(v), min, max);
        }
        double number(String name, double fallback, double min, double max) {
            Double v = values.get(name);
            return v == null ? fallback : Math.max(min, Math.min(max, v));
        }
        boolean flag(String name, boolean fallback) {
            Double v = values.get(name);
            return v == null ? fallback : v != 0;
        }
    }

    // ---- layouts ----------------------------------------------------------------------------------

    private static Cs2Crosshair current(int[] b) {
        int height = b[2] | b[3] << 8;
        if (height == 0) return null;
        var c = new Cs2Crosshair();
        c.version = 1;
        c.screenHeight = Math.max(240, height);
        c.style = Math.min(b[4] & 0x1F, 9);
        c.followRecoil = (b[4] & 0x20) != 0;
        c.dot = (b[4] & 0x40) != 0;
        c.tStyle = (b[4] & 0x80) != 0;
        c.red = b[5]; c.green = b[6]; c.blue = b[7]; c.alpha = b[8];
        c.outlineRed = b[9]; c.outlineGreen = b[10]; c.outlineBlue = b[11]; c.outlineAlpha = b[12];
        c.thickness = Math.min(b[13] & 0x3F, 32);
        c.outlineMode = Math.min(b[13] >>> 6, 2);
        c.gap = clamp((short) (b[14] | b[15] << 8), -3840, 3840);
        c.length = b[16];
        c.spreadLimit = b[17];
        long bits = b[18] | b[19] << 8 | b[20] << 16 | (long) b[21] << 24;
        c.splitDistance = (int) (bits & 0x7F);
        c.innerSplitAlpha = Math.min((bits >> 7) & 0x7F, 100) / 100.0;
        c.outerSplitAlpha = (Math.min((bits >> 14) & 0x7F, 70) + 30) / 100.0;
        c.splitRatio = Math.min((bits >> 21) & 0x7F, 100) / 100.0;
        c.scopeDotUsesColor = ((bits >>> 28) & 1) == 1;
        c.scopeDotScale = Math.min((b[22] + 10) / 100.0, 2);
        return c;
    }

    /** CSGO- version 3 (2026-09-23) and 4 (2026-09-24): pixels, the outline always black. */
    private static Cs2Crosshair pixel(int[] b, int version) {
        var c = new Cs2Crosshair();
        c.version = version;
        c.style = b[2] & 0xF;
        c.followRecoil = (b[2] & 0x10) != 0;
        c.dot = (b[2] & 0x40) != 0;
        c.tStyle = (b[2] & 0x80) != 0;
        c.red = b[3]; c.green = b[4]; c.blue = b[5]; c.alpha = b[6];
        c.gap = b[7]; c.length = b[8]; c.spreadLimit = b[9];
        long bits = b[10] | b[11] << 8 | b[12] << 16 | (long) b[13] << 24;
        c.splitDistance = (int) (bits & 0x7F);
        c.innerSplitAlpha = ((bits >> 7) & 0x1F) / 20.0;
        c.outerSplitAlpha = (((bits >> 12) & 0xF) + 6) / 20.0;
        c.splitRatio = ((bits >> 16) & 0x7F) / 100.0;
        c.thickness = (int) ((bits >> 23) & 0x1F);
        int height = b[14] | b[15] << 8;
        c.screenHeight = height == 0 ? 1080 : Math.max(240, height);
        c.outlineMode = version == 3 ? ((b[2] & 0x20) != 0 ? 1 : 0) : Math.min((b[13] >> 4) & 3, 2);
        c.outlineAlpha = c.alpha;
        return c;
    }

    /** CSGO- version 1: CS:GO and CS2 before the rebuild, tenths of the classic unit. */
    private static Cs2Crosshair classic(int[] b) {
        var c = new Cs2Crosshair();
        c.version = 1;
        c.format = Cs2Crosshair.Format.CLASSIC;
        c.classicGap = (byte) b[2] / 10.0;
        c.outlineThickness = b[3] / 2.0;
        c.red = b[4]; c.green = b[5]; c.blue = b[6]; c.alpha = b[7];
        c.splitDistance = b[8] & 7;
        c.followRecoil = (b[8] & 0x80) != 0;
        c.fixedGap = (byte) b[9] / 10.0;
        c.colorIndex = b[10] & 7;
        c.outlineEnabled = (b[10] & 8) != 0;
        c.innerSplitAlpha = (b[10] >> 4) / 10.0;
        c.outerSplitAlpha = (b[11] & 0xF) / 10.0;
        c.splitRatio = (b[11] >> 4) / 10.0;
        c.classicThickness = b[12] / 10.0;
        int flags = b[13] >> 4;
        c.dot = (flags & 1) != 0;
        c.weaponGap = (flags & 2) != 0;
        c.alphaEnabled = (flags & 4) != 0;
        c.tStyle = (flags & 8) != 0;
        c.style = (b[13] & 0xF) >> 1;
        c.classicLength = b[14] / 10.0;
        return c;
    }

    // ---- container --------------------------------------------------------------------------------

    @Nullable
    private static int[] bytes(String chars, int length) {
        BigInteger big = BigInteger.ZERO;
        for (int i = chars.length() - 1; i >= 0; i--) {
            big = big.multiply(BASE).add(BigInteger.valueOf(DICTIONARY.indexOf(chars.charAt(i))));
        }
        if (big.bitLength() > 8 * length) return null;
        byte[] raw = big.toByteArray();
        int[] out = new int[length];
        for (int i = 0; i < Math.min(raw.length, length); i++) out[length - 1 - i] = raw[raw.length - 1 - i] & 0xFF;
        return out;
    }

    private static String chars(int[] bytes, int count) {
        byte[] raw = new byte[bytes.length + 1];
        for (int i = 0; i < bytes.length; i++) raw[i + 1] = (byte) bytes[i];
        BigInteger big = new BigInteger(raw);
        var s = new StringBuilder();
        for (int i = 0; i < count; i++) {
            BigInteger[] qr = big.divideAndRemainder(BASE);
            s.append(DICTIONARY.charAt(qr[1].intValue()));
            big = qr[0];
        }
        return s.toString();
    }

    private static boolean checksum(int[] b) { return b[0] == (sum(b) & 0xFF); }
    private static int sum(int[] b) { int s = 0; for (int i = 1; i < b.length; i++) s += b[i]; return s; }
    private static int steps(double value, double min, double max, int offset) {
        return (int) Math.round(Math.max(min, Math.min(max, value)) * 100) - offset;
    }
    static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    private Cs2Codes() { }
}
