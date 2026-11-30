package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.chams.CometOrbit;
import cc.recte.module.impl.chams.CometRibbon;
import cc.recte.module.impl.chams.CometSprites;
import cc.recte.module.impl.chams.ScreenShader;
import cc.recte.module.impl.chams.SelfMaterial;
import cc.recte.module.impl.chams.SpriteQuads;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.Arrays;
import java.util.List;

/**
 * Restyles the local player as drawn in the world. A material shader gives the body its look (Rainbow Outline,
 * Hologram, Liquid Glass and the chams styles), a screen-space line follows the silhouette, a glow can be added to
 * the body, and the Comets style sends three comets around the player. Versions draw the body, and the armor, cape
 * and held items the settings name, with {@link #material()} and {@link #materialParameters}; the outline with
 * {@link ScreenShader#SELF_HALO}, Liquid Glass's refraction with {@link ScreenShader#SELF_REFRACTION}, the glow
 * with {@link ScreenShader#SELF_BLUR} and {@link ScreenShader#SELF_BLOOM}, and the comets from {@link #drawComets}.
 */
public final class SelfVisuals extends Module {
    private static final List<String> CHAMS_STYLES = Arrays.asList("Solid", "Glow", "Metallic", "Camo", "Marble",
            "Glitter", "Ghost");
    /** Squared distance in blocks: a move this far between frames is a teleport, which restarts the comets. */
    private static final double TELEPORT_DISTANCE_SQ = 64;
    /** The glass's sky color until a version reports the fog color. */
    private static final int DEFAULT_ENVIRONMENT = 0xFF8796AF;

    private static SelfVisuals instance;

    private final ModeSetting style = add(new ModeSetting("Style", "Player material", "Rainbow Outline",
            "Rainbow Outline", "Hologram", "Comets", "Outline", "Liquid Glass", "Solid", "Glow", "Metallic", "Camo",
            "Marble", "Glitter", "Ghost"));
    private final NumberSetting rainbowSpeed = add(new NumberSetting("Rainbow Speed", "Cycles per second",
            0.18, 0, 2, 0.01));
    private final ModeSetting direction = add(new ModeSetting("Direction", "Gradient flow", "Downward",
            "Downward", "Upward", "Horizontal", "Static"));
    private final NumberSetting gradientScale = add(new NumberSetting("Gradient Scale", "Rainbow cycles per block",
            0.5, 0.1, 2, 0.05));
    private final NumberSetting saturation = add(new NumberSetting("Saturation", "Rainbow saturation",
            0.62, 0, 1, 0.02));
    private final NumberSetting brightness = add(new NumberSetting("Brightness", "Rainbow brightness",
            0.95, 0.1, 1, 0.025));
    private final NumberSetting modelOpacity = add(new NumberSetting("Model Opacity", "Body opacity",
            1, 0.05, 1, 0.05));
    private final BooleanSetting outline = add(new BooleanSetting("Outline", "Screen-space silhouette outline", true));
    private final ColorSetting outlineColor = add(new ColorSetting("Outline Color", "Silhouette border", 0xFFFFFFFF));
    private final NumberSetting outlineThickness = add(new NumberSetting("Outline Thickness", "Screen pixels",
            1.5, 0.5, 5, 0.5));
    private final NumberSetting outlineOpacity = add(new NumberSetting("Outline Opacity", "Border opacity",
            0.7, 0, 1, 0.05));
    private final BooleanSetting outlineBloom = add(new BooleanSetting("Outline Bloom", "Soft halo outside border",
            false));
    private final BooleanSetting modelBloom = add(new BooleanSetting("Model Bloom", "Explicit body glow", false));
    private final BooleanSetting affectCape = add(new BooleanSetting("Affect Cape",
            "Apply Rainbow Outline to your Minecraft cape", false));
    private final NumberSetting cometSize = add(new NumberSetting("Comet Size", "Core radius in blocks",
            0.055, 0.025, 0.12, 0.005));
    private final NumberSetting orbitSpeed = add(new NumberSetting("Orbit Speed", "Orbits per second",
            0.32, 0.05, 1.2, 0.01));
    private final NumberSetting orbitRadius = add(new NumberSetting("Orbit Radius",
            "Blocks; kept outside the current body", 0.52, 0.3, 1, 0.01));
    private final NumberSetting trailLength = add(new NumberSetting("Trail Length",
            "Seconds of previous orbit positions", 0.24, 0.08, 0.6, 0.01));
    private final NumberSetting glowIntensity = add(new NumberSetting("Glow Intensity", "Halo and trail brightness",
            1, 0.2, 2, 0.05));
    private final BooleanSetting cometBloom = add(new BooleanSetting("Comet Bloom",
            "Submit comets to the shared bloom pass", true));
    private final BooleanSetting themeColors = add(new BooleanSetting("Theme Colors",
            "Use current theme accents for comets", true));
    private final ColorSetting cometColor = add(new ColorSetting("Comet Color", "Core and trail head", Theme.ACCENT));
    private final ColorSetting tailColor = add(new ColorSetting("Tail Color", "Faded trail end",
            Theme.ACCENT_SECONDARY));
    private final NumberSetting glassOpacity = add(new NumberSetting("Glass Opacity", "Liquid surface opacity",
            0.62, 0.1, 1, 0.02));
    private final NumberSetting refractionStrength = add(new NumberSetting("Refraction Strength",
            "Screen displacement in pixels", 3.5, 0, 12, 0.25));
    private final NumberSetting surfaceFlow = add(new NumberSetting("Surface Flow", "Fluid surface motion speed",
            0.65, 0, 2, 0.05));
    private final NumberSetting gloss = add(new NumberSetting("Gloss", "Broad soft reflections to tight highlights",
            0.78, 0, 1, 0.02));
    private final NumberSetting edgeHighlight = add(new NumberSetting("Edge Highlight",
            "Viewing-angle surface highlights", 0.8, 0, 1, 0.02));
    private final NumberSetting iridescence = add(new NumberSetting("Iridescence", "Mild viewing-angle interference",
            0.18, 0, 1, 0.02));
    private final BooleanSetting enhancedRefraction = add(new BooleanSetting("Enhanced Refraction",
            "Local scene refraction where effects quality permits", true));
    private final BooleanSetting themePalette = add(new BooleanSetting("Theme Palette",
            "Use current theme accents for chams colors", false));
    private final ColorSetting primaryColor = add(new ColorSetting("Primary Color", "Main chams color", 0xFFFFC23A));
    private final ColorSetting secondaryColor = add(new ColorSetting("Secondary Color",
            "Pattern, vein and shadow color", 0xFF2A1A04));
    private final NumberSetting shading = add(new NumberSetting("Shading", "Flat color to fully lit faces",
            0.6, 0, 1, 0.05));
    private final NumberSetting patternScale = add(new NumberSetting("Pattern Scale", "Pattern cells per skin area",
            1, 0.25, 4, 0.05));
    private final NumberSetting patternSpeed = add(new NumberSetting("Pattern Speed",
            "Pattern drift and twinkle cycles per second", 0.25, 0, 2, 0.05));
    private final BooleanSetting affectArmor = add(new BooleanSetting("Affect Armor", "Apply material to armor",
            false));
    private final BooleanSetting affectHeldItems = add(new BooleanSetting("Affect Held Items",
            "Apply material to equipped items", false));
    private final BooleanSetting firstPersonArms = add(new BooleanSetting("First Person Arms",
            "Apply material to arms independently of held items", false));
    private final BooleanSetting thirdPerson = add(new BooleanSetting("Third Person",
            "Style the local player in third person", true));

    private final CometOrbit orbit = new CometOrbit();
    private final CometRibbon ribbon = new CometRibbon();
    private Object cometWorld;
    private Object cometPlayer;
    private double lastX;
    private double lastY;
    private double lastZ;
    private double anchorX;
    private double anchorY;
    private double anchorZ;
    private double cometHeight;
    private double cometRadius;
    private double cometTime;
    private double cometFade;
    private boolean cometsShown;
    private int ticks;
    private int environment = DEFAULT_ENVIRONMENT;
    private String unavailable = "";

    public SelfVisuals() {
        super("SelfVisuals", "Adds colors and comets to your player", Category.COSMETICS);
        style.aliasOption("Theme Gradient", "Rainbow Outline");
        Setting.Condition rainbow = () -> style.is("Rainbow Outline");
        for (Setting<?> setting : new Setting<?>[] {direction, gradientScale, saturation, brightness, affectCape}) {
            setting.visibleWhen(rainbow);
        }
        rainbowSpeed.visibleWhen(() -> style.is("Rainbow Outline") && !direction.is("Static"));
        outline.visibleWhen(this::outlineStyle);
        for (Setting<?> setting : new Setting<?>[] {outlineColor, outlineThickness, outlineOpacity, outlineBloom}) {
            setting.visibleWhen(() -> outlineStyle() && outline.isOn());
        }
        modelOpacity.visibleWhen(() -> rendersModel() && !isGlass());
        affectHeldItems.visibleWhen(() -> rendersModel() && !isGlass());
        for (Setting<?> setting : new Setting<?>[] {modelBloom, affectArmor, firstPersonArms}) {
            setting.visibleWhen(this::rendersModel);
        }
        themePalette.visibleWhen(this::chamsStyle);
        primaryColor.visibleWhen(() -> chamsStyle() && !themePalette.isOn());
        secondaryColor.visibleWhen(() -> (patternStyle() || style.is("Metallic")) && !themePalette.isOn());
        shading.visibleWhen(() -> chamsStyle() && !style.is("Glow") && !style.is("Ghost"));
        patternScale.visibleWhen(this::patternStyle);
        patternSpeed.visibleWhen(this::patternStyle);
        for (Setting<?> setting : new Setting<?>[] {glassOpacity, surfaceFlow, gloss, edgeHighlight, iridescence,
                enhancedRefraction}) {
            setting.visibleWhen(this::isGlass);
        }
        refractionStrength.visibleWhen(() -> isGlass() && enhancedRefraction.isOn());
        Setting.Condition comets = () -> style.is("Comets");
        for (Setting<?> setting : new Setting<?>[] {cometSize, orbitSpeed, orbitRadius, trailLength, glowIntensity,
                cometBloom, themeColors}) {
            setting.visibleWhen(comets);
        }
        cometColor.visibleWhen(() -> style.is("Comets") && !themeColors.isOn());
        tailColor.visibleWhen(() -> style.is("Comets") && !themeColors.isOn());
        style.onChange(this::resetComets);
        instance = this;
    }

    /** The registered module while it is enabled, else null. */
    public static SelfVisuals enabled() {
        SelfVisuals module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    @Override
    protected void onEnable() {
        resetComets();
    }

    @Override
    protected void onDisable() {
        resetComets();
    }

    @Override
    public void onTick() {
        ticks++;
    }

    @Override
    public String status() {
        return unavailable;
    }

    /** Called by a version that cannot draw the effect, with the reason the click GUI shows. */
    public void unavailable(String reason) {
        unavailable = reason;
    }

    /** Client time in seconds: the ticks counted while enabled plus the frame's partial tick. */
    public double seconds(float partialTicks) {
        return (ticks + partialTicks) * 0.05;
    }

    /** Whether the player is restyled in third person; versions also check that the camera is not in first person. */
    public boolean stylesThirdPerson() {
        return thirdPerson.isOn();
    }

    /** The body's material, or null for the styles that leave the body as it is: Comets and Outline. */
    public SelfMaterial material() {
        switch (style.get()) {
            case "Rainbow Outline":
                return SelfMaterial.RAINBOW;
            case "Hologram":
                return SelfMaterial.HOLOGRAM;
            case "Liquid Glass":
                return SelfMaterial.LIQUID_GLASS;
            case "Solid":
                return SelfMaterial.SOLID;
            case "Glow":
                return SelfMaterial.GLOW;
            case "Metallic":
                return SelfMaterial.METALLIC;
            case "Camo":
                return SelfMaterial.CAMO;
            case "Marble":
                return SelfMaterial.MARBLE;
            case "Glitter":
                return SelfMaterial.GLITTER;
            case "Ghost":
                return SelfMaterial.GHOST;
            default:
                return null;
        }
    }

    public boolean rendersModel() {
        return !style.is("Comets") && !style.is("Outline");
    }

    public boolean isGlass() {
        return style.is("Liquid Glass");
    }

    /** The styles with an outline option: every material, and Outline itself. */
    private boolean outlineStyle() {
        return rendersModel() || style.is("Outline");
    }

    private boolean chamsStyle() {
        return CHAMS_STYLES.contains(style.get());
    }

    private boolean patternStyle() {
        return style.is("Camo") || style.is("Marble") || style.is("Glitter");
    }

    public boolean drawsOutline() {
        return outlineStyle() && outline.isOn();
    }

    /** Whether the outline pass blurs the silhouette for a halo outside the border. */
    public boolean outlineBloom() {
        return drawsOutline() && outlineBloom.isOn();
    }

    /** Whether the body is drawn again into the glow pass, with {@link #bloomMaterial} at {@link #bloomAlpha}. */
    public boolean modelBloom() {
        return rendersModel() && modelBloom.isOn();
    }

    /** The cape takes the body's material instead of drawing as it is; only Rainbow Outline styles it. */
    public boolean stylesCape() {
        return style.is("Rainbow Outline") && affectCape.isOn();
    }

    /** Armor and the player's other models take the body's material instead of drawing as they are. */
    public boolean stylesArmor() {
        return rendersModel() && affectArmor.isOn();
    }

    /** Held items get a copy in the body's material over them in third person, and in first person instead. */
    public boolean stylesHeldItems() {
        return rendersModel() && !isGlass() && affectHeldItems.isOn();
    }

    public boolean stylesArms() {
        return rendersModel() && firstPersonArms.isOn();
    }

    /** Whether Liquid Glass shifts the scene behind it, before the glass is drawn over it. */
    public boolean refracts() {
        return isGlass() && enhancedRefraction.isOn() && refractionStrength.get() > 0;
    }

    /** The body's pass alpha: Glass Opacity for Liquid Glass, else Model Opacity. */
    public float opacity() {
        return (isGlass() ? glassOpacity : modelOpacity).floatValue();
    }

    public SelfMaterial bloomMaterial() {
        return isGlass() ? SelfMaterial.GLASS_GLOW : material();
    }

    public float bloomAlpha() {
        return isGlass() ? opacity() * 0.25f : 0.25f;
    }

    /** The fog color, which Liquid Glass reflects as its sky. */
    public void environment(int argb) {
        environment = argb;
    }

    /**
     * Fills {@code SelfParameters} ({@link SelfMaterial#PARAMETERS}) for one pass of a material at pass alpha
     * {@code k}: the material color and alpha, the secondary color and Shading, then the phase, the rainbow's cycles
     * per block, 1 if it runs along world X, and the pattern scale, then the glass's environment color.
     */
    public float[] materialParameters(float[] out, SelfMaterial material, float k, float partialTicks) {
        double seconds = seconds(partialTicks);
        float phase = 0;
        float cycles = 0;
        float horizontal = 0;
        if (material == SelfMaterial.RAINBOW) {
            out[0] = saturation.floatValue();
            out[1] = brightness.floatValue();
            out[2] = 0;
            out[3] = k;
            cycles = gradientScale.floatValue();
            horizontal = direction.is("Horizontal") ? 1 : 0;
            phase = rainbowPhase(seconds);
        } else if (material.isGlass()) {
            out[0] = gloss.floatValue();
            out[1] = edgeHighlight.floatValue();
            out[2] = iridescence.floatValue();
            out[3] = k;
            phase = (float) (seconds * surfaceFlow.get() % (Math.PI * 2));
        } else if (material.isChams()) {
            ScreenShader.putColor(out, 0, primary());
            out[3] *= k;
            phase = (float) (seconds * patternSpeed.get() % 1);
        } else {
            ScreenShader.putColor(out, 0, material == SelfMaterial.SILHOUETTE ? 0xFFFFFFFF : Theme.ACCENT);
            out[3] = k;
        }
        ScreenShader.putColor(out, 4, secondary());
        out[7] = shading.floatValue();
        out[8] = phase;
        out[9] = cycles;
        out[10] = horizontal;
        out[11] = (float) Math.max(patternScale.get(), 0.05);
        ScreenShader.putColor(out, 12, environment);
        out[15] = 0;
        return out;
    }

    /** Downward and Horizontal run forward, Upward backward (a remainder that may be negative), Static not at all. */
    private float rainbowPhase(double seconds) {
        if (direction.is("Static")) {
            return 0;
        }
        double cycles = seconds * rainbowSpeed.get();
        return (float) ((direction.is("Upward") ? -cycles : cycles) % 1);
    }

    private int primary() {
        return themePalette.isOn() ? Theme.ACCENT : primaryColor.argb();
    }

    private int secondary() {
        return themePalette.isOn() ? Theme.ACCENT_SECONDARY : secondaryColor.argb();
    }

    /**
     * Fills {@code SelfHaloParameters} for a frame of the given size: the outline color with Outline Opacity (its
     * own alpha is not used), then the thickness in pixels, the halo strength and one pixel in texture coordinates.
     */
    public float[] haloParameters(float[] out, int width, int height) {
        ScreenShader.putColor(out, 0, outlineColor.argb());
        out[3] = outlineOpacity.floatValue();
        out[4] = outlineThickness.floatValue();
        out[5] = outlineBloom.isOn() ? 0.2f : 0;
        out[6] = 1f / width;
        out[7] = 1f / height;
        return out;
    }

    /** Fills {@code SelfRefractionParameters}: the shift at full strength, at most 24 pixels, for a frame this size. */
    public float[] refractionParameters(float[] out, int width, int height) {
        float pixels = (float) Math.max(0, Math.min(24, refractionStrength.get()));
        out[0] = pixels / width;
        out[1] = pixels / height;
        out[2] = 0;
        out[3] = 0;
        return out;
    }

    /** Fills {@code SelfBlurParameters} for one axis of a blur into a target of the given size. */
    public static float[] blurParameters(float[] out, boolean horizontal, int width, int height) {
        out[0] = horizontal ? 1f / width : 0;
        out[1] = horizontal ? 0 : 1f / height;
        out[2] = 0;
        out[3] = 0;
        return out;
    }

    /** Fills {@code SelfBloomParameters}: the glow is added at 55 %. */
    public static float[] bloomParameters(float[] out) {
        out[0] = 0.55f;
        out[1] = 0;
        out[2] = 0;
        out[3] = 0;
        return out;
    }

    /**
     * Moves the comets on to this frame. {@code shows} is whether the local player is drawn in third person, alive,
     * visible and not a spectator; {@code x, y, z} is where it is and {@code drawnX, drawnY, drawnZ} where it is
     * drawn this frame, at its feet. Without Comets, or with a new world or player or a move of more than 8 blocks
     * since the last frame, the comets start over.
     */
    public void updateComets(boolean shows, Object world, Object player, double x, double y, double z, double drawnX,
                             double drawnY, double drawnZ, double height, double width, float partialTicks) {
        if (!shows || !isEnabled() || !thirdPerson.isOn() || !style.is("Comets")) {
            resetComets();
            return;
        }
        double dx = x - lastX;
        double dy = y - lastY;
        double dz = z - lastZ;
        if (world != cometWorld || player != cometPlayer || dx * dx + dy * dy + dz * dz > TELEPORT_DISTANCE_SQ) {
            resetComets();
        }
        cometWorld = world;
        cometPlayer = player;
        lastX = x;
        lastY = y;
        lastZ = z;
        double ox = drawnX - x;
        double oy = drawnY - y;
        double oz = drawnZ - z;
        boolean farFromBody = ox * ox + oy * oy + oz * oz > TELEPORT_DISTANCE_SQ;
        anchorX = farFromBody ? x : drawnX;
        anchorY = farFromBody ? y : drawnY;
        anchorZ = farFromBody ? z : drawnZ;
        cometHeight = height;
        cometRadius = Math.min(cometSize.get(), height / 8);
        cometTime = seconds(partialTicks);
        double orbitRadius = Math.max(this.orbitRadius.get(), width * 0.71 + cometRadius);
        orbit.update(cometTime, orbitSpeed.get(), orbitRadius, trailLength.get());
        cometFade = orbit.fadeIn(cometTime);
        cometsShown = true;
    }

    private void resetComets() {
        orbit.reset();
        cometWorld = null;
        cometPlayer = null;
        cometsShown = false;
    }

    /** Whether {@link #updateComets} left comets to draw this frame. */
    public boolean showsComets() {
        return cometsShown;
    }

    /** Whether this frame's comets also go into the glow pass. */
    public boolean cometBloom() {
        return cometsShown && cometBloom.isOn();
    }

    /**
     * Writes this frame's comets as quads relative to the origin, textured with {@link CometSprites}: each comet's
     * trail in three layers, then its halo, core and hot center facing the camera along its right and up vectors.
     * Versions draw them additively, depth-tested without depth writes.
     */
    public void drawComets(SpriteQuads out, double originX, double originY, double originZ, double cameraX,
                           double cameraY, double cameraZ, float[] right, float[] up) {
        if (!cometsShown) {
            return;
        }
        int head = themeColors.isOn() ? Theme.ACCENT : cometColor.argb();
        int tail = themeColors.isOn() ? Theme.ACCENT_SECONDARY : tailColor.argb();
        double trail = trailLength.get();
        double glow = glowIntensity.get();
        double[] point = new double[3];
        for (int comet = 0; comet < CometOrbit.COMETS; comet++) {
            ribbon.clear();
            int samples = orbit.sampleCount();
            for (int i = 0; i < samples; i++) {
                anchor(orbit.sample(comet, i, 0), orbit.sample(comet, i, 1), orbit.sample(comet, i, 2), point);
                double fresh = Math.max(0, Math.min(1, 1 - (cometTime - orbit.sampleTime(i)) / trail));
                ribbon.add(point[0], point[1], point[2], cometRadius * 1.4 * fresh * fresh,
                        Colors.multiplyAlpha(Colors.lerp(tail, head, fresh), fresh * fresh * glow * cometFade));
            }
            anchor(orbit.head(comet, 0), orbit.head(comet, 1), orbit.head(comet, 2), point);
            ribbon.add(point[0], point[1], point[2], cometRadius * 1.4,
                    Colors.multiplyAlpha(head, glow * cometFade));
            ribbon.fadeTail();
            ribbon.faceCamera(cameraX, cameraY, cameraZ);
            for (int layer = 0; layer < 3; layer++) {
                ribbon.emit(out, layer, originX, originY, originZ, CometSprites.SOLID_U, CometSprites.SOLID_V);
            }
            float x = (float) (point[0] - originX);
            float y = (float) (point[1] - originY);
            float z = (float) (point[2] - originZ);
            float radius = (float) cometRadius;
            sprite(out, x, y, z, radius * 2.2f, false, Colors.multiplyAlpha(head, 0.35 * glow * cometFade),
                    right, up);
            sprite(out, x, y, z, radius, true, Colors.multiplyAlpha(head, 0.9 * cometFade), right, up);
            sprite(out, x, y, z, radius * 0.55f, false, Colors.multiplyAlpha(Colors.lerp(head, head | 0xFFFFFF, 0.8),
                    cometFade), right, up);
        }
    }

    /** From an orbit offset to world space: it rises from 3.2 radii above the feet to as far below the head. */
    private void anchor(double x, double y, double z, double[] out) {
        double margin = cometRadius * 3.2;
        out[0] = anchorX + x;
        out[1] = anchorY + margin + y * Math.max(0, cometHeight - margin * 2);
        out[2] = anchorZ + z;
    }

    private static void sprite(SpriteQuads out, float x, float y, float z, float half, boolean disc, int argb,
                               float[] right, float[] up) {
        float u0 = disc ? CometSprites.DISC_U0 : CometSprites.GLOW_U0;
        float u1 = disc ? CometSprites.DISC_U1 : CometSprites.GLOW_U1;
        for (int corner = 0; corner < 4; corner++) {
            float sx = corner == 0 || corner == 3 ? -1 : 1;
            float sy = corner < 2 ? -1 : 1;
            out.vertex(x + (right[0] * sx + up[0] * sy) * half, y + (right[1] * sx + up[1] * sy) * half,
                    z + (right[2] * sx + up[2] * sy) * half, sx < 0 ? u0 : u1,
                    sy < 0 ? CometSprites.V1 : CometSprites.V0, argb);
        }
    }
}
