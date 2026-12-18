package com.tacz.guns.client.tuning;

import com.tacz.guns.client.renderer.crosshair.CrosshairType;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.config.client.ViewTuningConfig;
import com.tacz.guns.config.client.ViewTuningConfig.Axis;
import com.tacz.guns.config.client.ViewTuningConfig.Dimension;
import com.tacz.guns.config.client.ViewTuningConfig.Measure;
import com.tacz.guns.config.client.ViewTuningConfig.Mode;
import com.tacz.guns.config.client.ViewTuningConfig.Shape;
import com.tacz.guns.config.client.ViewTuningConfig.TextureCenter;

import java.util.Locale;
import java.util.StringJoiner;
import java.util.regex.Pattern;

/**
 * Fixed field order (not enum ordinals). Only the HUD format changed; HUD1 and HUD2 are still importable.
 * HUD3 = the 17 HUD2 fields (flags may also hold OUTER=8, OUTER_FIXED=16, INNER_FIXED=32), then outline
 * width, outline RGB, outline opacity, quad arc %, outer length, outer gap, outer thickness, outer opacity.
 */
public enum TuningShare {
    POSITION("TACZ-POS1:"), CROSSHAIR("TACZ-HUD3:");

    private final String prefix;
    TuningShare(String prefix) { this.prefix = prefix; }
    private static final String HUD1 = "TACZ-HUD1:", HUD2 = "TACZ-HUD2:";
    private static final Pattern FIXED_2 = Pattern.compile("-?[0-9]+(?:\\.[0-9]{1,2})?");
    private static final Axis[] XYZ = {Axis.X, Axis.Y, Axis.Z};

    public String encode(TuningValues values) {
        var f = new StringJoiner(",", prefix, "");
        if (this == POSITION) {
            for (Axis axis : XYZ) f.add(String.format(Locale.ROOT, "%.3f", values.get(axis.option)));
        } else {
            f.add(values.get(ViewTuningConfig.MODE).name()).add(values.get(RenderConfig.CROSSHAIR_TYPE).name())
                    .add(values.get(ViewTuningConfig.SHAPE).name()).add(values.get(ViewTuningConfig.TEXTURE_CENTER).name());
            int flags = (values.get(ViewTuningConfig.DOT) ? 1 : 0) | (values.get(ViewTuningConfig.OUTLINE) ? 2 : 0)
                    | (values.get(ViewTuningConfig.DYNAMIC) ? 4 : 0) | (values.get(ViewTuningConfig.OUTER) ? 8 : 0)
                    | (values.get(ViewTuningConfig.OUTER_FIXED) ? 16 : 0) | (values.get(ViewTuningConfig.INNER_FIXED) ? 32 : 0);
            f.add(Integer.toString(flags)).add(String.format(Locale.ROOT, "%06X", values.get(ViewTuningConfig.RGB)));
            f.add(number(values, Dimension.SIZE)).add(number(values, Dimension.LENGTH)).add(number(values, Dimension.GAP))
                    .add(number(values, Dimension.THICKNESS)).add(values.get(Measure.ASPECT.option).toString())
                    .add(number(values, Dimension.DOT_SIZE)).add(values.get(Measure.OPACITY.option).toString())
                    .add(values.get(Measure.SPREAD_SCALE.option).toString()).add(number(values, Dimension.RADIUS))
                    .add(number(values, Dimension.KICK)).add(values.get(Measure.RECOVERY.option).toString());
            f.add(number(values, Dimension.OUTLINE_WIDTH)).add(String.format(Locale.ROOT, "%06X", values.get(ViewTuningConfig.OUTLINE_RGB)))
                    .add(values.get(Measure.OUTLINE_OPACITY.option).toString()).add(values.get(Measure.QUAD_SPAN.option).toString())
                    .add(number(values, Dimension.OUTER_LENGTH)).add(number(values, Dimension.OUTER_GAP))
                    .add(number(values, Dimension.OUTER_THICKNESS)).add(values.get(Measure.OUTER_OPACITY.option).toString());
        }
        return f.toString();
    }

    private static String number(TuningValues values, Dimension d) { return String.format(Locale.ROOT, "%.2f", values.get(d.option)); }

    /** Validate into a scratch draft so even a bad final field modifies nothing. */
    public boolean decode(String clipboard, TuningValues.Draft target) {
        if (clipboard == null || clipboard.length() > 256) return false;
        String code = clipboard.strip();
        boolean v1 = this == CROSSHAIR && code.startsWith(HUD1), v2 = this == CROSSHAIR && code.startsWith(HUD2);
        if (!v1 && !v2 && !code.startsWith(prefix)) return false;
        String[] f = code.substring(v1 ? HUD1.length() : v2 ? HUD2.length() : prefix.length()).split(",", -1);
        boolean v3 = this == CROSSHAIR && !v1 && !v2;
        var parsed = new TuningValues.Draft();
        try {
            if (this == POSITION) {
                if (f.length != XYZ.length) return false;
                for (int i = 0; i < XYZ.length; i++) {
                    if (!f[i].matches("-?[0-9]+(?:\\.[0-9]{1,3})?")) return false;
                    double n = Double.parseDouble(f[i]);
                    if (!(n >= XYZ[i].min && n <= XYZ[i].max)) return false;
                    parsed.set(XYZ[i].option, n);
                }
            } else {
                if (f.length != (v1 ? 14 : v2 ? 17 : 25)) return false;
                parsed.set(ViewTuningConfig.MODE, Mode.valueOf(f[0]));
                parsed.set(RenderConfig.CROSSHAIR_TYPE, CrosshairType.valueOf(f[1]));
                var shape = Shape.valueOf(f[2]);
                if (v1 && (shape == Shape.RING || shape == Shape.LADDER) || !v3 && shape == Shape.QUAD) return false;
                parsed.set(ViewTuningConfig.SHAPE, shape);
                parsed.set(ViewTuningConfig.TEXTURE_CENTER, TextureCenter.valueOf(f[3]));
                int flags = integer(f[4], 0, v3 ? 63 : 7);
                parsed.set(ViewTuningConfig.DOT, (flags & 1) != 0);
                parsed.set(ViewTuningConfig.OUTLINE, (flags & 2) != 0);
                parsed.set(ViewTuningConfig.DYNAMIC, (flags & 4) != 0);
                if (!f[5].matches("[0-9a-fA-F]{6}")) return false;
                parsed.set(ViewTuningConfig.RGB, Integer.parseInt(f[5], 16));
                dimension(parsed, Dimension.SIZE, f[6], v1, 4, 64);
                dimension(parsed, Dimension.LENGTH, f[7], v1, 0, 24);
                dimension(parsed, Dimension.GAP, f[8], v1, 0, 16);
                dimension(parsed, Dimension.THICKNESS, f[9], v1, 1, 8);
                parsed.set(Measure.ASPECT.option, v1 ? integer(f[10], 25, 200) : measure(Measure.ASPECT, f[10]));
                dimension(parsed, Dimension.DOT_SIZE, f[11], v1, 0, 12);
                parsed.set(Measure.OPACITY.option, measure(Measure.OPACITY, f[12]));
                parsed.set(Measure.SPREAD_SCALE.option, v1 ? integer(f[13], 25, 200) : measure(Measure.SPREAD_SCALE, f[13]));
                if (v1) {
                    parsed.reset(Dimension.RADIUS.option); parsed.reset(Dimension.KICK.option); parsed.reset(Measure.RECOVERY.option);
                } else {
                    parsed.set(Dimension.RADIUS.option, decimal(Dimension.RADIUS, f[14]));
                    parsed.set(Dimension.KICK.option, decimal(Dimension.KICK, f[15]));
                    parsed.set(Measure.RECOVERY.option, measure(Measure.RECOVERY, f[16]));
                }
                if (v3) {
                    parsed.set(ViewTuningConfig.OUTER, (flags & 8) != 0);
                    parsed.set(ViewTuningConfig.OUTER_FIXED, (flags & 16) != 0);
                    parsed.set(ViewTuningConfig.INNER_FIXED, (flags & 32) != 0);
                    parsed.set(Dimension.OUTLINE_WIDTH.option, decimal(Dimension.OUTLINE_WIDTH, f[17]));
                    if (!f[18].matches("[0-9a-fA-F]{6}")) return false;
                    parsed.set(ViewTuningConfig.OUTLINE_RGB, Integer.parseInt(f[18], 16));
                    parsed.set(Measure.OUTLINE_OPACITY.option, measure(Measure.OUTLINE_OPACITY, f[19]));
                    parsed.set(Measure.QUAD_SPAN.option, measure(Measure.QUAD_SPAN, f[20]));
                    parsed.set(Dimension.OUTER_LENGTH.option, decimal(Dimension.OUTER_LENGTH, f[21]));
                    parsed.set(Dimension.OUTER_GAP.option, decimal(Dimension.OUTER_GAP, f[22]));
                    parsed.set(Dimension.OUTER_THICKNESS.option, decimal(Dimension.OUTER_THICKNESS, f[23]));
                    parsed.set(Measure.OUTER_OPACITY.option, measure(Measure.OUTER_OPACITY, f[24]));
                } else {
                    // Older codes drew a 1 GUI px black outline at the crosshair's own opacity and had no outer lines.
                    parsed.set(Dimension.OUTLINE_WIDTH.option, 1d);
                    parsed.set(ViewTuningConfig.OUTLINE_RGB, 0);
                    parsed.set(Measure.OUTLINE_OPACITY.option, parsed.get(Measure.OPACITY.option));
                    parsed.set(ViewTuningConfig.OUTER, false);
                    for (var option : new Measure[]{Measure.QUAD_SPAN, Measure.OUTER_OPACITY}) parsed.reset(option.option);
                    for (var option : new Dimension[]{Dimension.OUTER_LENGTH, Dimension.OUTER_GAP, Dimension.OUTER_THICKNESS}) parsed.reset(option.option);
                    parsed.reset(ViewTuningConfig.OUTER_FIXED);
                    parsed.reset(ViewTuningConfig.INNER_FIXED);
                }
            }
        } catch (IllegalArgumentException malformed) {
            return false;
        }
        target.merge(parsed);
        return true;
    }

    private static void dimension(TuningValues.Draft target, Dimension d, String text, boolean legacy, int min1, int max1) {
        target.set(d.option, legacy ? integer(text, min1, max1) : decimal(d, text));
    }
    private static double decimal(Dimension d, String text) {
        if (!FIXED_2.matcher(text).matches()) throw new IllegalArgumentException();
        double value = Double.parseDouble(text);
        if (!(value >= d.min && value <= d.max)) throw new IllegalArgumentException();
        return value;
    }
    private static int measure(Measure m, String text) { return integer(text, m.min, m.max); }
    private static int integer(String text, int min, int max) {
        if (!text.matches("[0-9]+")) throw new IllegalArgumentException();
        int value = Integer.parseInt(text);
        if (value < min || value > max) throw new IllegalArgumentException();
        return value;
    }
}
