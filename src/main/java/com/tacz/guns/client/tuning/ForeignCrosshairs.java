package com.tacz.guns.client.tuning;

import com.tacz.guns.client.tuning.foreign.ForeignCodes;
import com.tacz.guns.client.tuning.foreign.HudStyle;
import com.tacz.guns.config.client.ViewTuningConfig;
import com.tacz.guns.config.client.ViewTuningConfig.Dimension;
import com.tacz.guns.config.client.ViewTuningConfig.Measure;
import com.tacz.guns.config.client.ViewTuningConfig.Mode;
import net.minecraft.client.Minecraft;

import javax.annotation.Nullable;
import java.util.Set;

/**
 * Glue between the editor draft and {@link ForeignCodes}. A foreign code is converted once, for the current
 * window height and GUI scale, into an ordinary designer style; nothing keeps tracking the other game.
 */
public final class ForeignCrosshairs {
    public static int screenHeight() { return Math.max(1, Minecraft.getInstance().getWindow().getHeight()); }
    public static double guiScale() { return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()); }

    /**
     * Import into {@code target} only if the whole conversion is valid. PRESET/PNG-only settings (texture
     * size, preset, texture centre) are left alone.
     */
    @Nullable
    public static ForeignCodes.Imported paste(@Nullable String text, TuningValues.Draft target) {
        var imported = ForeignCodes.read(text, screenHeight(), guiScale());
        if (imported == null) return null;
        var scratch = new TuningValues.Draft(target);
        apply(imported.style(), scratch);
        // Re-validate through the HUD code so an out-of-range conversion can never reach the draft.
        return TuningShare.CROSSHAIR.decode(TuningShare.CROSSHAIR.encode(scratch), target) ? imported : null;
    }

    /** The other game's code for the draft (designer mode only), or null when it has no comparable shape. */
    @Nullable
    public static String copy(TuningValues values, ForeignCodes.Game game, Set<String> lost) {
        if (values.get(ViewTuningConfig.MODE) != Mode.DESIGNER) return null;
        return ForeignCodes.write(style(values), game, screenHeight(), guiScale(), lost);
    }

    public static HudStyle style(TuningValues v) {
        var h = new HudStyle();
        h.shape = v.get(ViewTuningConfig.SHAPE);
        h.dot = v.get(ViewTuningConfig.DOT);
        h.outline = v.get(ViewTuningConfig.OUTLINE);
        h.dynamic = v.get(ViewTuningConfig.DYNAMIC);
        h.outer = v.get(ViewTuningConfig.OUTER);
        h.outerMoves = !v.get(ViewTuningConfig.OUTER_FIXED);
        h.innerFixed = v.get(ViewTuningConfig.INNER_FIXED);
        h.rgb = v.get(ViewTuningConfig.RGB);
        h.outlineRgb = v.get(ViewTuningConfig.OUTLINE_RGB);
        h.length = v.get(Dimension.LENGTH.option);
        h.gap = v.get(Dimension.GAP.option);
        h.thickness = v.get(Dimension.THICKNESS.option);
        h.dotSize = v.get(Dimension.DOT_SIZE.option);
        h.radius = v.get(Dimension.RADIUS.option);
        h.kick = v.get(Dimension.KICK.option);
        h.outlineWidth = v.get(Dimension.OUTLINE_WIDTH.option);
        h.outerLength = v.get(Dimension.OUTER_LENGTH.option);
        h.outerGap = v.get(Dimension.OUTER_GAP.option);
        h.outerThickness = v.get(Dimension.OUTER_THICKNESS.option);
        h.aspect = v.get(Measure.ASPECT.option);
        h.opacity = v.get(Measure.OPACITY.option);
        h.spread = v.get(Measure.SPREAD_SCALE.option);
        h.recovery = v.get(Measure.RECOVERY.option);
        h.outlineOpacity = v.get(Measure.OUTLINE_OPACITY.option);
        h.quadSpan = v.get(Measure.QUAD_SPAN.option);
        h.outerOpacity = v.get(Measure.OUTER_OPACITY.option);
        return h;
    }

    static void apply(HudStyle h, TuningValues.Draft d) {
        d.set(ViewTuningConfig.MODE, Mode.DESIGNER);
        d.set(ViewTuningConfig.SHAPE, h.shape);
        d.set(ViewTuningConfig.DOT, h.dot);
        d.set(ViewTuningConfig.OUTLINE, h.outline);
        d.set(ViewTuningConfig.DYNAMIC, h.dynamic);
        d.set(ViewTuningConfig.OUTER, h.outer);
        d.set(ViewTuningConfig.OUTER_FIXED, !h.outerMoves);
        d.set(ViewTuningConfig.INNER_FIXED, h.innerFixed);
        d.set(ViewTuningConfig.RGB, h.rgb);
        d.set(ViewTuningConfig.OUTLINE_RGB, h.outlineRgb);
        d.set(Dimension.LENGTH.option, h.length);
        d.set(Dimension.GAP.option, h.gap);
        d.set(Dimension.THICKNESS.option, h.thickness);
        d.set(Dimension.DOT_SIZE.option, h.dotSize);
        d.set(Dimension.RADIUS.option, h.radius);
        d.set(Dimension.KICK.option, h.kick);
        d.set(Dimension.OUTLINE_WIDTH.option, h.outlineWidth);
        d.set(Dimension.OUTER_LENGTH.option, h.outerLength);
        d.set(Dimension.OUTER_GAP.option, h.outerGap);
        d.set(Dimension.OUTER_THICKNESS.option, h.outerThickness);
        d.set(Measure.ASPECT.option, h.aspect);
        d.set(Measure.OPACITY.option, h.opacity);
        d.set(Measure.SPREAD_SCALE.option, h.spread);
        d.set(Measure.RECOVERY.option, h.recovery);
        d.set(Measure.OUTLINE_OPACITY.option, h.outlineOpacity);
        d.set(Measure.QUAD_SPAN.option, h.quadSpan);
        d.set(Measure.OUTER_OPACITY.option, h.outerOpacity);
    }

    private ForeignCrosshairs() { }
}
