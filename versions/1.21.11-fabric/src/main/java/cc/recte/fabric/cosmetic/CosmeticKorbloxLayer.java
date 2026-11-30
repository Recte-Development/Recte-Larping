package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.HeadlessKorblox;
import cc.recte.module.impl.cosmetic.KorbloxLeg;
import cc.recte.module.impl.cosmetic.LitQuadSink;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Draws the Korblox bone spike in place of the chosen leg, and decides which head and leg parts a player hides. */
public final class CosmeticKorbloxLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "dynamic/korblox_leg");
    private static final int FULL_BRIGHT = 0xF000F0;
    private static RenderType base;
    private static RenderType glow;

    public CosmeticKorbloxLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    /** How much of this entity's head to hide, as a {@link HeadlessKorblox} level. */
    public static int headLevel(Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(entity instanceof Player) || minecraft.player == null) {
            return HeadlessKorblox.HEAD_SHOWN;
        }
        return Recte.modules().get(HeadlessKorblox.class).headLevel(entity == minecraft.player, entity.isSpectator());
    }

    /** The render state's entity, or null if the level no longer has it. */
    public static Entity entity(AvatarRenderState state) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? null : minecraft.level.getEntity(state.id);
    }

    public static boolean spikesRightLeg(Entity entity) {
        return entity instanceof Player && Minecraft.getInstance().player != null
                && Recte.modules().get(HeadlessKorblox.class).spikesRightLeg(entity == Minecraft.getInstance().player,
                entity.isSpectator());
    }

    public static boolean spikesLeftLeg(Entity entity) {
        return entity instanceof Player && Minecraft.getInstance().player != null
                && Recte.modules().get(HeadlessKorblox.class).spikesLeftLeg(entity == Minecraft.getInstance().player,
                entity.isSpectator());
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Entity entity = entity(state);
        if (state.isInvisible || state.isSpectator || entity == null) {
            return;
        }
        boolean right = spikesRightLeg(entity);
        boolean left = spikesLeftLeg(entity);
        if (!right && !left) {
            return;
        }
        if (base == null) {
            createTypes();
        }
        HeadlessKorblox korblox = Recte.modules().get(HeadlessKorblox.class);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        if (right) {
            submitLeg(poseStack, collector, korblox, getParentModel().rightLeg, false, light, overlay);
        }
        if (left) {
            submitLeg(poseStack, collector, korblox, getParentModel().leftLeg, true, light, overlay);
        }
    }

    private static void submitLeg(PoseStack poseStack, SubmitNodeCollector collector, HeadlessKorblox korblox,
                                  ModelPart leg, boolean leftLeg, int light, int overlay) {
        poseStack.pushPose();
        leg.translateAndRotate(poseStack);
        collector.submitCustomGeometry(poseStack, base, (pose, consumer) ->
                korblox.emitSpike(sink(pose, consumer, light, overlay), leftLeg, false));
        if (korblox.glows()) {
            // Light added over the lit bone; it ignores world light, so the point glows in the dark.
            collector.order(1).submitCustomGeometry(poseStack, glow, (pose, consumer) ->
                    korblox.emitSpike(sink(pose, consumer, FULL_BRIGHT, OverlayTexture.NO_OVERLAY), leftLeg, true));
        }
        poseStack.popPose();
    }

    private static LitQuadSink sink(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay) {
        return (x, y, z, u, v, argb, nx, ny, nz) -> consumer.addVertex(pose, x, y, z).setColor(argb).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** Uploads the generated texture once; it lives until the game closes. */
    private static void createTypes() {
        int[] pixels = KorbloxLeg.texture();
        NativeImage image = new NativeImage(KorbloxLeg.TEXTURE_SIZE, KorbloxLeg.TEXTURE_SIZE, false);
        for (int y = 0; y < KorbloxLeg.TEXTURE_SIZE; y++) {
            for (int x = 0; x < KorbloxLeg.TEXTURE_SIZE; x++) {
                image.setPixel(x, y, pixels[y * KorbloxLeg.TEXTURE_SIZE + x]);
            }
        }
        Minecraft.getInstance().getTextureManager().register(TEXTURE,
                new DynamicTexture(() -> "Recte Korblox leg", image));
        base = RenderTypes.entityCutout(TEXTURE);
        glow = RenderType.create("recte_korblox_glow", RenderSetup.builder(RenderPipelines.register(
                RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                        .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/korblox_glow"))
                        .withVertexShader("core/entity")
                        .withFragmentShader("core/entity")
                        .withShaderDefine("EMISSIVE")
                        .withShaderDefine("NO_OVERLAY")
                        .withShaderDefine("NO_CARDINAL_LIGHTING")
                        .withSampler("Sampler0")
                        .withBlend(BlendFunction.ADDITIVE)
                        .withDepthWrite(false)
                        .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS)
                        .build()))
                .withTexture("Sampler0", TEXTURE).createRenderSetup());
    }
}
