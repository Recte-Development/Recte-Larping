package cc.recte.module.impl.effect;

import cc.recte.module.Module;
import cc.recte.setting.Setting;

/** A flat, open overworld with the player standing at the origin, and a camera at the player's eyes. */
public final class TestWorld implements EffectWorld {
    public final PlayerState player = new PlayerState();
    public final EffectFrame frame = new EffectFrame();
    public final Mesh mesh = new Mesh();
    public int surfaceY = 64;

    public TestWorld() {
        player.y = player.prevY = 64;
        player.eyeHeight = 1.62f;
        player.width = 0.6f;
        player.height = 1.8f;
        player.alive = true;
        player.onGround = true;
        frame.player = player;
        frame.cameraY = 64 + 1.62;
        frame.rightX = 1f;
        frame.upY = 1f;
    }

    /** Runs the effect's render into a fresh mesh, as {@link Effects#render} would. */
    public Mesh render(EffectModule effect, float partialTicks) {
        frame.partialTicks = partialTicks;
        mesh.begin(frame);
        effect.render(frame, mesh);
        return mesh;
    }

    @SuppressWarnings("unchecked")
    public static <T extends Setting<?>> T setting(Module module, String name) {
        for (Setting<?> setting : module.settings()) {
            if (setting.name().equals(name)) {
                return (T) setting;
            }
        }
        throw new IllegalArgumentException(module.name() + " has no setting " + name);
    }

    @Override
    public PlayerState player() {
        return player;
    }

    @Override
    public boolean isOverworld() {
        return true;
    }

    @Override
    public int surfaceY(int x, int z) {
        return surfaceY;
    }

    @Override
    public boolean canSeeSky(int x, int y, int z) {
        return y >= surfaceY;
    }
}
