package com.tacz.guns.client.tuning.foreign;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Vectors published with the csgo-sharecode package (akiver/csgo-sharecode, src/index.test.ts). */
class Cs2CodesTest {
    @Test void decodesTheCurrentFormat() {
        var c = Cs2Codes.decode("CSvbPubOq37zTGqtsPTP5QTrp5CB4xFXiKRLfzJsm49ZRe");
        assertNotNull(c);
        assertEquals(Cs2Crosshair.Format.PIXEL, c.format);
        assertEquals(2, c.style);
        assertTrue(c.dot);
        assertFalse(c.tStyle);
        assertFalse(c.followRecoil);
        assertEquals(0, c.outlineMode);
        assertArrayEquals(new int[]{255, 0, 0, 255}, new int[]{c.red, c.green, c.blue, c.alpha});
        assertArrayEquals(new int[]{0, 0, 0, 255}, new int[]{c.outlineRed, c.outlineGreen, c.outlineBlue, c.outlineAlpha});
        assertEquals(0, c.gap);
        assertEquals(5, c.length);
        assertEquals(1, c.thickness);
        assertEquals(181, c.spreadLimit);
        assertEquals(3, c.splitDistance);
        assertEquals(1, c.innerSplitAlpha, 1e-9);
        assertEquals(.35, c.outerSplitAlpha, 1e-9);
        assertEquals(0, c.splitRatio, 1e-9);
        assertEquals(768, c.screenHeight);
        assertEquals(1, c.scopeDotScale, 1e-9);
        assertFalse(c.scopeDotUsesColor);

        assertTrue(Cs2Codes.decode("CSoYQNXCQtL5b44fPZKwPPZZCUpsywopyvJW3koh75uFih").scopeDotUsesColor);
        assertEquals(.55, Cs2Codes.decode("CSHt3ObzKS3ikGJLRBVrKjPUrhOCikyke53na8cJFtNZKa").scopeDotScale, 1e-9);
    }

    @Test void clampsLikeTheGame() {
        var c = Cs2Codes.decode("CS7uw3wMkJBJ4rMDLEaYbyfTJFFPvkLAhOmBFi8zOM6H2d");
        assertNotNull(c);
        assertEquals(9, c.style);
        assertFalse(c.dot || c.tStyle || c.followRecoil);
        assertEquals(2, c.outlineMode);
        assertArrayEquals(new int[]{1, 2, 3, 4}, new int[]{c.red, c.green, c.blue, c.alpha});
        assertArrayEquals(new int[]{5, 6, 7, 8}, new int[]{c.outlineRed, c.outlineGreen, c.outlineBlue, c.outlineAlpha});
        assertEquals(-3840, c.gap);
        assertEquals(9, c.length);
        assertEquals(32, c.thickness);
        assertEquals(10, c.spreadLimit);
        assertEquals(5, c.splitDistance);
        assertEquals(1, c.innerSplitAlpha, 1e-9);
        assertEquals(1, c.outerSplitAlpha, 1e-9);
        assertEquals(1, c.splitRatio, 1e-9);
        assertEquals(240, c.screenHeight);
        assertEquals(2, c.scopeDotScale, 1e-9);
        assertEquals(3840, Cs2Codes.decode("CSDfPcMpj4e9NRxx6SGiVoFCHzYRYGmb34WHpbYHy6E6id").gap);
    }

    @Test void encodesWhatItDecodes() {
        for (String code : new String[]{"CSvbPubOq37zTGqtsPTP5QTrp5CB4xFXiKRLfzJsm49ZRe", "CSoYQNXCQtL5b44fPZKwPPZZCUpsywopyvJW3koh75uFih",
                "CSHt3ObzKS3ikGJLRBVrKjPUrhOCikyke53na8cJFtNZKa"}) {
            assertEquals(code, Cs2Codes.encode(Cs2Codes.decode(code)));
        }
        var c = Cs2Crosshair.pixelDefaults();
        c.gap = -3000;
        c.innerSplitAlpha = .29;
        var back = Cs2Codes.decode(Cs2Codes.encode(c));
        assertEquals(-3000, back.gap);
        assertEquals(.29, back.innerSplitAlpha, 1e-9);
        assertEquals(7, back.style);
        assertTrue(back.followRecoil);
    }

    @Test void decodesLegacyCodes() {
        var v1 = Cs2Codes.decode("CSGO-Cn37R-YE7vo-pLCAL-aURmZ-z6zkG");
        assertNotNull(v1);
        assertEquals(Cs2Crosshair.Format.CLASSIC, v1.format);
        assertEquals(-1.3, v1.classicGap, 1e-9);
        assertEquals(2, v1.outlineThickness, 1e-9);
        assertArrayEquals(new int[]{175, 81, 213, 137}, new int[]{v1.red, v1.green, v1.blue, v1.alpha});
        assertEquals(6, v1.splitDistance);
        assertEquals(3, v1.fixedGap, 1e-9);
        assertEquals(5, v1.colorIndex);
        assertEquals(.6, v1.innerSplitAlpha, 1e-9);
        assertTrue(v1.outlineEnabled);
        assertEquals(.4, v1.outerSplitAlpha, 1e-9);
        assertEquals(.5, v1.splitRatio, 1e-9);
        assertEquals(1.2, v1.classicThickness, 1e-9);
        assertTrue(v1.dot && v1.alphaEnabled && v1.tStyle && v1.weaponGap);
        assertFalse(v1.followRecoil);
        assertEquals(2, v1.style);
        assertEquals(4.6, v1.classicLength, 1e-9);

        var v3 = Cs2Codes.decode("CSGO-MnUCC-89iG7-2cVar-wy7Yn-amCpF");
        assertNotNull(v3);
        assertEquals(3, v3.version);
        assertEquals(6, v3.style);
        assertEquals(1, v3.outlineMode);
        assertTrue(v3.dot);
        assertFalse(v3.tStyle);
        assertArrayEquals(new int[]{252, 15, 192, 255}, new int[]{v3.red, v3.green, v3.blue, v3.alpha});
        assertEquals(4, v3.gap);
        assertEquals(8, v3.length);
        assertEquals(3, v3.thickness);
        assertEquals(255, v3.spreadLimit);
        assertEquals(7, v3.splitDistance);
        assertEquals(1, v3.innerSplitAlpha, 1e-9);
        assertEquals(.45, v3.outerSplitAlpha, 1e-9);
        assertEquals(.3, v3.splitRatio, 1e-9);
        assertEquals(1080, v3.screenHeight);
    }

    @Test void rejectsCodesTheGameRefuses() {
        for (String bad : new String[]{
                "CSGO-L9spZ-ihuov-cyhtE-kxbqa-FkBAA",            // not a crosshair (checksum)
                "CSGO-eRqP8-AkrwM-3Wsqh-pKDTh-eAPtQ",            // version 2 has no layout
                "CSuZhVyU8icUwjTjopBSVi6ctEbq5GiOXJBRdC6LNLKaFL", // unknown version
                "CSkSCHQKunGr2yPsJr2U3RTd8ycMA2pEs9jWnxK5KjMmWL", // bad checksum
                "CSoQhciXBHZUKAbfexZBeMWFKxkrXL5MLumDLj3JYW4snP", // screen height 0
                "CS" + "9".repeat(44),                            // more than 32 bytes
                "CSvbPubOq37zTGqtsPTP5QTrp5CB4xFXiKRLfzJsm49ZR",  // one character short
                "CSGO-Cn37R-YE7vo-pLCAL-aURmZ-z6zk0"}) {          // 0 is not in the alphabet
            assertNull(Cs2Codes.decode(bad), bad);
        }
    }

    @Test void parsesConsoleCommands() {
        var c = Cs2Codes.parseCommands("cl_crosshair_length \"12\"; cl_crosshair_gap -2\ncl_crosshairstyle 4\ncl_crosshair_screen_height 1440\ncl_crosshairdot 1");
        assertNotNull(c);
        assertEquals(Cs2Crosshair.Format.PIXEL, c.format);
        assertEquals(12, c.length);
        assertEquals(-2, c.gap);
        assertEquals(4, c.style);
        assertEquals(1440, c.screenHeight);
        assertTrue(c.dot);
        assertEquals(2, c.thickness); // game default

        var old = Cs2Codes.parseCommands("cl_crosshairsize 2.5; cl_crosshairgap -1.5; cl_crosshairthickness 0.7; cl_crosshaircolor 4; cl_crosshairstyle 4");
        assertNotNull(old);
        assertEquals(Cs2Crosshair.Format.CLASSIC, old.format);
        assertEquals(2.5, old.classicLength, 1e-9);
        assertEquals(-1.5, old.classicGap, 1e-9);
        assertEquals(.7, old.classicThickness, 1e-9);
        assertEquals(4, old.colorIndex);

        assertNull(Cs2Codes.parseCommands("sensitivity 2; bind mouse1 +attack"));

        var exported = Cs2Codes.parseCommands(Cs2Codes.commands(c));
        assertEquals(Cs2Codes.encode(c), Cs2Codes.encode(exported));
    }
}
