package cc.recte.forge.effects;

import cc.recte.module.impl.AstralWeaponTrails;
import cc.recte.module.impl.effect.Blade;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.Mesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Astral Weapon Trails in the first-person hand pass: reads the blade off each hand's sword model while it is
 * drawn, and draws the trails after both hands in the same view space.
 */
public final class HandTrails {
    private static final FloatBuffer MODEL_VIEW = BufferUtils.createFloatBuffer(16);
    private static final Map<IBakedModel, float[]> BLADES = new WeakHashMap<IBakedModel, float[]>();
    private static final Mesh MESH = new Mesh();
    private static final EffectFrame VIEW = new EffectFrame();
    private static final int MAX_POINTS = 4096;
    private static final float[] POINTS = new float[MAX_POINTS * 3];

    private static AstralWeaponTrails trails;
    /** The hand being drawn, or -1 between hands. */
    private static int hand = -1;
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
        trails = found != null && found.wantsFirstPerson() && ForgeEffectWorld.INSTANCE.isLoaded() ? found : null;
        partialTicks = partial;
        hand = -1;
    }

    /** One hand is about to be drawn, with the attack animation it is drawn at. */
    public static void beginHand(EnumHand which, float swingProgress) {
        hand = which == EnumHand.MAIN_HAND ? AstralWeaponTrails.MAIN_HAND : AstralWeaponTrails.OFF_HAND;
        swing = swingProgress;
        captured = false;
    }

    public static void endHand() {
        hand = -1;
    }

    /** An item model is about to be drawn; in a hand, a sword's blade is captured in view space. */
    public static void capture(IBakedModel model, ItemStack stack) {
        if (trails == null || hand < 0 || captured || stack == null || !(stack.getItem() instanceof ItemSword)) {
            return;
        }
        captured = true;
        float[] blade = blade(model);
        if (blade == null) {
            return;
        }
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, MODEL_VIEW);
        FloatBuffer m = MODEL_VIEW;
        float rootX = m.get(0) * blade[0] + m.get(4) * blade[1] + m.get(8) * blade[2] + m.get(12);
        float rootY = m.get(1) * blade[0] + m.get(5) * blade[1] + m.get(9) * blade[2] + m.get(13);
        float rootZ = m.get(2) * blade[0] + m.get(6) * blade[1] + m.get(10) * blade[2] + m.get(14);
        float tipX = m.get(0) * blade[3] + m.get(4) * blade[4] + m.get(8) * blade[5] + m.get(12);
        float tipY = m.get(1) * blade[3] + m.get(5) * blade[4] + m.get(9) * blade[5] + m.get(13);
        float tipZ = m.get(2) * blade[3] + m.get(6) * blade[4] + m.get(10) * blade[5] + m.get(14);
        trails.capture(hand, stack, rootX, rootY, rootZ, tipX, tipY, tipZ, swing, partialTicks);
    }

    /** Both hands are drawn: the trails follow in the hand pass's own view space. */
    public static void end() {
        if (trails == null) {
            return;
        }
        MESH.begin(VIEW);
        trails.drawHands(MESH, partialTicks);
        trails = null;
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        EffectRenderer.draw(Minecraft.getMinecraft(), MESH);
        GlStateManager.popMatrix();
    }

    /** The blade line in model space, from the corners of the faces around the item's edge. */
    private static float[] blade(IBakedModel model) {
        if (BLADES.containsKey(model)) {
            return BLADES.get(model);
        }
        int count = collect(model, false);
        if (count < 4) {
            count = collect(model, true);
        }
        float[] blade = new float[6];
        if (!Blade.fit(POINTS, count, blade)) {
            return null;
        }
        BLADES.put(model, blade);
        return blade;
    }

    private static int collect(IBakedModel model, boolean allFaces) {
        int count = add(model.getQuads(null, null, 0L), allFaces, 0);
        for (EnumFacing side : EnumFacing.values()) {
            count = add(model.getQuads(null, side, 0L), allFaces, count);
        }
        return count;
    }

    private static int add(List<BakedQuad> quads, boolean allFaces, int count) {
        for (BakedQuad quad : quads) {
            if (!allFaces && quad.getFace().getAxis() == EnumFacing.Axis.Z) {
                continue;
            }
            int[] data = quad.getVertexData();
            int stride = quad.getFormat().getIntegerSize();
            for (int v = 0; v < 4 && count < MAX_POINTS; v++) {
                POINTS[count * 3] = Float.intBitsToFloat(data[v * stride]);
                POINTS[count * 3 + 1] = Float.intBitsToFloat(data[v * stride + 1]);
                POINTS[count * 3 + 2] = Float.intBitsToFloat(data[v * stride + 2]);
                count++;
            }
        }
        return count;
    }
}
