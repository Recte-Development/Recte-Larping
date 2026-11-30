package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.Argb;
import cc.recte.module.impl.cosmetic.HatMesh;
import cc.recte.module.impl.cosmetic.HatsFrame;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.NumberSetting;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/**
 * Hats on the head: a cone, a crown, a halo and a sculpted Shakespeare bust, worn in any combination. Versions draw
 * them from a player render layer, for you in third person and, as a local preview, on other players near you.
 */
public final class Hats extends Module {
    /** In the recte namespace. */
    public static final String SHAKESPEARE_TEXTURE = "cosmetics/hats/shakespeare.png";
    private static final String SHAKESPEARE_MESH = "/assets/recte/cosmetics/hats/shakespeare.bin";
    private static final double PREVIEW_RANGE_SQUARED = 48 * 48;
    private static final Logger LOGGER = LogManager.getLogger(Hats.class);

    private final BooleanSetting cone = add(new BooleanSetting("Cone", "Wear the cone hat", true));
    private final BooleanSetting crown = add(new BooleanSetting("Crown", "Wear the crown", false));
    private final BooleanSetting halo = add(new BooleanSetting("Halo", "Wear the halo", false));
    private final NumberSetting accessoryOpacity = add(new NumberSetting("Accessory Opacity",
            "Crown or halo transparency", 1.0, 0.1, 1.0, 0.05));
    private final BooleanSetting self = add(new BooleanSetting("Self", "Show your hat in third person", true));
    private final BooleanSetting otherPlayers = add(new BooleanSetting("Other Players",
            "Local preview on nearby players; never advertises their hats", false));
    private final ColorSetting topColor = add(new ColorSetting("Top Color", "Cone tip color", 0xFFCBA9FF));
    private final ColorSetting rimColor = add(new ColorSetting("Rim Color", "Brim color", 0xFF7855BC));
    private final NumberSetting coneRadius = add(new NumberSetting("Cone Radius", "Brim radius in blocks",
            0.6, 0.25, 1.0, 0.05));
    private final NumberSetting coneHeight = add(new NumberSetting("Cone Height", "Cone height in blocks",
            0.3, 0.1, 0.7, 0.05));
    private final NumberSetting coneOffset = add(new NumberSetting("Cone Offset", "Height above the head",
            0.04, 0.0, 0.5, 0.01));
    private final NumberSetting coneOpacity = add(new NumberSetting("Opacity", "Cone transparency",
            0.65, 0.1, 1.0, 0.05));
    private final BooleanSetting outline = add(new BooleanSetting("Outline", "Fine outline on the cone brim", true));
    private final BooleanSetting shakespeare = add(new BooleanSetting("Shakespeare",
            "Wear a sculpted Shakespeare bust", false));
    private final NumberSetting crownSize = add(new NumberSetting("Crown Size", "Crown scale", 1.0, 0.6, 1.4, 0.05));
    private final NumberSetting haloSize = add(new NumberSetting("Halo Size", "Halo scale", 1.0, 0.6, 1.4, 0.05));
    private final NumberSetting shakespeareSize = add(new NumberSetting("Shakespeare Size", "Shakespeare scale",
            1.0, 0.6, 1.4, 0.05));

    private HatMesh shakespeareMesh;
    private boolean shakespeareMissing;
    private long ticks;

    public Hats() {
        super("Hats", "Wear any combination of hats, from crowns to a Shakespeare bust", Category.COSMETICS);
        addSearchAliases("China Hat");
        accessoryOpacity.visibleWhen(() -> crown.isOn() || halo.isOn());
        topColor.visibleWhen(cone::isOn);
        rimColor.visibleWhen(cone::isOn);
        coneRadius.visibleWhen(cone::isOn);
        coneHeight.visibleWhen(cone::isOn);
        coneOffset.visibleWhen(cone::isOn);
        coneOpacity.visibleWhen(cone::isOn);
        outline.visibleWhen(cone::isOn);
        crownSize.visibleWhen(crown::isOn);
        haloSize.visibleWhen(halo::isOn);
        shakespeareSize.visibleWhen(shakespeare::isOn);
    }

    @Override
    public void onTick() {
        ticks++;
    }

    /** Whether a player gets hats, before the version's own checks (alive, visible, not spectating or lying down). */
    public boolean wears(boolean isSelf, double distanceSquaredToYou) {
        if (!isEnabled() || !(cone.isOn() || crown.isOn() || halo.isOn() || shakespeare.isOn())) {
            return false;
        }
        return isSelf ? self.isOn() : otherPlayers.isOn() && distanceSquaredToYou <= PREVIEW_RANGE_SQUARED;
    }

    /** The hats for one frame; light is the world light at the wearer's eyes, 0..15. */
    public HatsFrame frame(float partialTicks, int light) {
        HatsFrame.ConeSettings coneSettings = null;
        if (cone.isOn()) {
            int alpha = (int) (coneOpacity.get() * 255);
            coneSettings = new HatsFrame.ConeSettings(coneRadius.floatValue(), coneHeight.floatValue(),
                    coneOffset.floatValue(), Argb.withAlpha(topColor.argb(), alpha),
                    Argb.withAlpha(rimColor.argb(), alpha), outline.isOn());
        }
        HatMesh bust = shakespeare.isOn() ? shakespeareMesh() : null;
        return new HatsFrame(coneSettings, crown.isOn() ? crownSize.floatValue() : 0,
                halo.isOn() ? haloSize.floatValue() : 0, accessoryOpacity.floatValue(), bust,
                shakespeareSize.floatValue(), (ticks + partialTicks) * 0.05f, Math.max(0, Math.min(15, light)) / 15f);
    }

    /** Loaded on first use; a mesh that fails to load stays hidden until restart. */
    private HatMesh shakespeareMesh() {
        if (shakespeareMesh == null && !shakespeareMissing) {
            try {
                shakespeareMesh = HatMesh.load(SHAKESPEARE_MESH);
            } catch (IOException e) {
                shakespeareMissing = true;
                LOGGER.warn("Shakespeare mesh unavailable; hidden until restart", e);
            }
        }
        return shakespeareMesh;
    }
}
