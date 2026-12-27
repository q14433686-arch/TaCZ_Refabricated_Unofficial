package com.tacz.guns.config.client;

import net.minecraftforge.common.ForgeConfigSpec;

/** Player-local presentation only. The existing render.CrosshairType remains the preset selector. */
public final class ViewTuningConfig {
    public enum Mode { PRESET, DESIGNER, PNG }
    public enum Shape { CROSS, T, SIDES, BOX, RING, LADDER, QUAD }
    public enum TextureCenter { ORIGINAL, CLEAR, DOT }

    public enum Axis {
        X(-1, 1), Y(-1, 1), Z(-5, 1);

        public final int min, max;
        public ForgeConfigSpec.DoubleValue option;

        Axis(int min, int max) { this.min = min; this.max = max; }
    }

    public enum Measure {
        OPACITY("Opacity", 230, 0, 255), ASPECT("VerticalPercent", 100, 10, 400),
        SPREAD_SCALE("SpreadPercent", 100, 0, 400), RECOVERY("ShotRecoveryMs", 300, 80, 1500),
        OUTLINE_OPACITY("OutlineOpacity", 230, 0, 255), QUAD_SPAN("QuadArcPercent", 35, 1, 100),
        OUTER_OPACITY("OuterOpacity", 90, 0, 255);

        private final String key;
        private final int initial;
        public final int min, max;
        public ForgeConfigSpec.IntValue option;

        Measure(String key, int initial, int min, int max) {
            this.key = key;
            this.initial = initial;
            this.min = min;
            this.max = max;
        }
    }

    /** Geometry in GUI pixels. Keep the original TOML paths: FCAP DoubleValue also reads legacy integers. */
    public enum Dimension {
        SIZE("TextureSize", 16, .10, 128), LENGTH("ArmLength", 4, 0, 96),
        GAP("Gap", 2, -32, 96), THICKNESS("Thickness", 1, .05, 32), DOT_SIZE("DotSize", 0, 0, 48),
        RADIUS("RingInnerRadius", 6, 0, 128), KICK("ShotExpansion", 3, .25, 32),
        OUTLINE_WIDTH("OutlineWidth", 1, .05, 8), OUTER_LENGTH("OuterArmLength", 2, 0, 96),
        OUTER_GAP("OuterGap", 10, -32, 192), OUTER_THICKNESS("OuterThickness", 1, .05, 32);

        private final String key;
        private final double initial;
        public final double min, max;
        public ForgeConfigSpec.DoubleValue option;

        Dimension(String key, double initial, double min, double max) {
            this.key = key;
            this.initial = initial;
            this.min = min;
            this.max = max;
        }
    }

    public static ForgeConfigSpec.EnumValue<Mode> MODE;
    public static ForgeConfigSpec.EnumValue<Shape> SHAPE;
    public static ForgeConfigSpec.EnumValue<TextureCenter> TEXTURE_CENTER;
    public static ForgeConfigSpec.IntValue RGB, OUTLINE_RGB;
    public static ForgeConfigSpec.BooleanValue DOT, OUTLINE, DYNAMIC;
    /** Valorant-style second set of lines, and which set stays put when the spacing is dynamic. */
    public static ForgeConfigSpec.BooleanValue OUTER, OUTER_FIXED, INNER_FIXED;

    public static void init(ForgeConfigSpec.Builder builder) {
        builder.comment("Seed for new account profiles. First-person hip position in view units: +X right, +Y up, +Z closer. Zero keeps the pack pose.").push("viewmodel");
        for (Axis axis : Axis.values()) {
            axis.option = builder.defineInRange("Offset" + axis.name(), 0d, axis.min, axis.max);
        }
        builder.pop();
        builder.comment("Seed for new account profiles. Gun HUD crosshair only; sizes are in GUI pixels, not framebuffer pixels.").push("crosshair");
        MODE = builder.comment("PNG uses assets/tacz/textures/crosshair/custom.png from your resource pack.")
                .defineEnum("Mode", Mode.PRESET);
        SHAPE = builder.defineEnum("LineShape", Shape.CROSS);
        TEXTURE_CENTER = builder.comment("CLEAR or DOT removes the central quarter of the image (width and height).")
                .defineEnum("TextureCenter", TextureCenter.ORIGINAL);
        DYNAMIC = builder.comment("Open the HUD on each local shot, in addition to client-visible spread. SpreadPercent=0 keeps only shot feedback. Visual only.")
                .define("FollowGunSpread", false);
        for (Measure measure : Measure.values()) {
            measure.option = builder.defineInRange(measure.key, measure.initial, measure.min, measure.max);
        }
        for (Dimension d : Dimension.values()) {
            d.option = builder.defineInRange(d.key, d.initial, d.min, d.max);
        }
        RGB = builder.comment("24-bit RGB tint; white leaves texture colors unchanged.").defineInRange("ColorRGB", 0xFFFFFF, 0, 0xFFFFFF);
        DOT = builder.define("CenterDot", true);
        OUTLINE = builder.define("Outline", false);
        OUTLINE_RGB = builder.comment("24-bit RGB of the outline (OutlineWidth and OutlineOpacity set the rest).").defineInRange("OutlineRGB", 0, 0, 0xFFFFFF);
        OUTER = builder.comment("Draw a second set of lines further out (QUAD, RING and BOX ignore it).").define("OuterLines", false);
        OUTER_FIXED = builder.comment("With outer lines, keep the outer lines still while the inner ones move.").define("OuterLinesFixed", false);
        INNER_FIXED = builder.comment("With outer lines, keep the inner lines still while the outer ones move.").define("InnerLinesFixed", false);
        builder.pop();
    }

    private ViewTuningConfig() { }
}
