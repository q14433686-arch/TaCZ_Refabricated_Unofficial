package com.tacz.guns.client.tuning.foreign;

import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Kind;
import com.tacz.guns.client.tuning.foreign.ForeignCodes.Game;
import com.tacz.guns.config.client.ViewTuningConfig.Shape;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class ForeignCodesTest {
    @Test void cs2SizesFollowTheCodesScreenHeight() {
        // Static cross, 1080p code, gap 3, length 10, thickness 2, outline full.
        var c = Cs2Crosshair.pixelDefaults();
        c.style = 4; c.followRecoil = false; c.gap = 3; c.length = 10; c.thickness = 2; c.red = 255; c.green = 255; c.blue = 255;
        String code = Cs2Codes.encode(c);

        // Same height, GUI scale 2: physical pixels / 2.
        var same = ForeignCodes.read(code, 1080, 2).style();
        assertEquals(Shape.CROSS, same.shape);
        assertEquals(5, same.length, 1e-9);
        assertEquals(1, same.thickness, 1e-9);
        assertEquals(1.5 - 0.5, same.gap, 1e-9); // centre-to-arm 3px = 1.5 GUI; minus half the 1 GUI line
        assertTrue(same.outline);
        assertEquals(.5, same.outlineWidth, 1e-9);
        assertFalse(same.dynamic);
        assertEquals(0xFFFFFF, same.rgb);

        // A 1440p window keeps the same share of the screen: 10 * 4/3 = 13.33 -> 13 px.
        var tall = ForeignCodes.read(code, 1440, 3).style();
        assertEquals(4.33, tall.length, 1e-9);
        assertEquals(1, tall.thickness, 1e-9); // 2 * 1.333 = 2.67 -> 3 px / 3
    }

    @Test void cs2StylesPickTheNearestShape() {
        var c = Cs2Codes.decode("CS7uw3wMkJBJ4rMDLEaYbyfTJFFPvkLAhOmBFi8zOM6H2d"); // static quad, half outline
        var spec = Cs2Look.toSpec(c, 240);
        assertEquals(Kind.QUAD, spec.kind);
        assertEquals(1, spec.quadSpan, 1e-9);
        assertTrue(spec.lost.contains("half_outline"));
        var style = HudStyle.fromSpec(spec, 1);
        assertEquals(Shape.QUAD, style.shape);
        assertEquals(100, style.quadSpan);
        assertTrue(style.outline);
        assertEquals(4, style.opacity);
        assertEquals(8, style.outlineOpacity);
        assertEquals(0x050607, style.outlineRgb);

        var legacyDot = ForeignCodes.read("CSGO-MnUCC-89iG7-2cVar-wy7Yn-amCpF", 1080, 1);
        assertEquals("csgo3", legacyDot.source());
        assertEquals(0, legacyDot.style().length, 1e-9);
        assertTrue(legacyDot.style().dot);
        assertEquals(3, legacyDot.style().dotSize, 1e-9);
        assertEquals(0xFC0FC0, legacyDot.style().rgb);

        var classic = ForeignCodes.read("CSGO-Cn37R-YE7vo-pLCAL-aURmZ-z6zkG", 960, 1);
        assertEquals("csgo1", classic.source());
        assertEquals(Shape.T, classic.style().shape);
        assertEquals(9, classic.style().length, 1e-9); // 4.6 * 960/480 = 9.2 -> 9
        assertTrue(classic.style().lost.contains("split"));
        assertTrue(classic.style().lost.contains("weapon_gap"));
        assertTrue(classic.style().dynamic);
    }

    @Test void valorantDefaultsAndPresets() {
        var tenz = ForeignCodes.read("0;P;c;5;h;0;0l;4;0o;2;0a;1;0f;0;1b;0", 1080, 1);
        assertEquals(Game.VALORANT, tenz.game());
        var s = tenz.style();
        assertEquals(0x00FFFF, s.rgb);
        assertFalse(s.outline);
        assertEquals(4, s.length, 1e-9);
        assertEquals(2, s.thickness, 1e-9);
        assertEquals(1, s.gap, 1e-9); // offset 2 from the centre, minus half the line
        assertEquals(255, s.opacity);
        assertFalse(s.dynamic);
        assertFalse(s.outer);
        assertFalse(s.dot);

        // Outer lines that move while the inner ones stay put.
        var outer = ForeignCodes.read("0;P;c;4;h;1;t;1;o;0.7;0l;3;0o;2;0a;1;0m;0;0f;0;1b;1;1l;2;1o;6;1a;0.45;1m;1;1f;1", 2160, 2).style();
        assertTrue(outer.outer);
        assertTrue(outer.dynamic);
        assertTrue(outer.innerFixed);
        assertTrue(outer.outerMoves);
        assertEquals(2, outer.outerLength, 1e-9);  // 2 units at 1080 = 4 px at 2160 = 2 GUI
        assertEquals(6, outer.outerGap, 1e-9);
        assertEquals(115, outer.outerOpacity);
        assertEquals(179, outer.outlineOpacity);

        var ads = ForeignCodes.read("0;P;c;1;A;c;4;S;d;1", 1080, 1).style();
        assertTrue(ads.lost.contains("ads_sniper"));
        assertEquals(0x00FF00, ads.rgb);

        assertNull(ForeignCodes.read("0;P;c", 1080, 1));
        assertNull(ForeignCodes.read("0;P;0l;abc", 1080, 1));
        assertNull(ForeignCodes.read("TACZ-HUD3:junk", 1080, 1));
        assertNull(ForeignCodes.read("x".repeat(ForeignCodes.MAX_TEXT + 1), 1080, 1));
    }

    @Test void exportsRoundTripThroughTheOtherGame() {
        var style = new HudStyle();
        style.shape = Shape.CROSS; style.length = 5; style.gap = 1; style.thickness = 1; style.dot = false;
        style.rgb = 0x00FFFF; style.opacity = 255; style.outline = true; style.outlineWidth = .5; style.outlineOpacity = 255;
        var lost = new LinkedHashSet<String>();
        String cs2 = ForeignCodes.write(style, Game.CS2, 1080, 2, lost);
        assertTrue(cs2.startsWith("CS") && cs2.length() == 46, cs2);
        assertTrue(lost.isEmpty(), lost.toString());
        var back = ForeignCodes.read(cs2, 1080, 2).style();
        assertEquals(style.length, back.length, 1e-9);
        assertEquals(style.gap, back.gap, 1e-9);
        assertEquals(style.thickness, back.thickness, 1e-9);
        assertEquals(style.rgb, back.rgb);

        String val = ForeignCodes.write(style, Game.VALORANT, 1080, 2, lost);
        assertNotNull(val);
        var v = ForeignCodes.read(val, 1080, 2).style();
        assertEquals(style.length, v.length, 1e-9);
        assertEquals(style.gap, v.gap, 1e-9);
        assertEquals(style.thickness, v.thickness, 1e-9);
        assertEquals(style.rgb, v.rgb);
        assertTrue(v.outline);

        var ring = new HudStyle();
        ring.shape = Shape.RING; ring.radius = 6; ring.thickness = 2;
        assertNull(ForeignCodes.write(ring, Game.VALORANT, 1080, 1, new LinkedHashSet<>()));
        var r = ForeignCodes.read(ForeignCodes.write(ring, Game.CS2, 1080, 1, new LinkedHashSet<>()), 1080, 1).style();
        assertEquals(Shape.RING, r.shape);
        assertEquals(6, r.radius, 1e-9);
        assertEquals(2, r.thickness, 1e-9);

        var quad = new HudStyle();
        quad.shape = Shape.QUAD; quad.radius = 7; quad.thickness = 2; quad.quadSpan = 40;
        var q = ForeignCodes.read(ForeignCodes.write(quad, Game.CS2, 1080, 1, new LinkedHashSet<>()), 1080, 1).style();
        assertEquals(Shape.QUAD, q.shape);
        assertEquals(7, q.radius, 1e-9);
        assertEquals(40, q.quadSpan);

        var box = new HudStyle();
        box.shape = Shape.BOX; box.length = 2; box.thickness = 2; box.gap = 3; box.dot = false;
        var b = ForeignCodes.read(ForeignCodes.write(box, Game.CS2, 1080, 1, new LinkedHashSet<>()), 1080, 1).style();
        assertEquals(Shape.BOX, b.shape);
        assertEquals(box.toSpec(1).gap, b.toSpec(1).gap, 1e-9);
        assertEquals(box.toSpec(1).thickness, b.toSpec(1).thickness, 1e-9);
    }

    /**
     * Issue #139: a player's CS2 console settings and their 2560x1440 screenshot. CS2 drew a static cross 4 px thick,
     * arms 6 px long and 7 px clear of the centre (x 1267-1272 / 1287-1292, rows 718-721; y 707-712 / 727-732,
     * columns 1278-1281). The commands set neither cl_crosshair_length nor cl_crosshair_screen_height.
     */
    static final String PLAYER = "cl_crosshairdot 0;cl_crosshairstyle 4;cl_crosshair_drawoutline 0;cl_crosshaircolor_g 255;"
            + "cl_crosshair_gap 7;cl_crosshair_thickness 4;cl_crosshaircolor_b 0;cl_crosshaircolor_r 0";

    @Test void commandsWithoutScreenHeightArePixelsOfThisWindow() {
        var given = ForeignCodes.read(PLAYER, 1440, 4);
        assertEquals("cs2_commands", given.source());
        assertEquals(List.of("screen_height", "length:8"), List.copyOf(given.assumed()));
        var full = ForeignCodes.read(PLAYER + ";cl_crosshair_length 6", 1440, 4);
        assertEquals(List.of("screen_height"), List.copyOf(full.assumed()));
        var h = full.style();
        assertEquals(Shape.CROSS, h.shape);
        assertEquals(0x00FF00, h.rgb);
        assertEquals(255, h.opacity);
        assertFalse(h.outline || h.dynamic || h.dot);
        assertEquals(1, h.thickness, 1e-9);
        assertEquals(1.5, h.length, 1e-9);
        assertEquals(1.25, h.gap, 1e-9); // 7 px to the arm, minus half the 4 px line, in GUI px
        // Not rescaled for another window height: still the same pixels.
        assertEquals(1.5, ForeignCodes.read(PLAYER + ";cl_crosshair_length 6", 1080, 4).style().length, 1e-9);
        // An explicit screen height still scales: 1080 -> 1440 makes 6 px arms 8 px.
        var scaled = ForeignCodes.read(PLAYER + ";cl_crosshair_length 6;cl_crosshair_screen_height 1080", 1440, 4);
        assertTrue(scaled.assumed().isEmpty());
        assertEquals(2, scaled.style().length, 1e-9);
        // Codes never report assumptions; neither do complete classic configs.
        assertTrue(ForeignCodes.read("cl_crosshairsize 2.5; cl_crosshairgap -1.5; cl_crosshairthickness 0.7", 1080, 2).assumed().isEmpty());
        assertEquals(List.of("length:8", "thickness:2", "screen_height").stream().sorted().toList(),
                ForeignCodes.read("cl_crosshairstyle 4; cl_crosshair_gap 3", 1080, 2).assumed().stream().sorted().toList());
    }

    @Test void playerCrossLandsOnTheScreenshotPixels() {
        Set<Long> screenshot = new TreeSet<>();
        for (int y = 718; y <= 721; y++) for (int x = 1267; x <= 1292; x++) if (x <= 1272 || x >= 1287) screenshot.add((long) y << 16 | x);
        for (int x = 1278; x <= 1281; x++) for (int y = 707; y <= 732; y++) if (y <= 712 || y >= 727) screenshot.add((long) y << 16 | x);
        for (int gui : new int[]{1, 2, 3, 4, 5, 6}) {
            var h = ForeignCodes.read(PLAYER + ";cl_crosshair_length 6", 1440, gui).style();
            assertEquals(screenshot, designerCross(h, 2560, 1440, gui), "GUI scale " + gui);
        }
    }

    /**
     * The pixels whose centres GunCrosshair's designer cross covers: four arms {@code length} long and
     * {@code thickness} wide whose inner ends are {@code max(t, dot)/2 + gap} from the framebuffer centre.
     */
    private static Set<Long> designerCross(HudStyle h, int width, int height, double gui) {
        double cx = width / 2.0, cy = height / 2.0, t = h.thickness * gui, len = h.length * gui;
        double inner = Math.max(0, h.thickness / 2 + h.gap) * gui;
        Set<Long> px = new TreeSet<>();
        double[][] rects = {
                {cx - inner - len, cy - t / 2, cx - inner, cy + t / 2}, {cx + inner, cy - t / 2, cx + inner + len, cy + t / 2},
                {cx - t / 2, cy - inner - len, cx + t / 2, cy - inner}, {cx - t / 2, cy + inner, cx + t / 2, cy + inner + len}};
        for (double[] r : rects)
            for (int y = (int) Math.floor(r[1]); y <= r[3]; y++) for (int x = (int) Math.floor(r[0]); x <= r[2]; x++)
                if (x + .5 > r[0] && x + .5 < r[2] && y + .5 > r[1] && y + .5 < r[3]) px.add((long) y << 16 | x);
        return px;
    }
}
