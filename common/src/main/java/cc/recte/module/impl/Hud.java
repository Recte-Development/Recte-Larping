package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.lyrics.LyricsService;
import cc.recte.module.impl.lyrics.MediaPlayer;
import cc.recte.module.impl.lyrics.MediaSession;
import cc.recte.module.impl.overlay.ArmorPanel;
import cc.recte.module.impl.overlay.CooldownsPanel;
import cc.recte.module.impl.overlay.HudCanvas;
import cc.recte.module.impl.overlay.HudEditorScreen;
import cc.recte.module.impl.overlay.HudElement;
import cc.recte.module.impl.overlay.HudLayout;
import cc.recte.module.impl.overlay.InfoPanel;
import cc.recte.module.impl.overlay.InventoryPanel;
import cc.recte.module.impl.overlay.KeybindsPanel;
import cc.recte.module.impl.overlay.Keystrokes;
import cc.recte.module.impl.overlay.ModuleList;
import cc.recte.module.impl.overlay.MusicBar;
import cc.recte.module.impl.overlay.PotionsPanel;
import cc.recte.module.impl.overlay.SpeedGraph;
import cc.recte.module.impl.overlay.Watermark;
import cc.recte.platform.EffectView;
import cc.recte.platform.FontRole;
import cc.recte.platform.GameKey;
import cc.recte.platform.ItemView;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.PlayerView;
import cc.recte.platform.Renderer;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.setting.TextSetting;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The HUD panels and where they sit; the layout is edited on {@link HudEditorScreen}. */
public final class Hud extends Module {
    /** Over an element the editor previews while it is hidden. */
    private static final int HIDDEN_TINT = 0x7030343A;
    private static final List<String> PREVIEW_ARMOR = Arrays.asList("minecraft:diamond_helmet",
            "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots");
    private static final List<String> PREVIEW_INVENTORY = Arrays.asList("minecraft:ender_pearl",
            "minecraft:diamond_sword", "minecraft:golden_apple");

    private final ActionSetting editLayout = add(new ActionSetting("Edit HUD layout",
            "Move, resize and hide the HUD panels", HudEditorScreen::open));
    private final ModeSetting font = add(new ModeSetting("HUD Font", "Font used by every HUD overlay",
            "Inter", "Inter", "Minecraft"));
    private final BooleanSetting watermark = add(new BooleanSetting("Watermark", "Show the Recte watermark", true));
    private final BooleanSetting moduleList = add(new BooleanSetting("Module List", "Show active modules", true));
    private final BooleanSetting infoPanel = add(new BooleanSetting("Info Panel", "Show your coordinates", true));
    private final BooleanSetting keybinds = add(new BooleanSetting("Keybinds", "List modules that have a keybind",
            true));
    private final BooleanSetting potions = add(new BooleanSetting("Potions", "List your status effects", false));
    private final BooleanSetting armor = add(new BooleanSetting("Armor", "Show your armor and its durability", true));
    private final BooleanSetting speed = add(new BooleanSetting("Speed", "Graph how fast you move", false));
    private final BooleanSetting inventory = add(new BooleanSetting("Inventory",
            "Show the inventory slots above your hotbar", false));
    private final BooleanSetting cooldowns = add(new BooleanSetting("Cooldowns",
            "Show items waiting out a use cooldown", false));
    private final BooleanSetting keystrokes = add(new BooleanSetting("Keystrokes",
            "Show the movement keys and mouse buttons", false));
    private final BooleanSetting watermarkUser = add(new BooleanSetting("Watermark User",
            "Show your face and name", true));
    private final BooleanSetting watermarkIp = add(new BooleanSetting("Watermark IP", "Show the server address", true));
    private final BooleanSetting watermarkFps = add(new BooleanSetting("Watermark FPS", "Show frame rate", true));
    private final BooleanSetting watermarkTime = add(new BooleanSetting("Watermark Time", "Show local time", true));
    private final ModeSetting logoSide = add(new ModeSetting("Watermark Logo Side", "Logo tile position",
            "Left", "Left", "Right"));
    private final ModeSetting keybindDisplay = add(new ModeSetting("Keybind Display",
            "Always lists every bound module; Active Only lists the enabled ones", "Always", "Always", "Active Only"));
    private final ModeSetting cooldownItems = add(new ModeSetting("Cooldown Items",
            "Combat lists ender pearls, chorus fruit, golden apples and shields", "Combat", "Combat", "All"));
    private final BooleanSetting inventoryHeader = add(new BooleanSetting("Inventory Header",
            "Title bar above the inventory grid", true));
    private final BooleanSetting keystrokesMouse = add(new BooleanSetting("Keystrokes Mouse",
            "Show the mouse buttons", true));
    private final BooleanSetting keystrokesSpace = add(new BooleanSetting("Keystrokes Space", "Show the space bar",
            true));
    private final BooleanSetting keystrokesCps = add(new BooleanSetting("Keystrokes CPS",
            "Clicks per second on the mouse buttons", true));
    private final BooleanSetting keystrokesArrows = add(new BooleanSetting("Keystrokes Arrows",
            "Label the movement keys with arrows", false));
    private final NumberSetting keystrokesPadding = add(new NumberSetting("Keystrokes Padding",
            "Room around the keys", 5, 1, 10, 1));
    private final NumberSetting keystrokesBackground = add(new NumberSetting("Keystrokes BG Alpha",
            "Background opacity, 0 to 255", 150, 0, 255, 5));
    private final ModeSetting armorLayout = add(new ModeSetting("Armor Layout", "Pieces in a row or a column",
            "Horizontal", "Horizontal", "Vertical"));
    private final NumberSetting armorSpacing = add(new NumberSetting("Armor Spacing", "Gap between pieces",
            5, 0, 20, 1));
    private final ModeSetting armorDurability = add(new ModeSetting("Armor Durability",
            "Durability under each piece, as a percentage or the uses left", "Percent", "Off", "Percent",
            "Remaining"));
    private final BooleanSetting armorBars = add(new BooleanSetting("Armor Bars", "Durability bar under each piece",
            true));
    private final BooleanSetting armorBackground = add(new BooleanSetting("Armor Background",
            "Panel behind the armor", false));
    private final BooleanSetting armorEmptySlots = add(new BooleanSetting("Armor Empty Slots",
            "Keep room for empty slots", true));
    private final BooleanSetting armorReverse = add(new BooleanSetting("Armor Reverse", "Boots first", false));
    private final BooleanSetting armorHeldItems = add(new BooleanSetting("Armor Held Items",
            "Also show what you hold in each hand", false));
    private final BooleanSetting lowHealthWarning = add(new BooleanSetting("Armor Low Health Warning",
            "Pulsing warning sign while your health is low", true));
    private final NumberSetting lowHealthHearts = add(new NumberSetting("Armor Low Health Hearts",
            "Hearts at or below which health counts as low, absorption included", 4, 0.5, 10, 0.5));
    private final ColorSetting speedHeader = add(new ColorSetting("Speed Header",
            "Header color without the card background", 0xB3000000));
    private final ColorSetting speedBackground = add(new ColorSetting("Speed Background",
            "Graph background without the card background", 0xB3000000));
    private final ColorSetting speedLine = add(new ColorSetting("Speed Line", "Curve color", 0xFFE3E7ED));
    private final BooleanSetting speedCard = add(new BooleanSetting("Speed Card Background",
            "Panel look instead of the two colors above", true));
    private final BooleanSetting blurPanels = add(new BooleanSetting("Blur Panels",
            "Blur the world behind each HUD panel", true));
    private final BooleanSetting lightSweep = add(new BooleanSetting("Light Sweep",
            "Faint light band crossing every HUD panel", true));
    private final BooleanSetting panelGlow = add(new BooleanSetting("Panel Glow",
            "Accent gradient and edge light inside HUD panels", true));
    private final ModeSetting moduleListStyle = add(new ModeSetting("Module List Style",
            "Card lists active modules in a titled panel; Rows keeps the stepped list", "Card", "Card", "Rows"));
    private final BooleanSetting musicBar = add(new BooleanSetting("Music Bar",
            "Show the song playing in a desktop music app", false));
    private final ModeSetting musicLayout = add(new ModeSetting("Music Layout", "Music card layout", "Bottom",
            "Bottom", "Compact"));
    private final BooleanSetting musicProgress = add(new BooleanSetting("Music Progress", "Show track progress",
            true));
    private final BooleanSetting musicTime = add(new BooleanSetting("Music Time",
            "Show track position and duration", true));
    private final TextSetting layout = add(new TextSetting("Layout", "Positions and sizes of the HUD panels", "",
            1024));

    private final Map<HudElement, BooleanSetting> toggles = new EnumMap<HudElement, BooleanSetting>(HudElement.class);
    private final Map<HudElement, List<Setting<?>>> elementSettings =
            new EnumMap<HudElement, List<Setting<?>>>(HudElement.class);
    private final ModuleList modules = new ModuleList();
    private final KeybindsPanel keybindsPanel = new KeybindsPanel();
    private final PotionsPanel potionsPanel = new PotionsPanel();
    private final SpeedGraph speedGraph = new SpeedGraph();
    private final Keystrokes keystrokesPanel = new Keystrokes();
    private String parsedLayout;
    /** Reads the desktop music app while the Music Bar is on. */
    private LyricsService music;
    private HudLayout parsed;

    public Hud() {
        super("HUD", "Pick what info shows on your screen", Category.VISUALS);
        layout.visibleWhen(() -> false);
        toggle(HudElement.WATERMARK, watermark, watermarkUser, watermarkIp, watermarkFps, watermarkTime, logoSide);
        toggle(HudElement.INFO, infoPanel);
        toggle(HudElement.MODULES, moduleList, moduleListStyle);
        toggle(HudElement.EFFECTS, potions);
        toggle(HudElement.KEYBINDS, keybinds, keybindDisplay);
        toggle(HudElement.ARMOR, armor, armorLayout, armorSpacing, armorDurability, armorBars, armorBackground,
                armorEmptySlots, armorReverse, armorHeldItems, lowHealthWarning, lowHealthHearts);
        toggle(HudElement.SPEED, speed, speedHeader, speedBackground, speedLine, speedCard);
        toggle(HudElement.COOLDOWNS, cooldowns, cooldownItems);
        toggle(HudElement.INVENTORY, inventory, inventoryHeader);
        toggle(HudElement.KEYSTROKES, keystrokes, keystrokesMouse, keystrokesSpace, keystrokesCps, keystrokesArrows,
                keystrokesPadding, keystrokesBackground);
        toggle(HudElement.MUSIC, musicBar, musicLayout, musicProgress, musicTime);
        keystrokesCps.visibleWhen(() -> keystrokes.isOn() && keystrokesMouse.isOn());
        lowHealthHearts.visibleWhen(() -> armor.isOn() && lowHealthWarning.isOn());
        speedHeader.visibleWhen(() -> speed.isOn() && !speedCard.isOn());
        speedBackground.visibleWhen(() -> speed.isOn() && !speedCard.isOn());
    }

    /** Ties an element to the switch that shows it and the settings of its own, shown only while it is on. */
    private void toggle(HudElement element, BooleanSetting shown, Setting<?>... own) {
        toggles.put(element, shown);
        List<Setting<?>> settings = new ArrayList<Setting<?>>(Arrays.asList(own));
        settings.add(font);
        elementSettings.put(element, settings);
        for (Setting<?> setting : own) {
            setting.visibleWhen(shown::isOn);
        }
    }

    @Override
    protected void onDisable() {
        modules.reset();
        keybindsPanel.reset();
        potionsPanel.reset();
        speedGraph.reset();
        keystrokesPanel.reset();
        releaseMusic();
    }

    private void releaseMusic() {
        if (music != null) {
            LyricsService.release(this);
            music = null;
        }
    }

    @Override
    public void onTick() {
        if (musicBar.isOn() && music == null) {
            music = LyricsService.acquire(this, MediaPlayer.ANY);
        } else if (!musicBar.isOn()) {
            releaseMusic();
        }
        PlayerView player = Recte.platform().player();
        if (player == null) {
            speedGraph.reset();
        } else if (speed.isOn()) {
            speedGraph.sample(player.speed());
        }
    }

    @Override
    public void onMouseButton(int button, boolean pressed) {
        if (pressed) {
            keystrokesPanel.click(button, System.nanoTime());
        }
    }

    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        if (!HudEditorScreen.isOpen()) {
            draw(renderer, width, height, false, false, null);
        }
    }

    /**
     * Draws every shown element as the editor shows them, with samples where the player has nothing to show, and
     * the hidden ones too when asked or when selected. Returns where each landed.
     */
    public Map<HudElement, HudLayout.Bounds> drawForEditor(Renderer renderer, int width, int height,
                                                          boolean previewHidden, HudElement selected) {
        return draw(renderer, width, height, true, previewHidden, selected);
    }

    /** Saved positions and sizes, read again whenever the setting changes. */
    public HudLayout layout() {
        if (!layout.get().equals(parsedLayout)) {
            parsedLayout = layout.get();
            parsed = HudLayout.parse(parsedLayout);
        }
        return parsed;
    }

    /** Stores changes made to {@link #layout()}. */
    public void saveLayout() {
        String encoded = layout().encode();
        parsedLayout = encoded;
        layout.set(encoded);
    }

    /** Where the crosshair element sits; Custom Crosshair and Click Pulse draw at its middle. */
    public HudLayout.Bounds crosshair(int screenWidth, int screenHeight) {
        return layout().place(HudElement.CROSSHAIR, HudElement.CROSSHAIR_SIZE, HudElement.CROSSHAIR_SIZE, screenWidth,
                screenHeight);
    }

    /** Whether the element shows in game: the HUD and the element's switch are on, or Custom Crosshair for it. */
    public boolean isShown(HudElement element) {
        if (element == HudElement.CROSSHAIR) {
            return Recte.modules().get(CustomCrosshair.class).isEnabled();
        }
        return isEnabled() && toggles.get(element).isOn();
    }

    /** Shows or hides an element; showing one also turns on the module that draws it. */
    public void setShown(HudElement element, boolean shown) {
        if (element == HudElement.CROSSHAIR) {
            Recte.modules().get(CustomCrosshair.class).setEnabled(shown);
            return;
        }
        if (shown) {
            setEnabled(true);
        }
        toggles.get(element).set(shown);
    }

    /** The settings that change how an element looks, as the editor lists them. */
    public List<Setting<?>> settings(HudElement element) {
        if (element == HudElement.CROSSHAIR) {
            return Recte.modules().get(CustomCrosshair.class).settings();
        }
        return Collections.unmodifiableList(elementSettings.get(element));
    }

    private Map<HudElement, HudLayout.Bounds> draw(Renderer renderer, int width, int height, boolean editing,
                                                   boolean previewHidden, HudElement selected) {
        Platform platform = Recte.platform();
        PlayerView player = platform.player();
        long now = System.nanoTime();
        HudCanvas canvas = new HudCanvas(renderer, platform.fonts(), layout(), width, height, now,
                font.is("Minecraft") ? FontRole.MINECRAFT : FontRole.MEDIUM, panelGlow.isOn(), lightSweep.isOn(),
                blurPanels.isOn());
        for (HudElement element : HudElement.values()) {
            boolean shown = isShown(element);
            if (!shown && !(editing && (previewHidden || element == selected))) {
                continue;
            }
            if (drawElement(canvas, renderer, element, platform, player, editing, now) && editing && !shown) {
                HudLayout.Bounds bounds = canvas.placed().get(element);
                renderer.rect(bounds.x, bounds.y, bounds.width, bounds.height, HIDDEN_TINT);
            }
        }
        return canvas.placed();
    }

    /** Returns false when the element has nothing to show and was not drawn. */
    private boolean drawElement(HudCanvas canvas, Renderer renderer, HudElement element, Platform platform,
                                PlayerView player, boolean editing, long now) {
        switch (element) {
            case WATERMARK:
                Watermark.draw(canvas, logoSide.is("Right"), platform.textures().get("textures/logo.png"),
                        watermarkSegments(platform, player));
                return true;
            case INFO:
                InfoPanel.draw(canvas, player == null ? InfoPanel.SAMPLE
                        : InfoPanel.coordinates(player.x(), player.y(), player.z()));
                return true;
            case MODULES:
                List<String> enabled = new ArrayList<String>();
                for (Module module : Recte.modules().all()) {
                    if (module.isEnabled()) {
                        enabled.add(module.name());
                    }
                }
                if (moduleListStyle.is("Rows")) {
                    modules.drawRows(canvas, enabled);
                } else {
                    modules.drawCard(canvas, enabled, now);
                }
                return true;
            case EFFECTS:
                return drawPotions(canvas, platform, player, editing, now);
            case KEYBINDS:
                keybindsPanel.draw(canvas, keybindRows(editing), now, editing);
                return true;
            case ARMOR:
                return drawArmor(canvas, platform, player, editing);
            case CROSSHAIR:
                if (!editing) {
                    return false;
                }
                HudLayout.Bounds bounds = canvas.place(element, HudElement.CROSSHAIR_SIZE, HudElement.CROSSHAIR_SIZE);
                float half = HudElement.CROSSHAIR_SIZE / 2f * bounds.scale;
                Recte.modules().get(CustomCrosshair.class).drawPreview(renderer, bounds.x + half, bounds.y + half,
                        bounds.scale);
                return true;
            case SPEED:
                speedGraph.draw(canvas, new SpeedGraph.Look(speedHeader.argb(), speedBackground.argb(),
                        speedLine.argb(), speedCard.isOn()), now, editing);
                return true;
            case INVENTORY:
                InventoryPanel.draw(canvas, inventorySlots(platform, player, editing), inventoryHeader.isOn());
                return true;
            case COOLDOWNS:
                return drawCooldowns(canvas, platform, player, editing);
            case MUSIC:
                MediaSession song = music == null ? null : music.snapshot().playback();
                if (song == null && !editing) {
                    return false;
                }
                MusicBar.draw(canvas, song == null ? MusicBar.SAMPLE_TITLE : song.title(),
                        song == null ? MusicBar.SAMPLE_ARTIST : song.artist(),
                        song == null ? 72 : song.positionAt(now), song == null ? 200 : song.duration(),
                        musicLayout.is("Compact"), musicProgress.isOn(), musicTime.isOn());
                return true;
            case KEYSTROKES:
                keystrokesPanel.draw(canvas, new Keystrokes.Look(keystrokesMouse.isOn(), keystrokesSpace.isOn(),
                                keystrokesCps.isOn(), keystrokesArrows.isOn(), keystrokesPadding.intValue(),
                                keystrokesBackground.intValue()),
                        editing || player == null ? EnumSet.noneOf(GameKey.class) : keysDown(player), now);
                return true;
            default:
                throw new IllegalStateException("No drawing for " + element);
        }
    }

    private List<Watermark.Segment> watermarkSegments(Platform platform, PlayerView player) {
        List<Watermark.Segment> segments = new ArrayList<Watermark.Segment>();
        if (watermarkUser.isOn()) {
            segments.add(player == null ? Watermark.Segment.user("Player", null)
                    : Watermark.Segment.user(player.name(), player.skin()));
        }
        if (watermarkIp.isOn()) {
            String address = player == null ? null : player.serverAddress();
            segments.add(Watermark.Segment.server(address == null ? "singleplayer" : address));
        }
        if (watermarkFps.isOn()) {
            segments.add(Watermark.Segment.frameRate(platform.fps()));
        }
        if (watermarkTime.isOn()) {
            segments.add(Watermark.Segment.clock(LocalTime.now()));
        }
        return segments;
    }

    private List<KeybindsPanel.Row> keybindRows(boolean editing) {
        boolean activeOnly = keybindDisplay.is("Active Only");
        List<KeybindsPanel.Row> rows = new ArrayList<KeybindsPanel.Row>();
        for (Module module : Recte.modules().all()) {
            int key = module.keybind().get();
            if (key != Keys.NONE) {
                rows.add(new KeybindsPanel.Row(module.name(), Keys.name(key).toUpperCase(Locale.ROOT),
                        module.isEnabled(), module.isEnabled() || !activeOnly));
            }
        }
        if (rows.isEmpty() && editing) {
            rows.add(new KeybindsPanel.Row("HUD", "H", true, true));
            rows.add(new KeybindsPanel.Row("Click Pulse", "V", false, true));
        }
        return rows;
    }

    private boolean drawPotions(HudCanvas canvas, Platform platform, PlayerView player, boolean editing, long now) {
        List<PotionsPanel.Row> rows = new ArrayList<PotionsPanel.Row>();
        if (player != null) {
            for (EffectView effect : player.effects()) {
                rows.add(PotionsPanel.Row.of(effect));
            }
        }
        if (rows.isEmpty()) {
            if (!editing) {
                potionsPanel.reset();
                return false;
            }
            rows.add(PotionsPanel.Row.sample("Speed", 1, 45 * 20, platform.previewEffect("minecraft:speed", 1, 45 * 20)));
            rows.add(PotionsPanel.Row.sample("Strength", 0, 30 * 20,
                    platform.previewEffect("minecraft:strength", 0, 30 * 20)));
        }
        potionsPanel.draw(canvas, rows, now, editing);
        return true;
    }

    private boolean drawArmor(HudCanvas canvas, Platform platform, PlayerView player, boolean editing) {
        List<ItemView> items = new ArrayList<ItemView>();
        if (player != null) {
            items.addAll(player.armor());
            if (armorHeldItems.isOn()) {
                items.add(player.mainHand());
                items.add(player.offHand());
            }
        }
        boolean empty = true;
        for (ItemView item : items) {
            empty &= item == null;
        }
        if (empty && editing) {
            items.clear();
            for (String id : PREVIEW_ARMOR) {
                items.add(platform.previewItem(id));
            }
        }
        if (!armorEmptySlots.isOn()) {
            items.removeAll(Collections.<ItemView>singleton(null));
        }
        if (armorReverse.isOn()) {
            Collections.reverse(items);
        }
        boolean low = player != null && player.health() > 0
                && player.health() + Math.max(0, player.absorption()) - lowHealthHearts.get() * 2 <= 0;
        ArmorPanel.Warning warning = !lowHealthWarning.isOn() ? ArmorPanel.Warning.OFF
                : editing ? ArmorPanel.Warning.STEADY : low ? ArmorPanel.Warning.PULSING : ArmorPanel.Warning.HIDDEN;
        if (empty && !editing && warning != ArmorPanel.Warning.PULSING) {
            return false;
        }
        ArmorPanel.draw(canvas, items, new ArmorPanel.Look(armorLayout.is("Vertical"), armorSpacing.intValue(),
                ArmorPanel.Durability.byLabel(armorDurability.get()), armorBars.isOn(), armorBackground.isOn()),
                warning);
        return true;
    }

    /** The 27 slots above the hotbar; the editor fills the first empty ones with samples. */
    private List<ItemView> inventorySlots(Platform platform, PlayerView player, boolean editing) {
        List<ItemView> slots = new ArrayList<ItemView>(Collections.<ItemView>nCopies(27, null));
        if (player != null) {
            List<ItemView> all = player.inventory();
            for (int i = 0; i < slots.size(); i++) {
                slots.set(i, all.get(9 + i));
            }
        }
        if (editing) {
            for (int i = 0; i < PREVIEW_INVENTORY.size(); i++) {
                if (slots.get(i) == null) {
                    slots.set(i, platform.previewItem(PREVIEW_INVENTORY.get(i)));
                }
            }
        }
        return slots;
    }

    private boolean drawCooldowns(HudCanvas canvas, Platform platform, PlayerView player, boolean editing) {
        List<CooldownsPanel.Row> rows = new ArrayList<CooldownsPanel.Row>();
        if (player != null) {
            List<ItemView> items = new ArrayList<ItemView>(player.inventory());
            items.addAll(player.armor());
            items.add(player.offHand());
            rows = CooldownsPanel.rows(items, cooldownItems.is("Combat"));
        }
        if (rows.isEmpty()) {
            if (!editing) {
                return false;
            }
            rows.add(CooldownsPanel.sample(platform.previewItem("minecraft:ender_pearl"), 0.6f));
        }
        CooldownsPanel.draw(canvas, rows);
        return true;
    }

    private static Set<GameKey> keysDown(PlayerView player) {
        Set<GameKey> down = EnumSet.noneOf(GameKey.class);
        for (GameKey key : GameKey.values()) {
            if (player.isKeyDown(key)) {
                down.add(key);
            }
        }
        return down;
    }
}
