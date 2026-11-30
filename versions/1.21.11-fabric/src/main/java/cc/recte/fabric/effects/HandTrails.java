package cc.recte.fabric.effects;

import cc.recte.module.impl.AstralWeaponTrails;
import cc.recte.module.impl.effect.Blade;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.Mesh;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Astral Weapon Trails in the first-person hand pass: reads the blade off each hand's sword model as it is
 * submitted, and submits the trails after both hands in the same view space.
 */
public final class HandTrails {
    /** Fitted blades, keyed by a model layer's first quad, which the baked model keeps for its lifetime. */
    private static final Map<BakedQuad, float[]> BLADES = new WeakHashMap<>();
    private static final Mesh MESH = new Mesh();
    private static final EffectFrame VIEW = new EffectFrame();
    private static final int MAX_POINTS = 4096;
    private static final float[] POINTS = new float[MAX_POINTS * 3];
    private static final Vector3f ROOT = new Vector3f();
    private static final Vector3f TIP = new Vector3f();

    private static AstralWeaponTrails trails;
    /** The hand whose sword is being drawn, or -1. */
    private static int hand = -1;
    private static ItemStack stack;
    private static boolean captured;
    private static float swing;
    private static float partialTicks;

    static {
        VIEW.rightX = 1f;
        VIEW.upY = 1f;
    }

    private HandTrails() {
    }

    /** The first-person hands are about to be drawn. */
    public static void begin(float partial) {
        AstralWeaponTrails found = Effects.find(AstralWeaponTrails.class);
        trails = found != null && found.wantsFirstPerson() && FabricEffectWorld.INSTANCE.isLoaded() ? found : null;
        partialTicks = partial;
        hand = -1;
    }

    /** One hand is about to be drawn holding {@code held}, at the attack animation {@code swingProgress}. */
    public static void beginHand(InteractionHand which, float swingProgress, ItemStack held) {
        if (trails == null || !held.is(ItemTags.SWORDS)) {
            hand = -1;
            return;
        }
        hand = which == InteractionHand.MAIN_HAND ? AstralWeaponTrails.MAIN_HAND : AstralWeaponTrails.OFF_HAND;
        stack = held;
        swing = swingProgress;
        captured = false;
    }

    public static void endHand() {
        hand = -1;
    }

    /** An item layer is being submitted with its final transform; in a sword hand, its blade is captured. */
    public static void capture(Matrix4f pose, List<BakedQuad> quads) {
        if (hand < 0 || captured || quads.isEmpty()) {
            return;
        }
        float[] blade = blade(quads);
        if (blade == null) {
            return;
        }
        captured = true;
        pose.transformPosition(blade[0], blade[1], blade[2], ROOT);
        pose.transformPosition(blade[3], blade[4], blade[5], TIP);
        trails.capture(hand, stack, ROOT.x, ROOT.y, ROOT.z, TIP.x, TIP.y, TIP.z, swing, partialTicks);
    }

    /** Both hands are submitted: the trails follow as custom geometry in the hand pass's view space. */
    public static void end(SubmitNodeCollector collector) {
        if (trails == null) {
            return;
        }
        MESH.begin(VIEW);
        trails.drawHands(MESH, partialTicks);
        trails = null;
        PoseStack identity = new PoseStack();
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            Mesh.Buffer vertices = MESH.buffer(layer);
            if (vertices.vertexCount() == 0) {
                continue;
            }
            collector.submitCustomGeometry(identity, EffectRenderer.layerType(layer), (pose, buffer) -> {
                for (int i = 0; i < vertices.vertexCount(); i++) {
                    buffer.addVertex(pose, vertices.x(i), vertices.y(i), vertices.z(i))
                            .setUv(vertices.u(i), vertices.v(i))
                            .setColor(vertices.color(i));
                }
            });
        }
    }

    /** The blade line in model space, from the corners of the faces around the item's edge. */
    private static float[] blade(List<BakedQuad> quads) {
        BakedQuad key = quads.get(0);
        float[] cached = BLADES.get(key);
        if (cached != null) {
            return cached;
        }
        int count = collect(quads, false);
        if (count < 4) {
            count = collect(quads, true);
        }
        float[] blade = new float[6];
        if (!Blade.fit(POINTS, count, blade)) {
            return null;
        }
        BLADES.put(key, blade);
        return blade;
    }

    private static int collect(List<BakedQuad> quads, boolean allFaces) {
        int count = 0;
        for (BakedQuad quad : quads) {
            if (!allFaces && quad.direction().getAxis() == Direction.Axis.Z) {
                continue;
            }
            for (int v = 0; v < 4 && count < MAX_POINTS; v++) {
                Vector3fc corner = quad.position(v);
                POINTS[count * 3] = corner.x();
                POINTS[count * 3 + 1] = corner.y();
                POINTS[count * 3 + 2] = corner.z();
                count++;
            }
        }
        return count;
    }
}
