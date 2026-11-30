package cc.recte.module.impl.effect;

import cc.recte.module.Category;
import cc.recte.module.Module;

/**
 * A world-space effect: simulated here, drawn by the version's effect renderer through {@link Effects}. Effects
 * only follow the local player and the player's own hits and kills.
 */
public abstract class EffectModule extends Module {
    protected EffectModule(String name, String description) {
        super(name, description, Category.COSMETICS);
    }

    /** 20 times a second while enabled, a world is loaded and the game is not paused. */
    public void tick(EffectWorld world) {
    }

    /** Every frame while enabled and a world is loaded: adds this frame's geometry. */
    public abstract void render(EffectFrame frame, Mesh mesh);

    /** Forgets everything in flight: on disable, world change, respawn and teleport. */
    public abstract void clear();

    @Override
    protected void onDisable() {
        clear();
    }
}
