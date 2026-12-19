package com.tacz.guns.client.tuning.foreign;

import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Kind;
import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Motion;
import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Outline;

/**
 * What a Counter-Strike crosshair looks like on a screen {@code height} pixels tall, and back.
 *
 * <p>Pixel formats are scaled like the game does it: by the height ratio, rounded half away from zero, and no
 * size that was set shrinks to nothing. The pre-2026 classic format uses a 480th of the screen height, with
 * the static cross four of those units out. Dynamic styles are taken at rest (no spread).
 */
public final class Cs2Look {
    private static final int[][] CLASSIC_COLORS = {{250, 50, 50}, {50, 250, 50}, {250, 250, 50}, {50, 50, 250}, {50, 250, 250}};

    public static CrosshairSpec toSpec(Cs2Crosshair c, int height) {
        var s = new CrosshairSpec();
        s.alpha = c.alpha;
        if (c.followRecoil) s.lost.add("follow_recoil");
        return c.format == Cs2Crosshair.Format.CLASSIC ? classic(c, height, s) : pixel(c, height, s);
    }

    private static CrosshairSpec classic(Cs2Crosshair c, int height, CrosshairSpec s) {
        double unit = height / 480.0;
        int[] rgb = c.colorIndex < CLASSIC_COLORS.length ? CLASSIC_COLORS[c.colorIndex] : new int[]{c.red, c.green, c.blue};
        s.rgb = rgb[0] << 16 | rgb[1] << 8 | rgb[2];
        // The engine draws a non-alpha crosshair additively at 200; plain blending at 200 is the closest look.
        if (!c.alphaEnabled) { s.alpha = 200; s.lost.add("additive"); }
        s.thickness = Math.max(1, round(c.classicThickness * unit));
        s.length = c.classicLength > 0 ? Math.max(1, round(c.classicLength * unit)) : 0;
        s.vertical = s.length;
        s.gap = Math.max(0, round((4 + c.classicGap) * unit));
        s.tStyle = c.tStyle;
        s.kind = s.length > 0 ? Kind.CROSS : Kind.DOT;
        s.dot = c.dot || s.kind == Kind.DOT;
        s.dotSize = s.thickness;
        s.motion = switch (c.style) {
            case 1, 4 -> Motion.STATIC;
            case 5 -> Motion.SHOTS;
            default -> Motion.SPREAD;
        };
        if (c.style == 2) s.lost.add("split");
        if (c.weaponGap) s.lost.add("weapon_gap");
        if (c.outlineEnabled) {
            s.outline = Outline.FULL;
            s.outlineWidth = Math.max(.5, c.outlineThickness);
            s.outlineAlpha = s.alpha;
        }
        return s;
    }

    private static CrosshairSpec pixel(Cs2Crosshair c, int height, CrosshairSpec s) {
        float scale = c.screenHeight == height || c.screenHeight <= 0 ? 1 : (float) height / c.screenHeight;
        int t = size(c.thickness, scale), length = size(c.length, scale);
        int gap = c.gap == 0 ? 0 : c.gap > 0 ? Math.max(1, round(c.gap * scale)) : Math.min(-1, round(c.gap * scale));
        s.rgb = c.red << 16 | c.green << 8 | c.blue;
        s.thickness = Math.max(1, t);
        s.length = s.vertical = length;
        s.tStyle = c.tStyle;
        s.dot = c.dot;
        s.dotSize = s.thickness;
        // A dynamic style's resting gap: nothing, or room for the dot.
        int rest = c.dot ? (int) s.thickness : 0;
        switch (c.style) {
            case 0 -> cross(s, rest, Motion.SPREAD);
            case 1 -> ring(s, rest, Motion.SPREAD);
            case 2 -> { cross(s, gap, Motion.SPREAD); if (c.splitDistance > 0) s.lost.add("split"); }
            case 3 -> ring(s, Math.max(1, gap), Motion.STATIC);
            case 5 -> cross(s, gap, Motion.SHOTS);
            case 6 -> { s.kind = Kind.DOT; s.dot = true; }
            case 7 -> { cross(s, gap, Motion.SPREAD); s.lost.add("dynamic_quad"); }
            case 8 -> {
                s.kind = Kind.BOX;
                s.gap = Math.max(0, gap);
            }
            case 9 -> {
                s.kind = Kind.QUAD;
                s.gap = Math.max(1, gap);
                s.quadSpan = Math.max(0, Math.min(1, c.splitRatio));
            }
            default -> cross(s, gap, Motion.STATIC);
        }
        if (s.kind == Kind.CROSS && s.length <= 0) s.kind = Kind.DOT;
        if (c.outlineMode != 0) {
            s.outline = c.outlineMode == 2 ? Outline.HALF : Outline.FULL;
            if (c.outlineMode == 2) s.lost.add("half_outline");
            s.outlineWidth = 1;
            s.outlineRgb = c.outlineRed << 16 | c.outlineGreen << 8 | c.outlineBlue;
            s.outlineAlpha = c.outlineAlpha;
        }
        if (c.scopeDotUsesColor || Math.abs(c.scopeDotScale - 1) > 1e-6) s.lost.add("scope_dot");
        return s;
    }

    private static void cross(CrosshairSpec s, int gap, Motion motion) {
        s.kind = Kind.CROSS;
        s.gap = Math.max(0, gap);
        s.motion = motion;
    }

    /** The game draws a ring {@code max(1, t-1)} wide whose outside is {@code r + t} out. */
    private static void ring(CrosshairSpec s, int radius, Motion motion) {
        s.kind = Kind.RING;
        double outer = Math.max(0, radius) + s.thickness, width = Math.max(1, s.thickness - 1);
        s.gap = outer - width;
        s.thickness = width;
        s.motion = motion;
    }

    /** A pixel crosshair for a screen {@code height} tall; the code keeps it the same share of any screen. */
    public static Cs2Crosshair fromSpec(CrosshairSpec s, int height) {
        var c = Cs2Crosshair.pixelDefaults();
        c.version = 1;
        c.screenHeight = Cs2Codes.clamp(height, 240, 65535);
        c.followRecoil = false;
        c.red = s.rgb >> 16 & 0xFF; c.green = s.rgb >> 8 & 0xFF; c.blue = s.rgb & 0xFF;
        c.alpha = clampLost(s, s.alpha, 0, 255);
        int t = clampLost(s, round(s.thickness), 1, 32);
        c.thickness = t;
        c.dot = s.dot;
        c.tStyle = s.tStyle && s.kind == Kind.CROSS;
        c.length = clampLost(s, round(s.length), 0, 255);
        // Keep the drawn split pieces where they are and never let a split happen.
        c.splitDistance = 127; c.innerSplitAlpha = 1; c.outerSplitAlpha = 1; c.splitRatio = 0;
        switch (s.kind) {
            case CROSS -> {
                c.style = s.motion == Motion.STATIC ? 4 : s.motion == Motion.SHOTS ? 5 : 2;
                c.gap = clampLost(s, round(s.gap), 0, 3840);
                if (Math.abs(s.vertical - s.length) >= .5) s.lost.add("vertical");
            }
            case RING -> {
                c.style = 3;
                // Invert ring(): the game draws max(1, t - 1) wide, its hole max(1, gap) + t - width out.
                int width = Math.min(31, t);
                c.thickness = width == 1 ? 1 : width + 1;
                c.gap = clampLost(s, round(s.gap) - (c.thickness - width), 1, 3840);
                if (s.motion != Motion.STATIC) s.lost.add("motion");
            }
            case BOX -> {
                c.style = 8;
                c.gap = clampLost(s, round(s.gap), 0, 3840);
                if (s.motion != Motion.STATIC) s.lost.add("motion");
            }
            case QUAD -> {
                c.style = 9;
                c.gap = clampLost(s, round(s.gap), 1, 3840);
                c.splitRatio = Math.max(0, Math.min(1, s.quadSpan));
                if (s.motion != Motion.STATIC) s.lost.add("motion");
            }
            case DOT -> c.style = 6;
        }
        if (s.dot && Math.abs(s.dotSize - t) >= .5) s.lost.add("dot_size");
        if (s.dot && s.dotAlpha >= 0 && s.dotAlpha != s.alpha) s.lost.add("dot_alpha");
        if (s.outline != Outline.NONE) {
            c.outlineMode = s.outline == Outline.HALF ? 2 : 1;
            c.outlineRed = s.outlineRgb >> 16 & 0xFF; c.outlineGreen = s.outlineRgb >> 8 & 0xFF; c.outlineBlue = s.outlineRgb & 0xFF;
            c.outlineAlpha = Cs2Codes.clamp(s.outlineAlpha, 0, 255);
            if (Math.abs(s.outlineWidth - 1) >= .5) s.lost.add("outline_width");
        } else c.outlineMode = 0;
        if (s.outer) s.lost.add("outer");
        return c;
    }

    private static int clampLost(CrosshairSpec s, int v, int min, int max) {
        if (v < min || v > max) s.lost.add("clamped");
        return Cs2Codes.clamp(v, min, max);
    }

    private static int size(int value, float scale) { return value > 0 ? Math.max(1, round(value * scale)) : value; }
    /** The engine's round: halves away from zero. */
    static int round(double v) { return (int) (Math.signum(v) * Math.floor(Math.abs(v) + .5)); }

    private Cs2Look() { }
}
