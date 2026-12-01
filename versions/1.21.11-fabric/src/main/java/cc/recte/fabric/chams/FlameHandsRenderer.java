package cc.recte.fabric.chams;

import cc.recte.Recte;
import cc.recte.module.impl.FlameHands;
import cc.recte.module.impl.chams.FlameSprites;
import cc.recte.module.impl.chams.SpriteBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;


/**
 * Flame Hands on 1.21.11. Each hand's flames are submitted where the hand is, after the hand's own geometry, as
 * view-space quads under a pose that undoes the hand pass's model-view.
 */
public final class FlameHandsRenderer {
    private static final Identifier BLOOM_SPRITE = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "chams/flame_bloom");
    private static final Identifier GLOW_SPRITE = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "chams/flame_glow");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/flame_hands"))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                    .build());
    private static final RenderType BLOOM = type("bloom", BLOOM_SPRITE);
    private static final RenderType GLOW = type("glow", GLOW_SPRITE);
    /** The hand order after the hands' own geometry. */
    private static final int ORDER = 2;
    private static final float[] MODEL_VIEW = new float[16];
    private static boolean spritesLoaded;

    private FlameHandsRenderer() {
    }

    /** Before the hands: drops the flames after a world change or a teleport. */
    public static void begin() {
        FlameHands flames = FlameHands.enabled();
        LocalPlayer player = Minecraft.getInstance().player;
        if (flames != null) {
            flames.sync(Minecraft.getInstance().level, player, player.getX(), player.getY(), player.getZ());
        }
    }

    /** Where a hand is drawn, with the hand's frame on top of the pose stack. */
    /** Where an arm is drawn in the player model's frame: {@link #emit} from that arm's fist. */
    public static void emitFromFist(PoseStack poseStack, SubmitNodeCollector collector, boolean leftArm,
                                    boolean mainArm, boolean holding) {
        poseStack.pushPose();
        poseStack.translate(leftArm ? FlameHands.FIST_X : -FlameHands.FIST_X, FlameHands.FIST_Y, 0);
        emit(poseStack, collector, leftArm, mainArm, holding);
        poseStack.popPose();
    }

    public static void emit(PoseStack poseStack, SubmitNodeCollector collector, boolean leftArm, boolean mainArm,
                            boolean holding) {
        FlameHands flames = FlameHands.enabled();
        if (flames == null) {
            return;
        }
        loadSprites();
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        Matrix4f viewOf = new Matrix4f(RenderSystem.getModelViewMatrix());
        new Matrix4f(viewOf).mul(poseStack.last().pose()).get(MODEL_VIEW);
        Vec3 motion = mc.player.getDeltaMovement();
        Vector3f velocity = new Vector3f((float) motion.x, (float) motion.y, (float) motion.z)
                .rotate(new Quaternionf(camera.rotation()).conjugate());
        SpriteBuffer quads = new SpriteBuffer();
        flames.drawHand(leftArm, mainArm, holding, MODEL_VIEW, System.nanoTime() / 1e9, camera.yRot(), camera.xRot(),
                velocity.x, velocity.y, velocity.z, quads);
        if (quads.vertexCount() == 0) {
            return;
        }
        PoseStack fromView = new PoseStack();
        fromView.last().pose().set(viewOf).invert();
        collector.order(ORDER).submitCustomGeometry(fromView, flames.glowSprite() ? GLOW : BLOOM, (pose, buffer) -> {
            float[] v = quads.vertices();
            for (int i = 0; i < quads.vertexCount(); i++) {
                buffer.addVertex(pose, v[i * 5], v[i * 5 + 1], v[i * 5 + 2]).setUv(v[i * 5 + 3], v[i * 5 + 4])
                        .setColor(quads.color(i));
            }
        });
    }

    private static void loadSprites() {
        if (spritesLoaded) {
            return;
        }
        spritesLoaded = true;
        register(BLOOM_SPRITE, "Recte flame bloom", FlameSprites.bloom(), FlameSprites.BLOOM_SIZE);
        register(GLOW_SPRITE, "Recte flame glow", FlameSprites.glow(), FlameSprites.GLOW_SIZE);
    }

    private static void register(Identifier id, String label, int[] argb, int size) {
        NativeImage image = new NativeImage(size, size, false);
        for (int i = 0; i < argb.length; i++) {
            image.setPixel(i % size, i / size, argb[i]);
        }
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> label, image) {
            {
                // Soft sprites scale up a long way, so they are filtered rather than drawn in texel blocks.
                sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            }
        });
    }

    private static RenderType type(String name, Identifier sprite) {
        return RenderType.create(Recte.MOD_ID + "_flame_hands_" + name,
                RenderSetup.builder(PIPELINE).withTexture("Sampler0", sprite)
                        .bufferSize(RenderType.SMALL_BUFFER_SIZE).createRenderSetup());
    }
}
