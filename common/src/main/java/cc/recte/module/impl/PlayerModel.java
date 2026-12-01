package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.CharacterRig;
import cc.recte.module.impl.cosmetic.PetMesh;
import cc.recte.module.impl.cosmetic.PetMeshes;
import cc.recte.module.impl.cosmetic.QuadSink;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Locale;

/**
 * Shows a character in place of your own body in third person: Tung Tung Tung Sahur, walking with your walk and
 * holding your items. Versions hide the vanilla body while it {@link #shows}, draw the character from their world
 * pass and move held items to its hands.
 */
public final class PlayerModel extends Module {
    private static final Logger LOGGER = LogManager.getLogger(PlayerModel.class);
    /** Crouching squashes the character from 1.8 to 1.5 blocks. */
    private static final float CROUCH = 0.8333334f;
    private static final long REPORT_NANOS = 1_000_000_000L;

    private final ModeSetting character = add(new ModeSetting("Character", "Which character replaces your body",
            "Tung Tung Tung Sahur", "Tung Tung Tung Sahur"));
    private final NumberSetting scale = add(new NumberSetting("Scale", "Visual character size", 1.0, 0.5, 2.0, 0.05));
    private final BooleanSetting showTiming = add(new BooleanSetting("Show Timing", "Show CPU model submission timing",
            false));
    private CharacterRig rig;
    private boolean failed;
    private boolean posed;
    private boolean crouching;
    private long cpuNanos;
    private int frames;
    private long lastReport;
    private String timing;

    public PlayerModel() {
        super("Player Model", "Shows a character model instead of your player", Category.COSMETICS);
        character.inSection("Character");
        scale.inSection("Character");
        showTiming.inSection("Diagnostics");
    }

    @Override
    protected void onEnable() {
        posed = false;
    }

    @Override
    protected void onDisable() {
        posed = false;
        cpuNanos = 0;
        frames = 0;
    }

    @Override
    public String status() {
        return failed ? "The character model failed to load; see the log" : "";
    }

    /** Whether the character takes the place of your body this frame: on, loaded, and not in first person. */
    public boolean shows(boolean firstPerson) {
        return isEnabled() && !firstPerson && rig() != null;
    }

    /** Poses the character from your walk values (speed 0..1); call once per frame before drawing it. */
    public void pose(float walkPosition, float walkSpeed, boolean crouching) {
        rig.animate(walkPosition, walkSpeed);
        this.crouching = crouching;
        posed = true;
    }

    /** Whether {@link #pose} ran since the module was enabled, so the hands have a place this frame. */
    public boolean isPosed() {
        return posed && rig != null;
    }

    /** The character at its feet's camera-relative position, turned to your body yaw in degrees. */
    public void emit(QuadSink sink, double x, double y, double z, float bodyYaw) {
        long start = System.nanoTime();
        float s = rig.unitScale() * scale.floatValue();
        rig.emit(sink, (float) x, (float) y, (float) z, (float) Math.toRadians(bodyYaw), s,
                s * (crouching ? CROUCH : 1));
        if (showTiming.isOn()) {
            cpuNanos += System.nanoTime() - start;
            frames++;
            long now = System.nanoTime();
            if (now - lastReport > REPORT_NANOS) {
                timing = String.format(Locale.ROOT, "%s: %.3f ms CPU/frame", character.get(),
                        cpuNanos / 1e6 / Math.max(1, frames));
                cpuNanos = 0;
                frames = 0;
                lastReport = now;
            }
        }
    }

    /** With Show Timing, the timing line to show over the hotbar once a second, else null; taking it clears it. */
    public String takeTiming() {
        String line = timing;
        timing = null;
        return line;
    }

    /**
     * Where a hand holds its item, in blocks from your feet in your body's frame before its yaw (+x your left,
     * +y up, +z forward).
     */
    public float[] hand(boolean right) {
        float s = rig.unitScale() * scale.floatValue();
        return rig.hand(right, s, s * (crouching ? CROUCH : 1));
    }

    public boolean isCrouching() {
        return crouching;
    }

    private CharacterRig rig() {
        if (rig == null && !failed) {
            PetMesh mesh = PetMeshes.sahur();
            if (mesh == null) {
                failed = true;
                return null;
            }
            try {
                rig = CharacterRig.of(mesh);
                LOGGER.debug("Sahur ready: walk rig, {} triangles, scale={}", rig.triangleCount(), scale.get());
            } catch (RuntimeException e) {
                failed = true;
                LOGGER.error("Mesh stage failed; retaining native body", e);
            }
        }
        return rig;
    }
}
