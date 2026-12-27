package com.tacz.guns.client.tuning.foreign;

import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Kind;
import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Motion;
import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Outline;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Valorant crosshair profile codes ({@code 0;P;c;5;h;0;0l;4;…}). A code lists only settings that differ from
 * the game's defaults: {@code P} primary, {@code A} aim-down-sights and {@code S} sniper sections. Only the
 * primary crosshair is imported. One Valorant unit is taken as one pixel at 1080p.
 */
public final class ValorantCode {
    public static final int REFERENCE_HEIGHT = 1080;
    private static final String[] COLORS = {"FFFFFF", "00FF00", "7FFF00", "DFFF00", "FFFF00", "00FFFF", "FF4DFF", "FF2E3B"};
    private static final Pattern NUMBER = Pattern.compile("-?[0-9]*\\.?[0-9]+");
    private static final Pattern HEX = Pattern.compile("[0-9a-fA-F]{6}(?:[0-9a-fA-F]{2})?");
    private static final Set<String> SECTIONS = Set.of("P", "A", "S");

    /** Primary crosshair settings with Valorant's defaults. */
    public static final class Profile {
        public int color, customRgb = 0xFFFFFF;
        public boolean outlines = true, dot, fade, firingOffset;
        public double outlineOpacity = .5, outlineThickness = 1, dotOpacity = 1, dotThickness = 2;
        public final Lines inner = new Lines(true, 6, 2, 3, .8, false, true);
        public final Lines outer = new Lines(true, 2, 2, 10, .35, true, true);
        public boolean otherSections;
        public boolean multipliers;
    }

    public static final class Lines {
        public boolean show, separateVertical, movementError, firingError;
        public double length, vertical, thickness, offset, opacity;

        Lines(boolean show, double length, double thickness, double offset, double opacity, boolean movement, boolean firing) {
            this.show = show; this.length = this.vertical = length; this.thickness = thickness; this.offset = offset;
            this.opacity = opacity; this.movementError = movement; this.firingError = firing;
        }
    }

    public static boolean looksLike(String text) {
        String code = text.strip();
        return code.startsWith("0;") && code.indexOf(';', 2) > 0;
    }

    /** Null when the text is not a well-formed profile code. */
    @Nullable
    public static Profile parse(String text) {
        String code = text.strip();
        if (code.length() > 2048 || !looksLike(code)) return null;
        if (code.endsWith(";")) code = code.substring(0, code.length() - 1);
        String[] t = code.split(";", -1);
        var p = new Profile();
        String section = "P";
        for (int i = 1; i < t.length; i++) {
            String key = t[i];
            if (SECTIONS.contains(key)) { section = key; continue; }
            if (i + 1 >= t.length) return null;
            String value = t[++i];
            if (key.equals("u")) {
                if (!HEX.matcher(value).matches()) return null;
                if (section.equals("P")) p.customRgb = Integer.parseInt(value.substring(0, 6), 16);
                continue;
            }
            if (!key.matches("[a-z]|[01][a-z]") || !NUMBER.matcher(value).matches()) return null;
            if (!section.equals("P")) { p.otherSections = true; continue; }
            double n = Double.parseDouble(value);
            boolean on = n != 0;
            Lines lines = key.length() == 2 ? key.charAt(0) == '0' ? p.inner : p.outer : null;
            if (lines != null) {
                switch (key.charAt(1)) {
                    case 'b' -> lines.show = on;
                    case 't' -> lines.thickness = clamp(n, 0, 10);
                    case 'l' -> { lines.length = clamp(n, 0, lines == p.inner ? 20 : 10); if (!lines.separateVertical) lines.vertical = lines.length; }
                    case 'v' -> lines.vertical = clamp(n, 0, lines == p.inner ? 20 : 10);
                    case 'g' -> lines.separateVertical = on;
                    case 'o' -> lines.offset = clamp(n, 0, lines == p.inner ? 20 : 40);
                    case 'a' -> lines.opacity = clamp(n, 0, 1);
                    case 'm' -> lines.movementError = on;
                    case 'f' -> lines.firingError = on;
                    case 's', 'e' -> { if (n != 1) p.multipliers = true; }
                    default -> { }
                }
            } else {
                switch (key) {
                    case "c" -> p.color = (int) clamp(n, 0, 8);
                    case "h" -> p.outlines = on;
                    case "t" -> p.outlineThickness = clamp(n, 1, 6);
                    case "o" -> p.outlineOpacity = clamp(n, 0, 1);
                    case "d" -> p.dot = on;
                    case "z" -> p.dotThickness = clamp(n, 1, 6);
                    case "a" -> p.dotOpacity = clamp(n, 0, 1);
                    case "f" -> p.fade = on;
                    case "m" -> p.firingOffset = on;
                    default -> { }
                }
            }
        }
        for (Lines lines : List.of(p.inner, p.outer)) if (!lines.separateVertical) lines.vertical = lines.length;
        return p;
    }

    public static int rgb(Profile p) { return p.color >= 0 && p.color < COLORS.length ? Integer.parseInt(COLORS[p.color], 16) : p.customRgb; }

    public static CrosshairSpec toSpec(Profile p, int height) {
        var s = new CrosshairSpec();
        double scale = height / (double) REFERENCE_HEIGHT;
        s.rgb = rgb(p);
        Lines inner = p.inner, outer = p.outer;
        boolean showInner = inner.show && inner.length > 0 && inner.opacity > 0;
        boolean showOuter = outer.show && outer.length > 0 && outer.opacity > 0;
        if (!showInner && showOuter) { inner = outer; outer = null; showInner = true; showOuter = false; }
        if (showInner) {
            s.kind = Kind.CROSS;
            s.length = size(inner.length, scale);
            s.vertical = size(inner.vertical, scale);
            s.thickness = Math.max(1, size(inner.thickness, scale));
            s.gap = Math.round(inner.offset * scale);
            s.alpha = opacity(inner.opacity);
            s.motion = inner.movementError ? Motion.SPREAD : inner.firingError ? Motion.SHOTS : Motion.STATIC;
        } else {
            s.kind = Kind.DOT;
            s.alpha = opacity(p.dotOpacity);
        }
        if (showOuter) {
            s.outer = true;
            s.outerLength = size(outer.length, scale);
            s.outerVertical = size(outer.vertical, scale);
            s.outerThickness = Math.max(1, size(outer.thickness, scale));
            s.outerGap = Math.round(outer.offset * scale);
            s.outerAlpha = opacity(outer.opacity);
            s.outerMoves = outer.movementError || outer.firingError;
        }
        if (p.dot) {
            s.dot = true;
            s.dotSize = Math.max(1, size(p.dotThickness, scale));
            s.dotAlpha = opacity(p.dotOpacity);
        }
        if (p.outlines) {
            s.outline = Outline.FULL;
            s.outlineWidth = Math.max(1, size(p.outlineThickness, scale));
            s.outlineRgb = 0;
            s.outlineAlpha = opacity(p.outlineOpacity);
        }
        if (p.otherSections) s.lost.add("ads_sniper");
        if (p.fade) s.lost.add("fade");
        if (p.multipliers) s.lost.add("error_multiplier");
        if (p.firingOffset) s.lost.add("firing_offset");
        return s;
    }

    /** A primary-only profile code holding the keys that differ from Valorant's defaults. */
    @Nullable
    public static String fromSpec(CrosshairSpec s, int height) {
        if (s.kind != Kind.CROSS && s.kind != Kind.DOT) return null;
        double scale = REFERENCE_HEIGHT / (double) height;
        var d = new Profile();
        Map<String, String> keys = new LinkedHashMap<>();
        int index = colorIndex(s.rgb);
        if (index != 0) keys.put("c", Integer.toString(index));
        if (index == 8) keys.put("u", String.format(Locale.ROOT, "%06XFF", s.rgb & 0xFFFFFF));
        boolean outline = s.outline != Outline.NONE;
        if (!outline) keys.put("h", "0");
        else {
            put(keys, "t", whole(s, s.outlineWidth * scale, 1, 6), d.outlineThickness);
            put(keys, "o", s.outlineAlpha / 255.0, d.outlineOpacity);
            if ((s.outlineRgb & 0xFFFFFF) != 0) s.lost.add("outline_color");
            if (s.outline == Outline.HALF) s.lost.add("half_outline");
        }
        if (s.dot) {
            keys.put("d", "1");
            put(keys, "z", whole(s, (s.dotSize > 0 ? s.dotSize : s.thickness) * scale, 1, 6), d.dotThickness);
            put(keys, "a", (s.dotAlpha >= 0 ? s.dotAlpha : s.alpha) / 255.0, d.dotOpacity);
        }
        boolean lines = s.kind == Kind.CROSS && s.length > 0;
        if (!lines) keys.put("0b", "0");
        else {
            if (s.tStyle) s.lost.add("t_style");
            put(keys, "0t", whole(s, s.thickness * scale, 1, 10), d.inner.thickness);
            double length = whole(s, s.length * scale, 0, 20), vertical = whole(s, s.vertical * scale, 0, 20);
            put(keys, "0l", length, d.inner.length);
            if (vertical != length) { keys.put("0g", "1"); keys.put("0v", num(vertical)); }
            put(keys, "0o", whole(s, s.gap * scale, 0, 20), d.inner.offset);
            put(keys, "0a", s.alpha / 255.0, d.inner.opacity);
            boolean spread = s.motion == Motion.SPREAD, shots = s.motion != Motion.STATIC;
            if (spread != d.inner.movementError) keys.put("0m", spread ? "1" : "0");
            if (shots != d.inner.firingError) keys.put("0f", shots ? "1" : "0");
        }
        if (!s.outer || s.outerLength <= 0) keys.put("1b", "0");
        else {
            put(keys, "1t", whole(s, s.outerThickness * scale, 1, 10), d.outer.thickness);
            double length = whole(s, s.outerLength * scale, 0, 10), vertical = whole(s, s.outerVertical * scale, 0, 10);
            put(keys, "1l", length, d.outer.length);
            if (vertical != length) { keys.put("1g", "1"); keys.put("1v", num(vertical)); }
            put(keys, "1o", whole(s, s.outerGap * scale, 0, 40), d.outer.offset);
            put(keys, "1a", s.outerAlpha / 255.0, d.outer.opacity);
            if (!s.outerMoves) { keys.put("1m", "0"); keys.put("1f", "0"); }
        }
        List<String> parts = new ArrayList<>(List.of("0", "P"));
        keys.forEach((k, v) -> { parts.add(k); parts.add(v); });
        return String.join(";", parts);
    }

    private static int colorIndex(int rgb) {
        for (int i = 0; i < COLORS.length; i++) if (Integer.parseInt(COLORS[i], 16) == (rgb & 0xFFFFFF)) return i;
        return 8;
    }

    private static void put(Map<String, String> keys, String key, double value, double fallback) {
        double rounded = Math.round(value * 1000) / 1000.0;
        if (Math.abs(rounded - fallback) > 1e-9) keys.put(key, num(rounded));
    }

    private static String num(double v) {
        if (v == Math.rint(v)) return Long.toString((long) v);
        return String.format(Locale.ROOT, "%.3f", v).replaceAll("0+$", "");
    }

    private static double whole(CrosshairSpec s, double v, int min, int max) {
        long n = Math.round(v);
        if (n < min || n > max) s.lost.add("clamped");
        return Math.max(min, Math.min(max, n));
    }

    private static int size(double v, double scale) { return v > 0 ? (int) Math.max(1, Math.round(v * scale)) : 0; }
    private static int opacity(double v) { return (int) Math.round(clamp(v, 0, 1) * 255); }
    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }

    private ValorantCode() { }
}
