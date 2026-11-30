package cc.recte.module.impl.effect;

import cc.recte.module.Module;
import cc.recte.setting.Setting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Flat, open overworld ground of full blocks below {@link #surfaceY}, with the player standing on it at the
 * origin and a camera at the player's eyes. Blocks can be given their own collision boxes.
 */
public final class TestWorld implements EffectWorld {
    public final PlayerState player = new PlayerState();
    public final EffectFrame frame = new EffectFrame();
    public final Mesh mesh = new Mesh();
    public final List<double[]> particles = new ArrayList<double[]>();
    private final Map<String, List<double[]>> shapes = new HashMap<String, List<double[]>>();
    public int surfaceY = 64;

    public TestWorld() {
        player.y = player.prevY = surfaceY;
        player.eyeHeight = 1.62f;
        player.width = 0.6f;
        player.height = 1.8f;
        player.alive = true;
        player.onGround = true;
        frame.player = player;
        frame.cameraY = surfaceY + 1.62;
        frame.rightX = 1f;
        frame.upY = 1f;
    }

    /** Replaces the block's collision shape with boxes given relative to its corner; none makes it air. */
    public void shape(int x, int y, int z, double[]... boxes) {
        List<double[]> list = new ArrayList<double[]>();
        for (double[] box : boxes) {
            list.add(new double[] {x + box[0], y + box[1], z + box[2], x + box[3], y + box[4], z + box[5]});
        }
        shapes.put(x + "," + y + "," + z, list);
    }

    /** Ends a tick with the player at a new position, as a version's tick would capture it. */
    public void step(double x, double y, double z, boolean onGround) {
        player.prevX = player.x;
        player.prevY = player.y;
        player.prevZ = player.z;
        player.x = x;
        player.y = y;
        player.z = z;
        player.motionX = x - player.prevX;
        player.motionY = y - player.prevY;
        player.motionZ = z - player.prevZ;
        player.onGround = onGround;
    }

    /** Runs the effect's render into a fresh mesh, as {@link Effects#render} would. */
    public Mesh render(EffectModule effect, float partialTicks) {
        frame.partialTicks = partialTicks;
        mesh.begin(frame);
        effect.render(frame, mesh);
        return mesh;
    }

    /** Vertices drawn in every layer by the last {@link #render}. */
    public int vertexCount() {
        int count = 0;
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            count += mesh.buffer(layer).vertexCount();
        }
        return count;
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

    @Override
    public void collisionBoxes(int x, int y, int z, BoxConsumer consumer) {
        List<double[]> custom = shapes.get(x + "," + y + "," + z);
        if (custom != null) {
            for (double[] box : custom) {
                consumer.box(box[0], box[1], box[2], box[3], box[4], box[5]);
            }
        } else if (y < surfaceY) {
            consumer.box(x, y, z, x + 1, y + 1, z + 1);
        }
    }

    @Override
    public void spawnParticle(VanillaParticle particle, double x, double y, double z, double vx, double vy, double vz) {
        particles.add(new double[] {x, y, z, vx, vy, vz});
    }
}
