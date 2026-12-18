package com.tacz.guns.client.tuning.foreign;

import com.tacz.guns.client.tuning.foreign.CrosshairSpec.Kind;
import com.tacz.guns.client.tuning.foreign.ForeignCodes.Game;
import com.tacz.guns.config.client.ViewTuningConfig.Shape;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;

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
}
