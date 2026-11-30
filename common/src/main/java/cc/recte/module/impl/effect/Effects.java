package cc.recte.module.impl.effect;

import cc.recte.Recte;
import cc.recte.module.Module;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Runs the enabled {@link EffectModule}s for the version's effect renderer. Render thread only. */
public final class Effects {
    /** Longest step the effect clock takes in one frame, so a hitch does not fling particles. */
    public static final float MAX_FRAME_SECONDS = 0.1f;

    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);

    private static long lastFrameNanos;
    private static double clockSeconds;

    private Effects() {
    }

    /** At the end of every client tick while a world is loaded and the game is not paused. */
    public static void tick(EffectWorld world) {
        for (Module module : Recte.modules().all()) {
            if (module instanceof EffectModule && module.isEnabled()) {
                try {
                    ((EffectModule) module).tick(world);
                } catch (RuntimeException e) {
                    disable(module, "tick", e);
                }
            }
        }
    }

    /**
     * Collects this frame's geometry into the mesh. Fills {@link EffectFrame#time} and {@link EffectFrame#delta};
     * the clock stands still while the game is paused.
     */
    public static void render(EffectFrame frame, Mesh mesh, boolean paused) {
        long now = System.nanoTime();
        float delta = lastFrameNanos == 0L ? 0f : Math.min(MAX_FRAME_SECONDS, (now - lastFrameNanos) / 1.0e9f);
        lastFrameNanos = now;
        if (paused) {
            delta = 0f;
        }
        clockSeconds += delta;
        frame.time = clockSeconds;
        frame.delta = delta;
        mesh.begin(frame);
        for (Module module : Recte.modules().all()) {
            if (module instanceof EffectModule && module.isEnabled()) {
                try {
                    ((EffectModule) module).render(frame, mesh);
                } catch (RuntimeException e) {
                    disable(module, "render", e);
                }
            }
        }
    }

    /** Clears every effect: the world changed or the player respawned. */
    public static void clear() {
        for (Module module : Recte.modules().all()) {
            if (module instanceof EffectModule) {
                ((EffectModule) module).clear();
            }
        }
    }

    /** The registered effect of this type, or null when none is registered, as before {@link Recte#init}. */
    public static <T extends EffectModule> T find(Class<T> type) {
        for (Module module : Recte.modules().all()) {
            if (type.isInstance(module)) {
                return type.cast(module);
            }
        }
        return null;
    }

    private static void disable(Module module, String stage, RuntimeException e) {
        LOGGER.error("Effect " + module.name() + " failed to " + stage + " and was turned off", e);
        module.setEnabled(false);
    }
}
