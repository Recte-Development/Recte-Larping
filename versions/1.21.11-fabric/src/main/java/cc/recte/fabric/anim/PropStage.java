package cc.recte.fabric.anim;

import cc.recte.Recte;
import cc.recte.module.impl.Emotes;
import cc.recte.module.impl.Yart;
import cc.recte.module.impl.anim.PropFrame;
import cc.recte.module.impl.anim.PropScene;
import cc.recte.module.impl.anim.WorldProps;
import cc.recte.module.impl.anim.YartSmoke;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.HashMap;
import java.util.Map;

/** Draws the emote props that stand in the world and Yart's smoke at the end of the main world pass. */
public final class PropStage {
    private static final PropFrame FRAME = new PropFrame();
    private static final PropScene SCENE = new PropScene();
    private static final YartSmoke SMOKE = new YartSmoke();
    private static final Map<String, RenderType> SOLID = new HashMap<String, RenderType>();
    private static final RenderPipeline SOLID_PIPELINE = RenderPipeline.builder(
                    RenderPipelines.MATRICES_PROJECTION_SNIPPET)
            .withLocation(id("pipeline/emote_props"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withSampler("Sampler0")
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.TRIANGLES)
            .build();
    private static final RenderType SHAPES = RenderType.create(Recte.MOD_ID + "_emote_prop_shapes",
            RenderSetup.builder(RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                            .withLocation(id("pipeline/emote_prop_shapes"))
                            .withVertexShader("core/position_color")
                            .withFragmentShader("core/position_color")
                            .withBlend(BlendFunction.TRANSLUCENT)
                            .withDepthWrite(false)
                            .withCull(false)
                            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
                            .build())
                    .bufferSize(RenderType.SMALL_BUFFER_SIZE)
                    .createRenderSetup());
    private static final RenderType SPRITES = sprites("emote_prop_sprites", BlendFunction.TRANSLUCENT);
    private static final RenderType GLOWS = sprites("emote_prop_glows", BlendFunction.LIGHTNING);

    private PropStage() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Recte.MOD_ID, path);
    }

    private static RenderType sprites(String name, BlendFunction blend) {
        return RenderType.create(Recte.MOD_ID + "_" + name,
                RenderSetup.builder(RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                                .withLocation(id("pipeline/" + name))
                                .withVertexShader("core/position_tex_color")
                                .withFragmentShader("core/position_tex_color")
                                .withSampler("Sampler0")
                                .withBlend(blend)
                                .withDepthWrite(false)
                                .withCull(false)
                                .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                                .build())
                        .withTexture("Sampler0", id(PropScene.SPRITE_ATLAS))
                        .bufferSize(RenderType.SMALL_BUFFER_SIZE)
                        .createRenderSetup());
    }

    private static RenderType solid(String texture) {
        RenderType type = SOLID.get(texture);
        if (type == null) {
            type = RenderType.create(Recte.MOD_ID + "_emote_prop_" + SOLID.size(),
                    RenderSetup.builder(SOLID_PIPELINE).withTexture("Sampler0", id(texture)).createRenderSetup());
            SOLID.put(texture, type);
        }
        return type;
    }

    /** Once, when the client starts. */
    public static void register() {
        WorldRenderEvents.END_MAIN.register(PropStage::render);
    }

    private static void render(WorldRenderContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        Emotes emotes = Recte.modules().get(Emotes.class);
        Yart yart = Recte.modules().get(Yart.class);
        SCENE.clear();
        if (player == null || level == null) {
            FRAME.world = null;
            SMOKE.build(yart, FRAME, SCENE);
            return;
        }
        Camera camera = minecraft.gameRenderer.getMainCamera();
        float pt = camera.getPartialTickTime();
        Vec3 eye = camera.position();
        Vector3fc left = camera.leftVector();
        Vector3fc up = camera.upVector();
        Vec3 feet = player.getPosition(pt);
        FRAME.cameraX = eye.x;
        FRAME.cameraY = eye.y;
        FRAME.cameraZ = eye.z;
        FRAME.rightX = -left.x();
        FRAME.rightY = -left.y();
        FRAME.rightZ = -left.z();
        FRAME.upX = up.x();
        FRAME.upY = up.y();
        FRAME.upZ = up.z();
        FRAME.partialTicks = pt;
        FRAME.feetX = feet.x;
        FRAME.feetY = feet.y;
        FRAME.feetZ = feet.z;
        FRAME.avatarScale = player.getScale();
        FRAME.headYaw = Mth.rotLerp(pt, player.yHeadRotO, player.getYHeadRot());
        FRAME.crouching = player.isCrouching();
        FRAME.firstPerson = minecraft.options.getCameraType().isFirstPerson() && camera.entity() == player;
        FRAME.world = level;
        FRAME.gameTime = level.getGameTime() + pt;
        FRAME.light = (x, y, z) -> level.getRawBrightness(BlockPos.containing(x, y, z), level.getSkyDarken());
        WorldProps.build(emotes, FRAME, SCENE);
        SMOKE.build(yart, FRAME, SCENE);
        if (!SCENE.isEmpty()) {
            draw(context.consumers());
        }
    }

    private static void draw(MultiBufferSource consumers) {
        for (Map.Entry<String, PropScene.Vertices> entry : SCENE.solids()) {
            if (entry.getValue().count() > 0) {
                textured(consumers.getBuffer(solid(entry.getKey())), entry.getValue());
            }
        }
        PropScene.Vertices shapes = SCENE.shapes();
        if (shapes.count() > 0) {
            VertexConsumer buffer = consumers.getBuffer(SHAPES);
            for (int i = 0; i < shapes.count(); i++) {
                buffer.addVertex(shapes.x(i), shapes.y(i), shapes.z(i)).setColor(shapes.color(i));
            }
        }
        if (SCENE.sprites().count() > 0) {
            textured(consumers.getBuffer(SPRITES), SCENE.sprites());
        }
        if (SCENE.glows().count() > 0) {
            textured(consumers.getBuffer(GLOWS), SCENE.glows());
        }
    }

    private static void textured(VertexConsumer buffer, PropScene.Vertices vertices) {
        for (int i = 0; i < vertices.count(); i++) {
            buffer.addVertex(vertices.x(i), vertices.y(i), vertices.z(i))
                    .setUv(vertices.u(i), vertices.v(i))
                    .setColor(vertices.color(i));
        }
    }
}
