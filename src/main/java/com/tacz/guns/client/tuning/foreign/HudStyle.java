package com.tacz.guns.client.tuning.foreign;

import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Kind;
import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Motion;
import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Outline;
import com.tacz.guns.config.client.ViewTuningConfig.Shape;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The TaCZ designer crosshair as plain values (GUI pixels), mirroring the {@code TACZ-HUD3} fields. Kept free
 * of config objects so the foreign conversions can be unit tested; {@code ForeignCrosshairs} copies it to and
 * from a draft. Defaults equal the config defaults.
 */
public final class HudStyle {
    public Shape shape = Shape.CROSS;
    public boolean dot = true, outline, dynamic, outer, outerMoves = true, innerFixed;
    public int rgb = 0xFFFFFF, aspect = 100, opacity = 230, spread = 100, recovery = 300;
    public double length = 4, gap = 2, thickness = 1, dotSize = 0, radius = 6, kick = 3;
    public double outlineWidth = 1;
    public int outlineRgb = 0, outlineOpacity = 230, quadSpan = 35;
    public double outerLength = 2, outerGap = 10, outerThickness = 1;
    public int outerOpacity = 90;

    /** Settings that did not survive a conversion; translation suffixes. */
    public final Set<String> lost = new LinkedHashSet<>();

    // Ranges of the HUD3 fields (and of the config entries behind them).
    public static final double MAX_LENGTH = 96, MIN_GAP = -32, MAX_GAP = 96, MIN_T = .05, MAX_T = 32, MAX_DOT = 48, MAX_RADIUS = 128;
    public static final double MIN_OUTLINE = .05, MAX_OUTLINE = 8, MAX_OUTER_GAP = 192;

    /**
     * A foreign crosshair drawn in physical pixels, divided into GUI pixels by {@code guiScale}. Values are
     * rounded to hundredths because that is the precision the HUD code stores.
     */
    public static HudStyle fromSpec(CrosshairSpec s, double guiScale) {
        var h = new HudStyle();
        h.lost.addAll(s.lost);
        double g = guiScale;
        h.rgb = s.rgb & 0xFFFFFF;
        h.opacity = clampInt(h, s.alpha, 0, 255);
        double t = s.thickness / g;
        h.thickness = fit(h, t, MIN_T, MAX_T);
        h.dot = s.dot;
        double dotGui = s.dot ? s.dotSize / g : 0;
        h.dotSize = s.dot ? fit(h, dotGui, 0, MAX_DOT) : 0;
        switch (s.kind) {
            case CROSS, DOT -> {
                boolean lines = s.kind == Kind.CROSS && s.length > 0;
                h.length = lines ? fit(h, s.length / g, 0, MAX_LENGTH) : 0;
                if (!lines) h.shape = Shape.CROSS;
                else if (s.tStyle) h.shape = Shape.T;
                else if (s.vertical <= 0) h.shape = Shape.SIDES;
                else h.shape = Shape.CROSS;
                if (lines && s.vertical > 0) h.aspect = clampInt(h, (int) Math.round(100 * s.vertical / s.length), 10, 400);
                // The designer measures its gap from the edge of the thicker of the line and the dot.
                h.gap = fit(h, s.gap / g - Math.max(t, dotGui) / 2, MIN_GAP, MAX_GAP);
                if (!lines && !s.dot) h.lost.add("empty");
            }
            case RING -> {
                h.shape = Shape.RING;
                h.radius = fit(h, s.gap / g, 0, MAX_RADIUS);
            }
            case QUAD -> {
                h.shape = Shape.QUAD;
                h.radius = fit(h, s.gap / g, 0, MAX_RADIUS);
                h.quadSpan = clampInt(h, (int) Math.round(s.quadSpan * 100), 1, 100);
            }
            case BOX -> {
                // BOX draws its frame `length` past the inner position, `thickness` of it as the stroke.
                h.shape = Shape.BOX;
                h.length = fit(h, t, 0, MAX_LENGTH);
                h.gap = fit(h, s.gap / g - Math.max(t, dotGui) / 2, MIN_GAP, MAX_GAP);
            }
        }
        h.dynamic = s.motion != Motion.STATIC;
        h.spread = s.motion == Motion.SPREAD ? 100 : 0;
        if (s.outline != Outline.NONE) {
            h.outline = true;
            h.outlineWidth = fit(h, s.outlineWidth / g, MIN_OUTLINE, MAX_OUTLINE);
            h.outlineRgb = s.outlineRgb & 0xFFFFFF;
            h.outlineOpacity = clampInt(h, s.outlineAlpha, 0, 255);
        }
        if (s.dot && s.dotAlpha >= 0 && Math.abs(s.dotAlpha - s.alpha) > 2) h.lost.add("dot_alpha");
        if (s.outer && s.outerLength > 0 && (s.kind == Kind.CROSS)) {
            h.outer = true;
            h.outerLength = fit(h, s.outerLength / g, 0, MAX_LENGTH);
            h.outerGap = fit(h, s.outerGap / g, MIN_GAP, MAX_OUTER_GAP);
            h.outerThickness = fit(h, s.outerThickness / g, MIN_T, MAX_T);
            h.outerOpacity = clampInt(h, s.outerAlpha, 0, 255);
            h.outerMoves = s.outerMoves;
            double ratio = s.outerVertical / s.outerLength;
            if (Math.abs(ratio * 100 - h.aspect) > 5) h.lost.add("outer_vertical");
            if (s.motion == Motion.STATIC && s.outerMoves) {
                h.dynamic = true;
                h.innerFixed = true;
                h.spread = 0;
            }
        }
        return h;
    }

    /** This style in physical pixels for a screen drawn at {@code guiScale}. */
    public CrosshairSpec toSpec(double guiScale) {
        var s = new CrosshairSpec();
        s.lost.addAll(lost);
        double g = guiScale;
        s.rgb = rgb; s.alpha = opacity;
        s.thickness = thickness * g;
        s.dot = dot;
        double dotGui = dot ? (dotSize == 0 ? thickness : dotSize) : 0;
        s.dotSize = dotGui * g;
        switch (shape) {
            case CROSS, T, SIDES, LADDER -> {
                if (shape == Shape.LADDER) s.lost.add("ladder");
                s.kind = length > 0 ? Kind.CROSS : Kind.DOT;
                s.length = length * g;
                s.vertical = shape == Shape.SIDES ? 0 : length * aspect / 100.0 * g;
                s.tStyle = shape == Shape.T;
                s.gap = Math.max(0, Math.max(thickness, dotGui) / 2 + gap) * g;
            }
            case RING -> {
                s.kind = Kind.RING;
                s.gap = radius * g;
                if (aspect != 100) s.lost.add("ellipse");
            }
            case QUAD -> {
                s.kind = Kind.QUAD;
                s.gap = radius * g;
                s.quadSpan = quadSpan / 100.0;
                if (aspect != 100) s.lost.add("ellipse");
            }
            case BOX -> {
                s.kind = Kind.BOX;
                double inner = Math.max(0, Math.max(thickness, dotGui) / 2 + gap), x = inner + length;
                double stroke = Math.min(thickness, x);
                s.thickness = stroke * g;
                s.gap = Math.max(0, x - stroke) * g;
                if (aspect != 100) s.lost.add("ellipse");
            }
        }
        boolean innerMoves = dynamic && !(outer && innerFixed);
        s.motion = !innerMoves ? Motion.STATIC : spread > 0 ? Motion.SPREAD : Motion.SHOTS;
        if (outline) {
            s.outline = Outline.FULL;
            s.outlineWidth = outlineWidth * g;
            s.outlineRgb = outlineRgb;
            s.outlineAlpha = outlineOpacity;
        }
        if (outer && s.kind == Kind.CROSS) {
            s.outer = true;
            s.outerLength = outerLength * g;
            s.outerVertical = shape == Shape.SIDES ? 0 : outerLength * aspect / 100.0 * g;
            s.outerGap = Math.max(0, outerGap) * g;
            s.outerThickness = outerThickness * g;
            s.outerAlpha = outerOpacity;
            s.outerMoves = dynamic && outerMoves;
        }
        return s;
    }

    private static double fit(HudStyle h, double v, double min, double max) {
        double r = Math.round(v * 100) / 100.0;
        if (r < min - 1e-9 || r > max + 1e-9) { h.lost.add("clamped"); r = Math.max(min, Math.min(max, r)); }
        return r == 0 ? 0 : r; // no -0.00
    }

    private static int clampInt(HudStyle h, int v, int min, int max) {
        if (v < min || v > max) h.lost.add("clamped");
        return Math.max(min, Math.min(max, v));
    }
}
