package com.tacz.guns.client.tuning.foreign;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A crosshair as another game draws it, in <b>physical screen pixels</b> on one particular screen height.
 *
 * <p>Neutral middle step between a foreign code (CS2, Valorant) and the TaCZ designer: each game adapter
 * turns its own units into these pixels for the target screen, and {@code ForeignCrosshairs} turns the
 * pixels into GUI units (and back for export). Pure Java, so the codecs are unit-testable without Minecraft.
 *
 * <p>Geometry conventions (all distances from the exact screen centre):
 * <ul>
 *   <li>{@link #gap}: CROSS = centre to the inner end of each arm; RING/QUAD = inner radius; BOX = inner edge.</li>
 *   <li>{@link #thickness}: arm thickness, ring/quad/box stroke.</li>
 *   <li>{@link #vertical}: length of the vertical arms (Valorant can make it differ from {@link #length}).</li>
 * </ul>
 */
public final class CrosshairSpec {
    public enum Kind { CROSS, RING, BOX, QUAD, DOT }
    /** SHOTS = only opens on each shot (CS2 "shot feedback", Valorant firing error); SPREAD = also follows gun spread. */
    public enum Motion { STATIC, SHOTS, SPREAD }
    /** HALF = CS2's half outline: only the top and left sides. */
    public enum Outline { NONE, FULL, HALF }

    public Kind kind = Kind.CROSS;
    public Motion motion = Motion.STATIC;
    /** No top arm. */
    public boolean tStyle;
    public double length, vertical, thickness = 1, gap;
    /** QUAD only: the share of each quarter circle an arc covers, 0..1. */
    public double quadSpan = .35;

    public boolean dot;
    public double dotSize;
    /** -1 = same as {@link #alpha}. */
    public int dotAlpha = -1;

    public int rgb = 0xFFFFFF, alpha = 255;

    public Outline outline = Outline.NONE;
    public double outlineWidth = 1;
    public int outlineRgb = 0, outlineAlpha = 255;

    /** Valorant's second set of lines. Its gap is also measured from the centre. */
    public boolean outer;
    public double outerLength, outerVertical, outerThickness = 1, outerGap;
    public int outerAlpha = 255;
    public boolean outerMoves;

    /**
     * Ids of source settings this conversion could not represent (import) or the target game cannot
     * (export). The UI translates {@code gui.tacz.view_tuning.foreign.lost.<id>}.
     */
    public final Set<String> lost = new LinkedHashSet<>();

    /** True when the vertical arms are absent while the horizontal ones are drawn. */
    public boolean sides() { return kind == Kind.CROSS && length > 0 && vertical <= 0; }
}
