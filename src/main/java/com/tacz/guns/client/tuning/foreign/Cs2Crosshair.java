package com.tacz.guns.client.tuning.foreign;

/**
 * Every setting a Counter-Strike crosshair code or console config can carry, in the game's own units.
 *
 * <p>{@link Format#CLASSIC} is CS:GO and CS2 before its 2026-09-23 crosshair rebuild: sizes in a 480th of the
 * screen height (the {@code CSGO-} "legacy-v1" code and the old {@code cl_crosshairsize} family of commands).
 * {@link Format#PIXEL} is everything after it: whole pixels at {@link #screenHeight} ({@code CSGO-} v3/v4,
 * the {@code CS…} code and the {@code cl_crosshair_length} family).
 */
public final class Cs2Crosshair {
    public enum Format { CLASSIC, PIXEL }

    /** Which code version a decoded crosshair came from; {@code 0} for console commands. */
    public int version;
    public Format format = Format.PIXEL;

    // Both formats.
    public int style;
    public boolean followRecoil, dot, tStyle;
    public int red, green, blue, alpha = 255;
    public int splitDistance;
    public double innerSplitAlpha = 1, outerSplitAlpha = 1, splitRatio = 1;

    // PIXEL: whole pixels at screenHeight (the gap is signed in the CS… format and 0..255 in CSGO- v3/v4).
    // 0 = pixels of whatever screen shows it: console commands that never set cl_crosshair_screen_height.
    public int screenHeight = 1080;
    /** 0 none, 1 full, 2 half (top and left sides only). */
    public int outlineMode;
    public int outlineRed, outlineGreen, outlineBlue, outlineAlpha = 255;
    public int gap, length, thickness, spreadLimit = 255;
    public double scopeDotScale = 1;
    public boolean scopeDotUsesColor;

    // CLASSIC: 480ths of the screen height, tenths.
    public double classicGap, classicLength, classicThickness, outlineThickness = 1, fixedGap;
    public boolean outlineEnabled, alphaEnabled = true, weaponGap;
    /** 0..4 preset colours, 5 = red/green/blue. */
    public int colorIndex = 5;

    /**
     * Console commands only: sizes the player did not list, as {@code id} or {@code id:value} (the default that
     * was used). The UI translates {@code gui.tacz.view_tuning.foreign.assumed.<id>}.
     */
    public final java.util.Set<String> assumed = new java.util.LinkedHashSet<>();

    /** CS2's own defaults since the rebuild (Dynamic Quad in green, outlined). */
    public static Cs2Crosshair pixelDefaults() {
        var c = new Cs2Crosshair();
        c.style = 7; c.followRecoil = true; c.outlineMode = 1;
        c.gap = 4; c.thickness = 2; c.length = 8; c.green = 255;
        c.splitRatio = 1;
        return c;
    }

    /** CS:GO's defaults, for console configs that only list what the player changed. */
    public static Cs2Crosshair classicDefaults() {
        var c = new Cs2Crosshair();
        c.format = Format.CLASSIC;
        c.style = 2; c.colorIndex = 1; c.red = 50; c.green = 250; c.blue = 50; c.alpha = 200;
        c.classicGap = 1; c.classicLength = 5; c.classicThickness = .5; c.outlineThickness = 1; c.outlineEnabled = true;
        c.splitDistance = 7; c.innerSplitAlpha = 1; c.outerSplitAlpha = .5; c.splitRatio = .35; c.fixedGap = 3;
        return c;
    }
}
