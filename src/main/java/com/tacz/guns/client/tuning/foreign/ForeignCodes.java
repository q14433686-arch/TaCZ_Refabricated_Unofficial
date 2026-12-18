package com.tacz.guns.client.tuning.foreign;

import javax.annotation.Nullable;
import java.util.Set;

/**
 * Recognises a pasted crosshair from another game and converts it once, for one screen: foreign units become
 * physical pixels on a window {@code screenHeight} tall, which become GUI pixels at {@code guiScale}. The
 * result is an approximation (similar look, not the other game's algorithm); dropped settings are listed.
 */
public final class ForeignCodes {
    /** Pasted text longer than this is never a crosshair (autoexecs are trimmed to their crosshair lines first). */
    public static final int MAX_TEXT = 16 * 1024;

    public enum Game { CS2, VALORANT }

    /**
     * {@code source}: cs2 (CS… code), csgo1/csgo3/csgo4 (CSGO- code versions), cs2_commands, valorant.
     * {@code assumed}: console sizes that were not given (see {@link Cs2Crosshair#assumed}); empty for codes.
     */
    public record Imported(Game game, String source, HudStyle style, Set<String> assumed) {
        public Imported(Game game, String source, HudStyle style) { this(game, source, style, Set.of()); }
    }

    @Nullable
    public static Imported read(@Nullable String text, int screenHeight, double guiScale) {
        if (text == null || text.length() > MAX_TEXT || screenHeight <= 0 || !(guiScale > 0)) return null;
        String code = text.strip();
        if (Cs2Codes.looksLikeCode(code)) {
            Cs2Crosshair c = Cs2Codes.decode(code);
            if (c == null) return null;
            String source = code.startsWith("CSGO") ? "csgo" + c.version : "cs2";
            return new Imported(Game.CS2, source, HudStyle.fromSpec(Cs2Look.toSpec(c, screenHeight), guiScale));
        }
        if (ValorantCode.looksLike(code)) {
            var p = ValorantCode.parse(code);
            if (p == null) return null;
            return new Imported(Game.VALORANT, "valorant", HudStyle.fromSpec(ValorantCode.toSpec(p, screenHeight), guiScale));
        }
        if (Cs2Codes.looksLikeCommands(code)) {
            Cs2Crosshair c = Cs2Codes.parseCommands(code);
            if (c == null) return null;
            return new Imported(Game.CS2, "cs2_commands", HudStyle.fromSpec(Cs2Look.toSpec(c, screenHeight), guiScale),
                    java.util.Collections.unmodifiableSet(c.assumed));
        }
        return null;
    }

    /**
     * The other game's code for a designer style, or null when that game has no comparable shape. CS2 codes
     * record this window's height, so the game rescales them for its own resolution. Dropped settings are
     * added to {@code lost}.
     */
    @Nullable
    public static String write(HudStyle style, Game game, int screenHeight, double guiScale, Set<String> lost) {
        CrosshairSpec spec = style.toSpec(guiScale);
        String code = switch (game) {
            case CS2 -> Cs2Codes.encode(Cs2Look.fromSpec(spec, screenHeight));
            case VALORANT -> ValorantCode.fromSpec(spec, screenHeight);
        };
        if (code != null) lost.addAll(spec.lost);
        return code;
    }

    private ForeignCodes() { }
}
