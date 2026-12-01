package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.forge.mixin.module.cosmetic.RendererLivingEntityAccessor;
import cc.recte.module.impl.BoobsAndButt;
import cc.recte.module.impl.cosmetic.ButtShape;
import cc.recte.module.impl.cosmetic.ChestShape;
import cc.recte.module.impl.cosmetic.JigglePhysics;
import cc.recte.module.impl.cosmetic.ShapeCube;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EnumPlayerModelParts;
import org.lwjgl.opengl.GL11;

import java.util.Arrays;
import java.util.List;

/**
 * The Boobs and Butt module's shapes on a player renderer's model and its chestplate and leggings models: extra
 * parts under their bodies (the jacket breasts under the jacket layer), so they follow the body's pose and draw in
 * the model's own pass with its bound skin or armor texture, light, hurt tint, translucency, dye and glint. The
 * player renderer sets the sizes and jiggle for the one player it is drawing.
 */
public final class BodyShapes {
    private static final float DEGREES = (float) (180 / Math.PI);
    private static final float[] MOTION = new float[JigglePhysics.MOTION_SIZE];
    private static float boobs;
    private static float butt;
    private static boolean rightPants;
    private static boolean leftPants;

    private BodyShapes() {
    }

    /** Sets the shapes for the player about to be drawn; true when the player shows either. */
    public static boolean begin(AbstractClientPlayer player, float partialTicks) {
        end();
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld == null) {
            return false;
        }
        BoobsAndButt module = Recte.modules().get(BoobsAndButt.class);
        boolean self = player == minecraft.thePlayer;
        boobs = module.boobsSize(self, player.isSpectator());
        butt = module.buttSize(self, player.isSpectator());
        if (boobs <= 0f && butt <= 0f) {
            return false;
        }
        float jiggle = module.jiggleStrength();
        if (jiggle > 0f) {
            JigglePhysics physics = module.physics(player);
            physics.update(player.ticksExisted, player.posX - player.lastTickPosX, player.posY - player.lastTickPosY,
                    player.posZ - player.lastTickPosZ, player.renderYawOffset, player.limbSwingAmount,
                    player.limbSwing, player.isSneaking(), player.hurtTime);
            physics.sample(partialTicks, jiggle, MOTION);
        }
        // From the skin settings, not the pants parts: Headless Korblox hides those on a spiked leg, and the cheek
        // hangs from the body, so it stays.
        rightPants = player.isWearing(EnumPlayerModelParts.RIGHT_PANTS_LEG);
        leftPants = player.isWearing(EnumPlayerModelParts.LEFT_PANTS_LEG);
        return true;
    }

    /** After the player is drawn, so anything else that draws these models draws them flat. */
    public static void end() {
        boobs = 0f;
        butt = 0f;
        Arrays.fill(MOTION, 0f);
    }

    /**
     * Adds the shapes to the renderer's model and its armor layer's. The chestplate's model also draws helmets and
     * boots, with its body hidden.
     */
    public static void install(RenderPlayer renderer) {
        ModelPlayer model = renderer.getMainModel();
        model.bipedBody.addChild(new Chest(model, ChestShape.Carrier.SKIN));
        model.bipedBodyWear.addChild(new Chest(model, ChestShape.Carrier.JACKET));
        model.bipedBody.addChild(new Butt(model, ButtShape.Profile.SKIN, ButtShape.Profile.PANTS));
        for (LayerRenderer<?> layer : ((RendererLivingEntityAccessor) renderer).recte$cosmetics$layers()) {
            if (layer instanceof LayerBipedArmor) {
                // The layer counts slots from the boots at 1: 3 is the chestplate, 2 the leggings.
                ModelBiped chestplate = ((LayerBipedArmor) layer).getArmorModel(3);
                chestplate.bipedBody.addChild(new Chest(chestplate, ChestShape.Carrier.CHESTPLATE));
                chestplate.bipedBody.addChild(new Butt(chestplate, ButtShape.Profile.CHESTPLATE));
                ModelBiped leggings = ((LayerBipedArmor) layer).getArmorModel(2);
                leggings.bipedBody.addChild(new Butt(leggings, ButtShape.Profile.LEGGINGS));
            }
        }
    }

    /**
     * The pitch in degrees the cape layer must give the drawn player's cape to pass behind the butt, 0 without one.
     * The layer hangs the cape 2 pixels behind the model's origin and outside the body's pose, so the hinge goes
     * into the body's frame and the body's pitch is added back.
     */
    public static float capeClearance(AbstractClientPlayer player, ModelPlayer model, float limbSwing,
                                      float limbSwingAmount) {
        if (butt <= 0f) {
            return 0f;
        }
        ModelRenderer body = model.bipedBody;
        // The model draws a sneaking player's parts 0.2 blocks lower; the cape layer draws outside that.
        float hingeY = -body.rotationPointY - (player.isSneaking() ? 3.2f : 0f);
        float hingeZ = 2f - body.rotationPointZ;
        float cos = (float) Math.cos(body.rotateAngleX);
        float sin = (float) Math.sin(body.rotateAngleX);
        // Worn armor counts from the boots at 0: 2 is the chestplate, 1 the leggings.
        boolean chestItem = player.getCurrentArmor(2) != null;
        boolean legsItem = player.getCurrentArmor(1) != null;
        float need = ButtShape.capeClearance(butt, chestItem, legsItem, MOTION, limbSwing, limbSwingAmount,
                hingeY * cos + hingeZ * sin, hingeZ * cos - hingeY * sin);
        return need + body.rotateAngleX * DEGREES;
    }

    private static void draw(float[] mesh, float scaleX, float scaleY, float scaleZ) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        // The vanilla model box format: no color, so the armor dye and translucency set on GL apply.
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.OLDMODEL_POSITION_TEX_NORMAL);
        for (int i = 0; i < mesh.length; i += ShapeCube.VERTEX_SIZE) {
            buffer.pos(mesh[i] * scaleX, mesh[i + 1] * scaleY, mesh[i + 2] * scaleZ).tex(mesh[i + 3], mesh[i + 4])
                    .normal(mesh[i + 5], mesh[i + 6], mesh[i + 7]).endVertex();
        }
        tessellator.draw();
    }

    /** A carrier's breasts, rebuilt when the size changes: their depth and texture layout change with it. */
    private static final class Chest extends ModelRenderer {
        private final ChestShape.Carrier carrier;
        private ChestShape shape;
        private float[] yaws;
        private float[][] meshes;

        Chest(ModelBase model, ChestShape.Carrier carrier) {
            super(model);
            // The model picks arrow spots from its boxes, which this part has none of.
            model.boxList.remove(this);
            this.carrier = carrier;
        }

        @Override
        public void render(float scale) {
            if (boobs <= 0f || isHidden || !showModel) {
                return;
            }
            if (shape == null || shape.size != boobs) {
                build(boobs);
            }
            float pitch = shape.pitch(MOTION) * DEGREES;
            for (int i = 0; i < meshes.length; i++) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(0f, (ChestShape.PIVOT_Y + ChestShape.offsetY(MOTION)) * scale,
                        ChestShape.PIVOT_Z * scale);
                GlStateManager.rotate(yaws[i] * DEGREES, 0f, 1f, 0f);
                GlStateManager.rotate(pitch, 1f, 0f, 0f);
                // Scaled here rather than on GL, which would leave the lit normals unnormalized.
                draw(meshes[i], scale, scale, shape.depthScale * scale);
                GlStateManager.popMatrix();
            }
        }

        private void build(float size) {
            shape = new ChestShape(size);
            List<ChestShape.Breast> breasts = shape.breasts(carrier);
            yaws = new float[breasts.size()];
            meshes = new float[breasts.size()][];
            for (int i = 0; i < breasts.size(); i++) {
                yaws[i] = breasts.get(i).yaw;
                meshes[i] = ShapeCube.mesh(breasts.get(i).cubes);
            }
        }
    }

    /** Cheeks for each profile, right then left; built once and scaled to the size. */
    private static final class Butt extends ModelRenderer {
        private final ModelBiped model;
        private final ButtShape.Profile[] profiles;
        private final float[][] meshes;

        Butt(ModelBiped model, ButtShape.Profile... profiles) {
            super(model);
            model.boxList.remove(this);
            this.model = model;
            this.profiles = profiles;
            meshes = new float[profiles.length * 2][];
            for (int p = 0; p < profiles.length; p++) {
                meshes[p * 2] = ShapeCube.mesh(ButtShape.cheek(profiles[p], true));
                meshes[p * 2 + 1] = ShapeCube.mesh(ButtShape.cheek(profiles[p], false));
            }
        }

        @Override
        public void render(float scale) {
            if (butt <= 0f || isHidden || !showModel) {
                return;
            }
            float cheekScale = ButtShape.scale(butt) * scale;
            for (int i = 0; i < meshes.length; i++) {
                boolean right = i % 2 == 0;
                if (profiles[i / 2] == ButtShape.Profile.PANTS && !(right ? rightPants : leftPants)) {
                    continue;
                }
                ModelRenderer leg = right ? model.bipedRightLeg : model.bipedLeftLeg;
                GlStateManager.pushMatrix();
                GlStateManager.translate(0f, (ButtShape.PIVOT_Y + ButtShape.offsetY(MOTION)) * scale,
                        (ButtShape.PIVOT_Z + ButtShape.offsetZ(MOTION, butt)) * scale);
                GlStateManager.rotate((right ? -ButtShape.YAW : ButtShape.YAW) * DEGREES, 0f, 1f, 0f);
                GlStateManager.rotate(ButtShape.pitch(MOTION, leg.rotateAngleX) * DEGREES, 1f, 0f, 0f);
                draw(meshes[i], cheekScale, cheekScale, cheekScale);
                GlStateManager.popMatrix();
            }
        }
    }
}
