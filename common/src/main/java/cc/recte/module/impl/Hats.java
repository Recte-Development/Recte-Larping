package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.Argb;
import cc.recte.module.impl.cosmetic.HatMesh;
import cc.recte.module.impl.cosmetic.HatsFrame;
import cc.recte.module.impl.cosmetic.HeadbandTails;
import cc.recte.module.impl.cosmetic.HornFire;
import cc.recte.module.impl.cosmetic.HornStyle;
import cc.recte.module.impl.cosmetic.ImportedFile;
import cc.recte.module.impl.cosmetic.MeshHat;
import cc.recte.module.impl.cosmetic.PetMeshes;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.theme.Theme;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hats on the head, worn in any combination: a cone, a kippah, a crown set with coins, a halo, horns burning with
 * fire, a Dominus hood, headbands whose tails swing, a Shakespeare bust and Roblox catalog hats. Versions draw them
 * from a player render layer, for you in third person and, as a local preview, on other players near you. The hood,
 * the horns and the Roblox hats are read from the user's imports.
 */
public final class Hats extends Module {
    private static final double PREVIEW_RANGE_SQUARED = 48 * 48;
    private static final Logger LOGGER = LogManager.getLogger(Hats.class);
    private static final String NOT_IMPORTED = " (not imported)";
    /** How long a wearer's fire and tails survive unseen before they are dropped, in ticks. */
    private static final int WEARER_TIMEOUT = 100;

    private final BooleanSetting cone = add(new BooleanSetting("Cone", "Wear the cone hat", true));
    private final BooleanSetting kippah = add(new BooleanSetting("Kippah", "Wear the kippah", false));
    private final BooleanSetting crown = add(new BooleanSetting("Crown", "Wear the crown", false));
    private final BooleanSetting halo = add(new BooleanSetting("Halo", "Wear the halo", false));
    private final Map<HornStyle, BooleanSetting> horns = new EnumMap<HornStyle, BooleanSetting>(HornStyle.class);
    private final BooleanSetting dominus;
    private final ColorSetting kippahColor;
    private final ColorSetting starColor;
    private final NumberSetting kippahSize;
    private final NumberSetting kippahHeight;
    private final NumberSetting kippahOffset;
    private final NumberSetting kippahOpacity;
    private final NumberSetting accessoryOpacity;
    private final BooleanSetting self;
    private final BooleanSetting otherPlayers;
    private final BooleanSetting coneTheme;
    private final ColorSetting topColor;
    private final ColorSetting rimColor;
    private final NumberSetting coneRadius;
    private final NumberSetting coneHeight;
    private final NumberSetting coneOffset;
    private final NumberSetting coneOpacity;
    private final BooleanSetting outline;
    private final Map<HornStyle, ColorSetting[]> hornColors = new EnumMap<HornStyle, ColorSetting[]>(HornStyle.class);
    private final BooleanSetting hornTheme;
    private final BooleanSetting fireTheme;
    private final NumberSetting fireSize;
    private final NumberSetting fireHeat;
    private final ColorSetting dominusColor;
    private final Map<MeshHat, BooleanSetting> meshHats = new EnumMap<MeshHat, BooleanSetting>(MeshHat.class);
    private final BooleanSetting headband;
    private final BooleanSetting headbandTheme;
    private final ColorSetting headbandColor;
    private final BooleanSetting headbandEmblem;
    private final ColorSetting emblemColor;
    private final NumberSetting tailLength;
    private final BooleanSetting ninjaHeadband;
    private final ColorSetting ninjaClothColor;
    private final ColorSetting plateColor;
    private final BooleanSetting flameHeadband;
    private final ColorSetting flameClothColor;
    private final ColorSetting flameColor;
    private final ColorSetting flameTipColor;
    private final BooleanSetting rainbowHeadband;
    private final BooleanSetting rainbowShift;
    private final Map<String, NumberSetting> sizes = new LinkedHashMap<String, NumberSetting>();

    private final ImportedFile hornsMesh = new ImportedFile(HornStyle.MESH_PATH);
    private final ImportedFile hornsTexture = new ImportedFile(HornStyle.TEXTURE_PATH);
    private final ImportedFile fireTexture = new ImportedFile(HornStyle.FIRE_TEXTURE_PATH);
    private final ImportedFile hoodMesh = new ImportedFile("models/hats/dominus.bin");
    private final ImportedFile hoodTexture = new ImportedFile("models/hats/dominus.png");
    private final Map<String, ImportedFile> imported = new HashMap<String, ImportedFile>();
    private final Map<String, HatMesh> meshes = new HashMap<String, HatMesh>();
    private final Map<String, String> failures = new LinkedHashMap<String, String>();
    private final Map<Integer, Wearer> wearers = new HashMap<Integer, Wearer>();
    private long ticks;

    public Hats() {
        super("Hats", "Wear any combination of hats, from headbands and crowns to a Shakespeare bust",
                Category.COSMETICS);
        addSearchAliases("China Hat");
        horns.put(HornStyle.FIERY, add(new BooleanSetting(HornStyle.FIERY.toggle(),
                HornStyle.FIERY.description(), false)));
        horns.get(HornStyle.FIERY).displayAs(HornStyle.FIERY.shown());
        dominus = add(new BooleanSetting("Dominus", "Wear the Dominus hood", false));
        kippahColor = add(new ColorSetting("Kippah Color", "Skullcap fabric color", 0xFF172B50));
        starColor = add(new ColorSetting("Star Color", "Star of David embroidery", 0xFFFFE2A3));
        kippahSize = add(new NumberSetting("Kippah Size", "Skullcap radius in blocks", 0.22, 0.15, 0.30, 0.01));
        kippahHeight = add(new NumberSetting("Kippah Height", "Rounded dome height in blocks", 0.08, 0.03, 0.14,
                0.01));
        kippahOffset = add(new NumberSetting("Kippah Offset", "Clearance above the head in blocks", 0.005, 0, 0.1,
                0.005));
        kippahOpacity = add(new NumberSetting("Kippah Opacity", "Kippah fabric transparency", 1.0, 0.1, 1.0, 0.05));
        accessoryOpacity = add(new NumberSetting("Accessory Opacity", "Crown or halo transparency", 1.0, 0.1, 1.0,
                0.05));
        self = add(new BooleanSetting("Self", "Show your hat in third person", true));
        otherPlayers = add(new BooleanSetting("Other Players",
                "Local preview on nearby players; never advertises their hats", false));
        coneTheme = add(new BooleanSetting("Theme Colors", "Use the current theme gradient", true));
        coneTheme.displayAs("Cone Theme");
        topColor = add(new ColorSetting("Top Color", "Cone tip color", 0xFFCBA9FF));
        rimColor = add(new ColorSetting("Rim Color", "Brim color", 0xFF7855BC));
        coneRadius = add(new NumberSetting("Cone Radius", "Brim radius in blocks", 0.6, 0.25, 1.0, 0.05));
        coneHeight = add(new NumberSetting("Cone Height", "Cone height in blocks", 0.3, 0.1, 0.7, 0.05));
        coneOffset = add(new NumberSetting("Cone Offset", "Height above the head", 0.04, 0.0, 0.5, 0.01));
        coneOpacity = add(new NumberSetting("Opacity", "Cone transparency", 0.65, 0.1, 1.0, 0.05));
        outline = add(new BooleanSetting("Outline", "Fine outline on the cone brim and kippah hem", true));
        ColorSetting fieryHorn = add(new ColorSetting("Horn Color", "Horn and thorn color",
                HornStyle.FIERY.hornColor()));
        hornTheme = add(new BooleanSetting("Horn Theme", "Horns use the theme's second color", false));
        ColorSetting fieryFire = add(new ColorSetting("Fire Color", "Outer flames and the horn tips",
                HornStyle.FIERY.fireColor()));
        ColorSetting fieryCore = add(new ColorSetting("Fire Core Color",
                "Bright inner flames and the hottest tip points", HornStyle.FIERY.coreColor()));
        hornColors.put(HornStyle.FIERY, new ColorSetting[] {fieryHorn, fieryFire, fieryCore});
        fireTheme = add(new BooleanSetting("Fire Theme", "Fire uses the theme accent", false));
        fireSize = add(new NumberSetting("Fire Size", "Width and height of the fire between the horns", 1.0, 0.5,
                2.0, 0.05));
        fireHeat = add(new NumberSetting("Fire Heat", "How fast and high the flames rise", 1.0, 0.5, 2.0, 0.05));
        dominusColor = add(new ColorSetting("Dominus Color",
                "Tints the hood and wings; white keeps the original shading", 0xFFFFFFFF));
        for (MeshHat hat : new MeshHat[] {MeshHat.BLACK_VALKYRIE, MeshHat.BLUE_VALKYRIE, MeshHat.EMERALD_VALKYRIE,
                MeshHat.BLACK_SPARKLE_FEDORA, MeshHat.PURPLE_SPARKLE_FEDORA}) {
            addMeshHat(hat);
        }
        headband = add(new BooleanSetting("Headband", "Wear the karate headband", false));
        headband.displayAs("Karate Headband");
        headbandTheme = add(new BooleanSetting("Headband Theme", "The cloth uses the theme accent", false));
        headbandColor = add(new ColorSetting("Headband Color", "Cloth color", 0xFFF2EFE6));
        headbandEmblem = add(new BooleanSetting("Headband Emblem", "A sun on the forehead", true));
        headbandEmblem.displayAs("Emblem");
        emblemColor = add(new ColorSetting("Emblem Color", "Forehead sun color", 0xFFD2232A));
        tailLength = add(new NumberSetting("Tail Length", "Length of the headband's tails in blocks", 0.42, 0.2, 0.6,
                0.01));
        ninjaHeadband = add(new BooleanSetting("Ninja Headband", "Wear the ninja headband", false));
        ninjaClothColor = add(new ColorSetting("Ninja Cloth Color", "Cloth color", 0xFF1C1E26));
        ninjaClothColor.displayAs("Cloth Color");
        plateColor = add(new ColorSetting("Plate Color", "Forehead plate color", 0xFFB8BEC6));
        flameHeadband = add(new BooleanSetting("Flame Headband", "Wear the flame headband", false));
        flameClothColor = add(new ColorSetting("Flame Cloth Color", "Cloth color", 0xFF161616));
        flameClothColor.displayAs("Cloth Color");
        flameColor = add(new ColorSetting("Flame Color", "Outer flame color", 0xFFFF4A12));
        flameTipColor = add(new ColorSetting("Flame Tip Color", "Hot inner flames", 0xFFFFD23C));
        rainbowHeadband = add(new BooleanSetting("Rainbow Headband", "Wear the rainbow headband", false));
        rainbowShift = add(new BooleanSetting("Rainbow Shift", "The stripes slowly cycle through the colors", false));
        addMeshHat(MeshHat.VOID_STAR);
        addMeshHat(MeshHat.SHAKESPEARE);
        for (HornStyle style : new HornStyle[] {HornStyle.POISONED, HornStyle.FROZEN}) {
            String prefix = style == HornStyle.POISONED ? "Poisoned " : "Frozen ";
            horns.put(style, add(new BooleanSetting(style.toggle(), style.description(), false)));
            ColorSetting horn = add(new ColorSetting(prefix + "Horn Color", "Horn and thorn color",
                    style.hornColor()));
            ColorSetting fire = add(new ColorSetting(prefix + "Fire Color", "Outer flames and the horn tips",
                    style.fireColor()));
            ColorSetting core = add(new ColorSetting(prefix + "Fire Core Color",
                    "Bright inner flames and the hottest tip points", style.coreColor()));
            horn.displayAs("Horn Color");
            fire.displayAs("Fire Color");
            core.displayAs("Fire Core Color");
            hornColors.put(style, new ColorSetting[] {horn, fire, core});
            BooleanSetting toggle = horns.get(style);
            horn.visibleWhen(toggle::isOn);
            fire.visibleWhen(toggle::isOn);
            core.visibleWhen(toggle::isOn);
        }
        for (MeshHat hat : MeshHat.values()) {
            if (hat.isHooded()) {
                addMeshHat(hat);
            }
        }
        addSize("Crown", "Crown", crown);
        addSize("Halo", "Halo", halo);
        for (HornStyle style : HornStyle.values()) {
            addSize(style.toggle(), style.shown(), horns.get(style));
        }
        addSize("Dominus", "Dominus", dominus);
        for (MeshHat hat : MeshHat.values()) {
            addSize(hat.label(), hat.label(), meshHats.get(hat));
        }

        BooleanSetting fiery = horns.get(HornStyle.FIERY);
        kippahColor.visibleWhen(kippah::isOn);
        starColor.visibleWhen(kippah::isOn);
        kippahSize.visibleWhen(kippah::isOn);
        kippahHeight.visibleWhen(kippah::isOn);
        kippahOffset.visibleWhen(kippah::isOn);
        kippahOpacity.visibleWhen(kippah::isOn);
        accessoryOpacity.visibleWhen(() -> crown.isOn() || halo.isOn());
        coneTheme.visibleWhen(cone::isOn);
        topColor.visibleWhen(() -> cone.isOn() && !coneTheme.isOn());
        rimColor.visibleWhen(() -> cone.isOn() && !coneTheme.isOn());
        coneRadius.visibleWhen(cone::isOn);
        coneHeight.visibleWhen(cone::isOn);
        coneOffset.visibleWhen(cone::isOn);
        coneOpacity.visibleWhen(cone::isOn);
        outline.visibleWhen(() -> cone.isOn() || kippah.isOn());
        fieryHorn.visibleWhen(() -> fiery.isOn() && !hornTheme.isOn());
        hornTheme.visibleWhen(fiery::isOn);
        fieryFire.visibleWhen(() -> fiery.isOn() && !fireTheme.isOn());
        fieryCore.visibleWhen(() -> fiery.isOn() && !fireTheme.isOn());
        fireTheme.visibleWhen(fiery::isOn);
        fireSize.visibleWhen(() -> hornStyle() != null);
        fireHeat.visibleWhen(() -> hornStyle() != null);
        dominusColor.visibleWhen(dominus::isOn);
        headbandTheme.visibleWhen(headband::isOn);
        headbandColor.visibleWhen(() -> headband.isOn() && !headbandTheme.isOn());
        headbandEmblem.visibleWhen(headband::isOn);
        emblemColor.visibleWhen(() -> headband.isOn() && headbandEmblem.isOn());
        tailLength.visibleWhen(() -> headband.isOn() || ninjaHeadband.isOn() || flameHeadband.isOn()
                || rainbowHeadband.isOn());
        ninjaClothColor.visibleWhen(ninjaHeadband::isOn);
        plateColor.visibleWhen(ninjaHeadband::isOn);
        flameClothColor.visibleWhen(flameHeadband::isOn);
        flameColor.visibleWhen(flameHeadband::isOn);
        flameTipColor.visibleWhen(flameHeadband::isOn);
        rainbowShift.visibleWhen(rainbowHeadband::isOn);
        exclusive(horns.get(HornStyle.FIERY), horns.get(HornStyle.POISONED), horns.get(HornStyle.FROZEN));
        exclusive(headband, ninjaHeadband, flameHeadband, rainbowHeadband);
    }

    private void addMeshHat(MeshHat hat) {
        meshHats.put(hat, add(new BooleanSetting(hat.label(), hat.description(), false)));
        if (!hat.isShipped()) {
            imported(hat.meshPath());
            imported(hat.texturePath());
        }
    }

    private void addSize(String key, String shown, BooleanSetting toggle) {
        NumberSetting size = add(new NumberSetting(key + " Size", shown + " scale", 1.0, 0.6, 1.4, 0.05));
        size.displayAs("Size");
        size.visibleWhen(toggle::isOn);
        sizes.put(key, size);
    }

    private ImportedFile imported(String path) {
        ImportedFile file = imported.get(path);
        if (file == null) {
            file = new ImportedFile(path);
            imported.put(path, file);
        }
        return file;
    }

    /** Turning one of these on turns the others off. */
    private static void exclusive(BooleanSetting... toggles) {
        for (BooleanSetting toggle : toggles) {
            toggle.onChange(() -> {
                if (toggle.isOn()) {
                    for (BooleanSetting other : toggles) {
                        if (other != toggle && other.isOn()) {
                            other.set(false);
                        }
                    }
                }
            });
        }
    }

    @Override
    protected void onDisable() {
        wearers.clear();
    }

    /** Every hat's on/off setting, in the order the click GUI's catalogue lists them. */
    public List<BooleanSetting> hatToggles() {
        List<BooleanSetting> toggles = new ArrayList<BooleanSetting>(Arrays.asList(cone, kippah, crown, halo));
        toggles.addAll(horns.values());
        toggles.add(dominus);
        toggles.addAll(meshHats.values());
        toggles.addAll(Arrays.asList(headband, ninjaHeadband, flameHeadband, rainbowHeadband));
        return toggles;
    }

    @Override
    public void onTick() {
        ticks++;
        for (Iterator<Wearer> it = wearers.values().iterator(); it.hasNext(); ) {
            if (ticks - it.next().seenAt > WEARER_TIMEOUT) {
                it.remove();
            }
        }
        if (ticks % 20 == 0) {
            refreshImportLabels();
        }
    }

    /** Marks imported hats whose files are missing, so the settings say why they do not show. */
    private void refreshImportLabels() {
        for (Map.Entry<HornStyle, BooleanSetting> entry : horns.entrySet()) {
            label(entry.getValue(), entry.getKey().shown(), hornsMesh.isPresent() && hornsTexture.isPresent());
        }
        label(dominus, "Dominus", hoodMesh.isPresent() && hoodTexture.isPresent());
        for (Map.Entry<MeshHat, BooleanSetting> entry : meshHats.entrySet()) {
            MeshHat hat = entry.getKey();
            if (!hat.isShipped()) {
                label(entry.getValue(), hat.label(),
                        imported(hat.meshPath()).isPresent() && imported(hat.texturePath()).isPresent());
            }
        }
    }

    private static void label(Setting<?> toggle, String shown, boolean present) {
        toggle.displayAs(present ? shown : shown + NOT_IMPORTED);
    }

    @Override
    public String status() {
        refreshImportLabels();
        List<String> missing = new ArrayList<String>();
        HornStyle style = hornStyle();
        if (style != null) {
            missingFiles(missing, style.shown(), hornsMesh, hornsTexture, fireTexture);
        }
        if (dominus.isOn()) {
            missingFiles(missing, "the Dominus hood", hoodMesh, hoodTexture);
        }
        for (Map.Entry<MeshHat, BooleanSetting> entry : meshHats.entrySet()) {
            MeshHat hat = entry.getKey();
            if (entry.getValue().isOn() && !hat.isShipped()) {
                missingFiles(missing, hat.label(), imported(hat.meshPath()), imported(hat.texturePath()));
            }
        }
        if (!missing.isEmpty()) {
            return missing.size() == 1 ? missing.get(0) : missing.get(0) + " (and " + (missing.size() - 1) + " more)";
        }
        if (!failures.isEmpty()) {
            Map.Entry<String, String> first = failures.entrySet().iterator().next();
            return "Could not read " + first.getKey() + ": " + first.getValue();
        }
        return "";
    }

    private static void missingFiles(List<String> missing, String hat, ImportedFile... files) {
        List<String> absent = new ArrayList<String>();
        for (ImportedFile file : files) {
            if (!file.isPresent()) {
                absent.add(file.location());
            }
        }
        if (!absent.isEmpty()) {
            missing.add("Import " + String.join(" and ", absent) + " to wear " + hat);
        }
    }

    /** Whether a player gets hats, before the version's own checks (alive, visible, not spectating or lying down). */
    public boolean wears(boolean isSelf, double distanceSquaredToYou) {
        if (!isEnabled() || !wearsAnything()) {
            return false;
        }
        return isSelf ? self.isOn() : otherPlayers.isOn() && distanceSquaredToYou <= PREVIEW_RANGE_SQUARED;
    }

    private boolean wearsAnything() {
        if (cone.isOn() || kippah.isOn() || crown.isOn() || halo.isOn() || dominus.isOn() || hornStyle() != null
                || headbandOn()) {
            return true;
        }
        for (BooleanSetting toggle : meshHats.values()) {
            if (toggle.isOn()) {
                return true;
            }
        }
        return false;
    }

    private boolean headbandOn() {
        return headband.isOn() || ninjaHeadband.isOn() || flameHeadband.isOn() || rainbowHeadband.isOn();
    }

    /** Whether a hat a player wears covers the head, which the version then does not draw. */
    public boolean hidesHead(boolean isSelf, double distanceSquaredToYou) {
        if (!wears(isSelf, distanceSquaredToYou)) {
            return false;
        }
        if (dominus.isOn() && mesh(hoodMesh, false) != null && hoodTexture.isPresent()) {
            return true;
        }
        for (Map.Entry<MeshHat, BooleanSetting> entry : meshHats.entrySet()) {
            MeshHat hat = entry.getKey();
            if (hat.isHooded() && entry.getValue().isOn() && meshOf(hat) != null
                    && imported(hat.texturePath()).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** The first horn style turned on, or null. */
    public HornStyle hornStyle() {
        for (Map.Entry<HornStyle, BooleanSetting> entry : horns.entrySet()) {
            if (entry.getValue().isOn()) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * The hats for one frame; light is the world light at the wearer's eyes, 0..15. The wearer's id keys the state
     * that lives between frames: the horns' fire and the headband's tails.
     */
    public HatsFrame frame(float partialTicks, int light, int wearerId) {
        float seconds = (ticks + partialTicks) * 0.05f;
        HatsFrame frame = new HatsFrame(seconds, Math.max(0, Math.min(15, light)) / 15f);
        if (cone.isOn()) {
            int alpha = (int) (coneOpacity.get() * 255);
            int top = coneTheme.isOn() ? Theme.ACCENT : topColor.argb();
            int rim = coneTheme.isOn() ? Theme.ACCENT_SECONDARY : rimColor.argb();
            frame.cone(new HatsFrame.ConeSettings(coneRadius.floatValue(), coneHeight.floatValue(),
                    coneOffset.floatValue(), Argb.withAlpha(top, alpha), Argb.withAlpha(rim, alpha), outline.isOn()));
        }
        frame.accessoryOpacity(accessoryOpacity.floatValue());
        if (crown.isOn()) {
            frame.crown(size("Crown"), PetMeshes.coin() != null);
        }
        if (halo.isOn()) {
            frame.halo(size("Halo"));
        }
        if (kippah.isOn()) {
            int alpha = (int) (kippahOpacity.get() * 255);
            frame.kippah(kippahSize.floatValue(), kippahHeight.floatValue(), kippahOffset.floatValue(),
                    Argb.withAlpha(kippahColor.argb(), alpha), Argb.withAlpha(starColor.argb(), alpha),
                    outline.isOn());
        }
        HornStyle style = hornStyle();
        HatMesh hornMesh = style != null && hornsTexture.isPresent() ? mesh(hornsMesh, true) : null;
        if (hornMesh != null) {
            int[] colors = hornColors(style);
            float size = size(style.toggle());
            frame.textured(HatsFrame.Textured.horns(hornMesh, size, style, colors[0], colors[1], colors[2]));
            frame.textured(HatsFrame.Textured.hornGlow(hornMesh, size, style, colors[0], colors[1], colors[2]));
        }
        HatMesh hood = dominus.isOn() && hoodTexture.isPresent() ? mesh(hoodMesh, false) : null;
        if (hood != null) {
            frame.textured(HatsFrame.Textured.hood(hood, size("Dominus"), dominusColor.argb() | 0xFF000000));
        }
        for (Map.Entry<MeshHat, BooleanSetting> entry : meshHats.entrySet()) {
            MeshHat hat = entry.getKey();
            if (!entry.getValue().isOn() || !hat.isShipped() && !imported(hat.texturePath()).isPresent()) {
                continue;
            }
            HatMesh mesh = meshOf(hat);
            if (mesh != null) {
                frame.textured(HatsFrame.Textured.mesh(hat, mesh, size(hat.label())));
            }
        }
        if (headbandOn()) {
            HeadbandTails tails = wearer(wearerId).tails;
            if (headband.isOn()) {
                frame.headband(HatsFrame.Headband.karate(headbandTheme.isOn() ? Theme.ACCENT : headbandColor.argb(),
                        emblemColor.argb(), headbandEmblem.isOn(), tails));
            } else if (ninjaHeadband.isOn()) {
                frame.headband(HatsFrame.Headband.ninja(ninjaClothColor.argb(), plateColor.argb(), tails));
            } else if (flameHeadband.isOn()) {
                frame.headband(HatsFrame.Headband.flame(flameClothColor.argb(), flameColor.argb(),
                        flameTipColor.argb(), tails));
            } else {
                frame.headband(HatsFrame.Headband.rainbow(rainbowShift.isOn(), tails));
            }
        }
        return frame;
    }

    /** Horn, fire and core colors of a style, with the Fiery style's theme options applied. */
    public int[] hornColors(HornStyle style) {
        ColorSetting[] colors = hornColors.get(style);
        if (style != HornStyle.FIERY) {
            return new int[] {colors[0].argb(), colors[1].argb(), colors[2].argb()};
        }
        int fire = fireTheme.isOn() ? Theme.ACCENT : colors[1].argb();
        int core = fireTheme.isOn() ? Argb.mix(Theme.ACCENT, 0xFFFFFFFF, 0.45f) : colors[2].argb();
        return new int[] {hornTheme.isOn() ? Theme.ACCENT_SECONDARY : colors[0].argb(), fire, core};
    }

    /** The horn style's size, which places the fire. */
    public float hornSize(HornStyle style) {
        return size(style.toggle());
    }

    public float fireSize() {
        return fireSize.floatValue();
    }

    public float fireHeat() {
        return fireHeat.floatValue();
    }

    /** The mean depth of the horns, where the fire burns, or NaN when they are not loaded. */
    public float hornsCenterZ() {
        HatMesh mesh = meshes.get(HornStyle.MESH_PATH);
        return mesh == null ? Float.NaN : mesh.centerZ();
    }

    public float tailLength() {
        return tailLength.floatValue();
    }

    /** The fire between this wearer's horns. */
    public HornFire fire(int wearerId) {
        return wearer(wearerId).fire;
    }

    public HeadbandTails tails(int wearerId) {
        return wearer(wearerId).tails;
    }

    /** The imported fire texture, for the version to load. */
    public ImportedFile fireTexture() {
        return fireTexture;
    }

    /** A version that could not decode an imported texture says so here, for the status line. */
    public void textureFailed(String path, String reason) {
        failures.put("config/recte/imported/" + path, reason);
    }

    /** The imported file at a path, for the version to load a part's texture from. */
    public ImportedFile importedFile(String path) {
        return imported(path);
    }

    /** Game seconds, for the fire and the tails. */
    public double seconds(float partialTicks) {
        return (ticks + partialTicks) * 0.05;
    }

    private Wearer wearer(int id) {
        Wearer wearer = wearers.get(id);
        if (wearer == null) {
            wearer = new Wearer(id);
            wearers.put(id, wearer);
        }
        wearer.seenAt = ticks;
        return wearer;
    }

    private float size(String key) {
        return sizes.get(key).floatValue();
    }

    private HatMesh meshOf(MeshHat hat) {
        if (hat.isShipped()) {
            HatMesh mesh = meshes.get(hat.meshPath());
            if (mesh == null && !failures.containsKey(hat.meshPath())) {
                try {
                    mesh = HatMesh.load(MeshHat.SHAKESPEARE_MESH);
                    meshes.put(hat.meshPath(), mesh);
                } catch (IOException e) {
                    failures.put(hat.meshPath(), e.getMessage());
                    LOGGER.warn("Shakespeare mesh unavailable; hidden until restart", e);
                }
            }
            return mesh;
        }
        return mesh(imported(hat.meshPath()), false);
    }

    /** Loads an imported mesh once it is present; one that fails to load stays hidden until restart. */
    private HatMesh mesh(ImportedFile file, boolean requireGlow) {
        String key = pathOf(file);
        HatMesh mesh = meshes.get(key);
        if (mesh != null || failures.containsKey(file.location()) || !file.isPresent()) {
            return mesh;
        }
        try {
            mesh = HatMesh.parse(file.read(), requireGlow);
            meshes.put(key, mesh);
            LOGGER.info("Loaded {}: {} triangles, {} vertices", file.location(), mesh.triangleCount(),
                    mesh.vertexCount());
        } catch (IOException e) {
            failures.put(file.location(), e.getMessage());
            LOGGER.warn("Could not read {}; hidden until restart", file.location(), e);
        }
        return mesh;
    }

    private String pathOf(ImportedFile file) {
        return file.location().substring("config/recte/imported/".length());
    }

    private static final class Wearer {
        final HornFire fire;
        final HeadbandTails tails = new HeadbandTails();
        long seenAt;

        Wearer(int id) {
            fire = new HornFire(id);
        }
    }
}
