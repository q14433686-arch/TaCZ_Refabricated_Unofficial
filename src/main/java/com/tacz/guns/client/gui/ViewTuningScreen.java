package com.tacz.guns.client.gui;

import com.tacz.guns.client.gameplay.ShotEnvelope;
import com.tacz.guns.client.renderer.crosshair.CrosshairType;
import com.tacz.guns.client.renderer.crosshair.GunCrosshair;
import com.tacz.guns.client.tuning.TuningValues;
import com.tacz.guns.client.tuning.TuningProfile;
import com.tacz.guns.client.tuning.TuningProfiles;
import com.tacz.guns.client.gui.HudAssignments.Scope;
import com.tacz.guns.client.tuning.ForeignCrosshairs;
import com.tacz.guns.client.tuning.TuningShare;
import com.tacz.guns.client.tuning.foreign.ForeignCodes;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.config.client.ViewTuningConfig;
import com.tacz.guns.config.client.ViewTuningConfig.Axis;
import com.tacz.guns.config.client.ViewTuningConfig.Dimension;
import com.tacz.guns.config.client.ViewTuningConfig.Measure;
import com.tacz.guns.config.client.ViewTuningConfig.Mode;
import com.tacz.guns.config.client.ViewTuningConfig.Shape;
import com.tacz.guns.config.client.ViewTuningConfig.TextureCenter;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;

/** Native, optional-mod-independent live editor. Keep the singleplayer pause; the hand pass still extracts each frame. */
public final class ViewTuningScreen extends Screen {
    private static final int X = 8, W = 168, HALF = (W - 2) / 2, H = 18;
    private static final Pattern INTEGER = Pattern.compile("[+-]?[0-9]+");
    private static final Pattern HUNDREDTHS = Pattern.compile("[+-]?(?:[0-9]+(?:[.,][0-9]{0,2})?|[.,][0-9]{1,2})");
    private static final Pattern THOUSANDTHS = Pattern.compile("[+-]?(?:[0-9]+(?:[.,][0-9]{0,3})?|[.,][0-9]{1,3})");
    private static final Pattern HEX6 = Pattern.compile("#?[0-9a-fA-F]{6}");
    private enum Page { STYLE, GEOMETRY, COLOR, MORE, SHARE, RULES }
    private Page page = Page.STYLE;
    private String shareStatus;
    /** Extra line under the share status: which game a code came from and what an approximate conversion dropped. */
    @Nullable private Component shareDetail;
    private boolean outerSection;
    @Nullable private final Screen parent;
    private final java.util.UUID owner = TuningProfiles.account();
    private final TuningProfile working = TuningProfiles.current().copy();
    private final HudAssignments target;
    private TuningValues.Draft draft = working.base();
    private boolean saveFailed;
    private final Set<EditBox> invalid = new HashSet<>();
    private final List<Button> needsValid = new ArrayList<>();
    private boolean crosshairTab;
    private int top;
    // Deliberately independent of the paused game clock and the real player's shot state.
    private final ShotEnvelope previewShots = new ShotEnvelope();

    static Component label(String key, Object... args) {
        return Component.translatable("gui.tacz.view_tuning." + key, args);
    }

    public static void registerPauseButton() {
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (screen instanceof PauseScreen pause && pause.showsPauseMenu() && mc.player != null) {
                Component title = label("title");
                Screens.getWidgets(screen).add(Button.builder(title, b -> open(pause))
                        .bounds(4, height - 24, mc.font.width(title) + 16, 20).build());
            }
        });
    }

    public static void open(@Nullable Screen parent) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.gui.setScreen(new ViewTuningScreen(parent));
    }

    private ViewTuningScreen(@Nullable Screen parent) {
        super(label("title"));
        this.parent = parent;
        this.target = new HudAssignments(working, Minecraft.getInstance().player.getMainHandItem());
    }

    public boolean isCurrentAccount() { return owner.equals(TuningProfiles.account()); }
    @Override public void tick() { if (!isCurrentAccount()) onClose(); else super.tick(); }

    public TuningValues draft() { return draft; }
    public boolean isCrosshairTab() { return crosshairTab; }

    @Override
    protected void init() {
        top = Math.max(2, (height - 226) / 2);
        invalid.clear();
        needsValid.clear();
        Button model = button(X, top + 18, HALF, label("model"), () -> tab(false));
        Button hud = button(X + HALF + 2, top + 18, HALF, label("crosshair"), () -> tab(true));
        (crosshairTab ? hud : model).active = false;
        needsValid.add(crosshairTab ? model : hud);
        if (crosshairTab) {
            initCrosshair();
        } else {
            for (Axis axis : Axis.values()) addAxis(axis, top + 41 + 20 * axis.ordinal());
            shareButtons(top + 142);
        }
        button(X, top + 184, W, label(!crosshairTab ? "reset_model" : target.scope == Scope.DEFAULT ? "reset_hud" : "reset_rule"), this::resetPage);
        button(X, top + 204, HALF, CommonComponents.GUI_CANCEL, this::onClose);
        needsValid.add(button(X + HALF + 2, top + 204, HALF, label("save"), () -> {
            if (invalid.isEmpty()) {
                stageHud();
                if (TuningProfiles.save(owner, working)) onClose();
                else saveFailed = true;
            }
        }));
    }

    private int row(int index) { return top + 62 + index * 20; }

    private Button button(int x, int y, int width, Component title, Runnable press) {
        return addRenderableWidget(Button.builder(title, b -> press.run()).bounds(x, y, width, H).build());
    }

    private void tab(boolean crosshair) {
        stageHud();
        crosshairTab = crosshair;
        loadTarget();
        shareStatus = null; shareDetail = null;
        rebuildWidgets();
    }

    private void addAxis(Axis axis, int y) {
        addNumber(y, label("axis." + key(axis)), axis.min, axis.max, draft.get(axis.option), 3, true,
                label("axis_range", axis.min, axis.max), n -> draft.set(axis.option, n / 1000d));
    }

    /** The slider and field edit the same fixed-point units. A narrow thumb cannot select every hundredth. */
    private void addNumber(int y, Component name, double min, double max, double current, int places,
                           boolean enabled, Component help, IntConsumer change) {
        int factor = places == 3 ? 1000 : places == 2 ? 100 : 1;
        var pattern = places == 3 ? THOUSANDTHS : places == 2 ? HUNDREDTHS : INTEGER;
        var format = "%." + places + "f";
        EditBox box = new EditBox(font, X + W - 47, y, 47, H, name);
        box.setMaxLength(14);
        box.setValue(String.format(Locale.ROOT, format, current));
        var slider = addRenderableWidget(new Slider(X, y, W - 50, name,
                (int) Math.round(min * factor), (int) Math.round(max * factor), (int) Math.round(current * factor),
                n -> box.setValue(String.format(Locale.ROOT, format, n / (double) factor))));
        addRenderableWidget(box);
        slider.active = box.active = enabled;
        box.setEditable(enabled);
        box.setTooltip(Tooltip.create(help)); slider.setTooltip(Tooltip.create(help));
        box.setResponder(text -> {
            double number = pattern.matcher(text).matches() ? Double.parseDouble(text.replace(',', '.')) : Double.NaN;
            boolean valid = number >= min && number <= max;
            validate(box, valid);
            if (valid) {
                int n = (int) Math.round(number * factor);
                change.accept(n);
                slider.sync(n);
            }
        });
    }

    private void initCrosshair() {
        for (Page p : Page.values()) {
            int count = Page.values().length;
            Button b = button(X + W * p.ordinal() / count, top + 40, W / count - 1, label("page." + key(p)), () -> {
                page = p;
                shareStatus = null; shareDetail = null;
                rebuildWidgets();
            });
            if (p == page) b.active = false; else needsValid.add(b);
        }
        Mode mode = draft.get(ViewTuningConfig.MODE);
        switch (page) {
            case STYLE -> {
                needsValid.add(button(X, row(0), W, label("mode." + key(mode)), () -> {
                    draft.set(ViewTuningConfig.MODE, next(mode));
                    rebuildWidgets();
                }));
                if (mode == Mode.PRESET) {
                    button(X, row(1), 20, Component.literal("<"), () -> cyclePreset(-1)).setTooltip(Tooltip.create(label("previous")));
                    button(X + W - 20, row(1), 20, Component.literal(">"), () -> cyclePreset(1)).setTooltip(Tooltip.create(label("next")));
                } else if (mode == Mode.DESIGNER) {
                    Shape shape = draft.get(ViewTuningConfig.SHAPE);
                    needsValid.add(button(X, row(1), W, label("shape." + key(shape)), () -> {
                        draft.set(ViewTuningConfig.SHAPE, next(shape));
                        rebuildWidgets();
                    }));
                }
                boolean dynamic = draft.get(ViewTuningConfig.DYNAMIC);
                var motion = button(X, row(2), W, label(dynamic ? "motion.dynamic" : "motion.static"), () -> {
                    previewShots.clear();
                    draft.set(ViewTuningConfig.DYNAMIC, !dynamic);
                    rebuildWidgets();
                });
                needsValid.add(motion); motion.setTooltip(Tooltip.create(label("spread_hint")));
                addMeasure(Measure.SPREAD_SCALE, 3, dynamic);
                if (dynamic) {
                    addDimension(Dimension.KICK, 4, true);
                    addMeasure(Measure.RECOVERY, 5, true);
                    int r = previewRadius();
                    if (r > 20) {
                        int w = Math.min(2 * r, 108);
                        button(previewX(r) - w / 2, height / 2 + r + 2, w, label("preview_shot"),
                                () -> previewShots.fire(Util.getMillis(), draft.get(Measure.RECOVERY.option)));
                    }
                }
            }
            case GEOMETRY -> {
                boolean lines = mode == Mode.DESIGNER;
                Shape shape = draft.get(ViewTuningConfig.SHAPE);
                boolean quad = lines && shape == Shape.QUAD, ring = lines && shape == Shape.RING || quad;
                addDimension(ring ? Dimension.RADIUS : lines ? Dimension.LENGTH : Dimension.SIZE, 0, true);
                addMeasure(Measure.ASPECT, 1, !lines || shape != Shape.SIDES);
                if (lines) {
                    if (quad) addMeasure(Measure.QUAD_SPAN, 2, true);
                    else if (!ring) addDimension(Dimension.GAP, 2, true);
                    addDimension(Dimension.THICKNESS, 3, true);
                    toggle(X, 4, ViewTuningConfig.DOT, "dot");
                    toggle(X + HALF + 2, 4, ViewTuningConfig.OUTLINE, "outline");
                    addDimension(Dimension.DOT_SIZE, 5, draft.get(ViewTuningConfig.DOT));
                } else {
                    TextureCenter center = draft.get(ViewTuningConfig.TEXTURE_CENTER);
                    needsValid.add(button(X, row(2), W, label("center." + key(center)), () -> {
                        draft.set(ViewTuningConfig.TEXTURE_CENTER, next(center));
                        rebuildWidgets();
                    }));
                    addDimension(Dimension.DOT_SIZE, 3, center == TextureCenter.DOT);
                }
            }
            case COLOR -> {
                new TuningColorPicker(font, X, row(0), W, draft, this::addRenderableWidget, this::validate);
                addMeasure(Measure.OPACITY, 5, true);
            }
            case MORE -> initMore();
            case SHARE -> {
                shareButtons(row(0));
                foreignButtons(row(1));
            }
            case RULES -> initRules();
        }
    }

    // An inherited style is read-only until the first edit. Capture the entire resolved HUD on
    // edit; merely browsing a type/gun must not pin it or copy its position. All of this is local
    // to this screen until Save, including deleting an existing rule.
    private void stageHud() {
        if (crosshairTab && target.scope != Scope.DEFAULT && draft.changed())
            working.setHud(target.type(), target.gun(), draft);
    }

    private void loadTarget() {
        draft = !crosshairTab || target.scope == Scope.DEFAULT ? working.base()
                : new TuningValues.Draft(working.hud(target.type(), target.gun()));
        previewShots.clear();
    }

    private void select(Scope scope, @Nullable String key) {
        stageHud();
        target.scope = scope;
        if (key != null) target.select(key);
        loadTarget(); shareStatus = null; shareDetail = null;
        rebuildWidgets();
    }

    private void initRules() {
        for (Scope scope : Scope.values()) {
            var b = button(X + W * scope.ordinal() / 3, row(0), W / 3 - 1, label("scope." + key(scope)), () -> select(scope, null));
            b.active = scope != target.scope && target.available(scope);
        }
        if (target.scope == Scope.DEFAULT) return;
        button(X, row(2), 22, Component.literal("<"), () -> select(target.scope, target.step(-1)));
        button(X + 24, row(2), W - 48, label("held"), () -> select(target.scope, target.held())).active = target.held() != null;
        button(X + W - 22, row(2), 22, Component.literal(">"), () -> select(target.scope, target.step(1)));
        var search = addRenderableWidget(new EditBox(font, X, row(3), W - 47, H, label("search_hint")));
        search.setMaxLength(256); search.setHint(label("search_hint"));
        button(X + W - 45, row(3), 45, label("find"), () -> {
            var match = target.find(search.getValue());
            if (match != null) select(target.scope, match); else { shareStatus = "not_found"; shareDetail = null; }
        });
        boolean override = draft.changed() || working.overrides(target.type(), target.gun());
        button(X, row(4), W, label(override ? "inherit" : "customize"), () -> {
            if (override) working.inherit(target.type(), target.gun());
            else working.setHud(target.type(), target.gun(), draft);
            loadTarget(); shareStatus = null; shareDetail = null; rebuildWidgets();
        });
    }

    private static String key(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
    private static <E extends Enum<E>> E next(E e) {
        E[] all = e.getDeclaringClass().getEnumConstants();
        return all[(e.ordinal() + 1) % all.length];
    }

    private void addMeasure(Measure m, int index, boolean enabled) {
        addNumber(row(index), label(key(m)), m.min, m.max, draft.get(m.option), 0, enabled,
                label("int_range", m.min, m.max), n -> draft.set(m.option, n));
    }

    private void addDimension(Dimension d, int index, boolean enabled) {
        var help = Component.empty().append(label("geometry_range", d.min, d.max));
        if (d == Dimension.DOT_SIZE) help.append(" ").append(label("dot_size_hint"));
        addNumber(row(index), label(key(d)), d.min, d.max, draft.get(d.option), 2, enabled,
                help, n -> draft.set(d.option, n / 100d));
    }

    private int previewRadius() { return Math.min(80, (width - X - W - 18) / 2); }
    private int previewX(int r) { return Math.max(width / 2, X + W + 8 + r); }

    private void shareButtons(int y) {
        var group = crosshairTab ? TuningShare.CROSSHAIR : TuningShare.POSITION;
        needsValid.add(button(X, y, HALF, label("copy"), () -> {
            minecraft.keyboardHandler.setClipboard(group.encode(draft));
            shareStatus = "copied"; shareDetail = null;
        }));
        needsValid.add(button(X + HALF + 2, y, HALF, label("paste"), () -> {
            String clip = minecraft.keyboardHandler.getClipboard();
            shareDetail = null;
            if (group.decode(clip, draft)) {
                shareStatus = "imported";
                rebuildWidgets();
                return;
            }
            // Codes from other games convert once, for this window, into an ordinary designer style.
            var foreign = crosshairTab ? ForeignCrosshairs.paste(clip, draft) : null;
            if (foreign == null) { shareStatus = "bad_code"; return; }
            previewShots.clear();
            shareStatus = "imported";
            shareDetail = foreignDetail("foreign.imported", label("foreign.source." + foreign.source()), foreign.style().lost, foreign.assumed());
            rebuildWidgets();
        }));
    }

    private void foreignButtons(int y) {
        for (var game : ForeignCodes.Game.values()) {
            int x = X + game.ordinal() * (HALF + 2);
            var b = button(x, y, HALF, label("foreign.copy." + key(game)), () -> {
                var lost = new LinkedHashSet<String>();
                String code = ForeignCrosshairs.copy(draft, game, lost);
                if (code == null) {
                    shareStatus = draft.get(ViewTuningConfig.MODE) == Mode.DESIGNER ? "foreign.no_shape" : "foreign.designer_only";
                    shareDetail = null;
                    return;
                }
                minecraft.keyboardHandler.setClipboard(code);
                shareStatus = "foreign.copied";
                shareDetail = foreignDetail("foreign.exported", label("foreign.game." + key(game)), lost, Set.of());
            });
            b.setTooltip(Tooltip.create(label("foreign.copy_hint")));
            needsValid.add(b);
        }
    }

    /** "From CS2 (approximate). Not converted: split, scope dot." */
    private static Component foreignDetail(String key, Component game, Set<String> lost, Set<String> assumed) {
        var line = Component.empty().append(label(key, game));
        if (!assumed.isEmpty()) {
            // Console sizes left out: "Not given, CS2 default used: length 8, screen height (pixels of this window)."
            var names = Component.empty();
            boolean first = true;
            for (String entry : assumed) {
                if (!first) names.append(label("foreign.separator"));
                int colon = entry.indexOf(':');
                names.append(colon < 0 ? label("foreign.assumed." + entry)
                        : label("foreign.assumed." + entry.substring(0, colon), Component.literal(entry.substring(colon + 1))));
                first = false;
            }
            line.append(" ").append(label("foreign.assumed", names));
        }
        if (!lost.isEmpty()) {
            var names = Component.empty();
            boolean first = true;
            for (String id : lost) {
                if (!first) names.append(label("foreign.separator"));
                names.append(label("foreign.lost." + id));
                first = false;
            }
            line.append(" ").append(label("foreign.dropped", names));
        }
        return line;
    }

    private void initMore() {
        var outline = button(X, row(0), HALF, label("more.outline"), () -> { outerSection = false; rebuildWidgets(); });
        var outer = button(X + HALF + 2, row(0), HALF, label("more.outer"), () -> { outerSection = true; rebuildWidgets(); });
        (outerSection ? outer : outline).active = false;
        needsValid.add(outerSection ? outline : outer);
        if (!outerSection) {
            boolean on = draft.get(ViewTuningConfig.OUTLINE);
            addDimension(Dimension.OUTLINE_WIDTH, 1, on);
            addMeasure(Measure.OUTLINE_OPACITY, 2, on);
            var box = new EditBox(font, X + W - 64, row(3), 64, H, label("outline_rgb"));
            box.setMaxLength(7);
            box.setValue(String.format(Locale.ROOT, "#%06X", draft.get(ViewTuningConfig.OUTLINE_RGB)));
            box.setTooltip(Tooltip.create(label("rgb_hint")));
            box.active = on; box.setEditable(on);
            box.setResponder(text -> {
                boolean valid = HEX6.matcher(text).matches();
                validate(box, valid);
                if (valid) draft.set(ViewTuningConfig.OUTLINE_RGB, Integer.parseInt(text.startsWith("#") ? text.substring(1) : text, 16));
            });
            addRenderableWidget(box);
            toggle(X, 4, ViewTuningConfig.OUTLINE, "outline");
        } else {
            boolean on = draft.get(ViewTuningConfig.OUTER);
            toggle(X, 1, ViewTuningConfig.OUTER, "outer").setTooltip(Tooltip.create(label("outer_hint")));
            boolean outerMoves = !draft.get(ViewTuningConfig.OUTER_FIXED), innerFixed = draft.get(ViewTuningConfig.INNER_FIXED);
            String motion = outerMoves ? innerFixed ? "outer" : "both" : innerFixed ? "none" : "inner";
            var cycle = button(X + HALF + 2, row(1), HALF, label("outer_motion." + motion), () -> {
                // both -> outer only -> inner only -> none
                boolean nextOuter, nextFixed;
                switch (motion) {
                    case "both" -> { nextOuter = true; nextFixed = true; }
                    case "outer" -> { nextOuter = false; nextFixed = false; }
                    case "inner" -> { nextOuter = false; nextFixed = true; }
                    default -> { nextOuter = true; nextFixed = false; }
                }
                previewShots.clear();
                draft.set(ViewTuningConfig.OUTER_FIXED, !nextOuter);
                draft.set(ViewTuningConfig.INNER_FIXED, nextFixed);
                rebuildWidgets();
            });
            cycle.active = on;
            cycle.setTooltip(Tooltip.create(label("outer_motion_hint")));
            if (on) needsValid.add(cycle);
            addDimension(Dimension.OUTER_LENGTH, 2, on);
            addDimension(Dimension.OUTER_GAP, 3, on);
            addDimension(Dimension.OUTER_THICKNESS, 4, on);
            addMeasure(Measure.OUTER_OPACITY, 5, on);
        }
    }

    private Button toggle(int x, int index, BooleanValue option, String key) {
        var b = button(x, row(index), HALF, toggleLabel(key, option), () -> {
            draft.set(option, !draft.get(option));
            rebuildWidgets();
        });
        needsValid.add(b);
        return b;
    }

    private Component toggleLabel(String key, BooleanValue option) {
        return label("value", label(key), Component.translatable(draft.get(option) ? "options.on" : "options.off"));
    }

    private void cyclePreset(int delta) {
        CrosshairType[] presets = CrosshairType.values();
        draft.set(RenderConfig.CROSSHAIR_TYPE, presets[Math.floorMod(draft.get(RenderConfig.CROSSHAIR_TYPE).ordinal() + delta, presets.length)]);
    }

    private void validate(EditBox field, boolean valid) {
        if (valid) invalid.remove(field); else invalid.add(field);
        field.setTextColor(valid ? 0xFFE0E0E0 : 0xFFFF7777);
        needsValid.forEach(button -> button.active = invalid.isEmpty());
    }

    private void resetPage() {
        shareStatus = null; shareDetail = null;
        if (crosshairTab) {
            draft.reset(ViewTuningConfig.DYNAMIC);
            draft.reset(ViewTuningConfig.SHAPE);
            draft.reset(ViewTuningConfig.TEXTURE_CENTER);
            draft.reset(ViewTuningConfig.MODE);
            draft.reset(RenderConfig.CROSSHAIR_TYPE);
            for (Measure measure : Measure.values()) draft.reset(measure.option);
            for (Dimension d : Dimension.values()) draft.reset(d.option);
            previewShots.clear();
            draft.reset(ViewTuningConfig.RGB);
            draft.reset(ViewTuningConfig.DOT);
            draft.reset(ViewTuningConfig.OUTLINE);
            draft.reset(ViewTuningConfig.OUTLINE_RGB);
            draft.reset(ViewTuningConfig.OUTER);
            draft.reset(ViewTuningConfig.OUTER_FIXED);
            draft.reset(ViewTuningConfig.INNER_FIXED);
        } else {
            for (Axis axis : Axis.values()) draft.reset(axis.option);
        }
        rebuildWidgets();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float delta) {
        // No panorama, full-screen tint or blur: the world and actual held model are the preview.
        gui.fill(X - 4, top - 2, X + W + 4, top + 226, 0xDD172028);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float delta) {
        if (!isCurrentAccount()) return;
        Component heading = !invalid.isEmpty() ? label("invalid") : saveFailed ? label("save_failed") : !crosshairTab ? title
                : target.scope == Scope.DEFAULT ? label("editing_default") : label("value", label("scope." + key(target.scope)), target.name(target.key()));
        gui.text(font, font.plainSubstrByWidth(heading.getString(), W - 2), X + 1, top + 5, invalid.isEmpty() && !saveFailed ? -1 : 0xFFFF9999, false);
        if (crosshairTab) {
            Mode mode = draft.get(ViewTuningConfig.MODE);
            switch (page) {
                case STYLE -> {
                    if (mode == Mode.PRESET) gui.centeredText(font, draft.get(RenderConfig.CROSSHAIR_TYPE).name(), X + W / 2, row(1) + 5, -1);
                    if (!draft.get(ViewTuningConfig.DYNAMIC)) hint(gui, label(mode == Mode.PNG ? "png_hint" : "spread_hint"), row(4));
                }
                case GEOMETRY -> {
                    if (mode != Mode.DESIGNER) hint(gui, label("center_hint"), row(4));
                    else if (draft.get(ViewTuningConfig.SHAPE) == Shape.RING) hint(gui, label("ring_hint"), row(2) + 4);
                }
                case COLOR -> {
                    gui.text(font, label("rgb"), X + 2, row(4) + 5, -1, false);
                    gui.fill(X + W - 96, row(4) + 3, X + W - 84, row(4) + 15, 0xFF000000 | draft.get(ViewTuningConfig.RGB));
                }
                case RULES -> {
                    if (target.scope == Scope.DEFAULT) hint(gui, label("rule_hint"), row(2));
                    else {
                        gui.text(font, font.plainSubstrByWidth(target.name(target.key()).getString(), W - 4), X + 2, row(1) + 5, -1, false);
                        if (shareStatus != null) status(gui, row(5) + 4);
                        else gui.text(font, font.plainSubstrByWidth(target.key(), W - 4), X + 2, row(5) + 4, 0xFFE0E7E9, false);
                    }
                }
                case MORE -> {
                    if (!outerSection) {
                        gui.text(font, label("outline_rgb"), X + 2, row(3) + 5, -1, false);
                        gui.fill(X + W - 80, row(3) + 3, X + W - 68, row(3) + 15, 0xFF000000 | draft.get(ViewTuningConfig.OUTLINE_RGB));
                        if (mode != Mode.DESIGNER) hint(gui, label("more_hint"), row(5));
                    }
                }
                case SHARE -> {
                    if (shareStatus != null) {
                        status(gui, row(2) + 4);
                        if (shareDetail != null) detail(gui, shareDetail, row(2) + 4 + font.lineHeight);
                    } else hint(gui, label("share_hint"), row(2) + 4);
                }
            }
            int r = previewRadius();
            int cx = previewX(r), cy = height / 2;
            if (r > 4) {
                gui.fill(cx - r, cy - r, cx, cy + r, 0xFF35414B);
                gui.fill(cx, cy - r, cx + r, cy + r, 0xFF8D999E);
                gui.centeredText(font, label("preview"), cx, cy - r - 12, -1);
                GunCrosshair.draw(gui, cx, cy, draft, r - 3, previewShots.sample(Util.getMillis()));
            }
        } else {
            hint(gui, label("model_hint"), top + 102);
            status(gui, top + 163);
        }
        super.extractRenderState(gui, mouseX, mouseY, delta);
    }

    private void status(GuiGraphicsExtractor gui, int y) {
        if (shareStatus != null) gui.text(font, font.plainSubstrByWidth(label(shareStatus).getString(), W - 4), X + 2, y,
                shareStatus.equals("bad_code") || shareStatus.startsWith("foreign.no") || shareStatus.endsWith("_only") ? 0xFFFF9999 : 0xFF9EEDB5, false);
    }

    /** At most five wrapped lines so long lists never run into the reset button. */
    private void detail(GuiGraphicsExtractor gui, Component message, int y) {
        var lines = font.split(message, W - 4);
        for (int i = 0; i < Math.min(5, lines.size()); i++) {
            gui.text(font, lines.get(i), X + 2, y, 0xFFFFE08A, false);
            y += font.lineHeight;
        }
    }


    private void hint(GuiGraphicsExtractor gui, Component message, int y) {
        for (var line : font.split(message, W - 4)) {
            gui.text(font, line, X + 2, y, 0xFFE0E7E9, false);
            y += font.lineHeight;
        }
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }

    private static final class Slider extends AbstractSliderButton {
        private final Component name;
        private final int min, max;
        private final IntConsumer change;

        Slider(int x, int y, int width, Component name, int min, int max, int current, IntConsumer change) {
            super(x, y, width, H, name, 0);
            this.name = name;
            this.min = min;
            this.max = max;
            this.change = change;
            sync(current);
        }

        private void sync(int n) { value = (n - min) / (double) (max - min); updateMessage(); }
        private int number() { return min + (int) Math.round(value * (max - min)); }
        @Override protected void applyValue() { change.accept(number()); }
        @Override protected void updateMessage() { setMessage(name); }
    }
}
