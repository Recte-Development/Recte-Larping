package cc.recte.fabric.lyrics;

import cc.recte.Recte;
import cc.recte.fabric.mixin.module.lyrics.GameRendererAccessor;
import cc.recte.font.Page;
import cc.recte.module.impl.WorldLyrics;
import cc.recte.module.impl.lyrics.LyricsFrame;
import cc.recte.module.impl.lyrics.LyricsWorld;
import cc.recte.module.impl.lyrics.TextMesh;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.lwjgl.system.MemoryUtil;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

/** Draws World Lyrics at the end of the main world pass, before particles and the hand. */
public final class LyricsRenderer {
    private static final LyricsFrame FRAME = new LyricsFrame();
    private static final LyricsWorld BLOCKS = LyricsRenderer::blockDistance;
    /** Indexed by {@link #pipelineIndex}: text or glow, with or without depth testing. */
    private static final RenderPipeline[] PIPELINES = new RenderPipeline[4];
    private static final Map<Page, PageTexture> PAGES = new IdentityHashMap<>();

    static {
        for (TextMesh.Layer layer : TextMesh.Layer.values()) {
            for (boolean throughWalls : new boolean[] {false, true}) {
                String name = "lyrics_" + layer.name().toLowerCase(Locale.ROOT)
                        + (throughWalls ? "_through_walls" : "");
                RenderPipeline.Builder pipeline = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                        .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/" + name))
                        .withVertexShader("core/position_tex_color")
                        .withFragmentShader("core/position_tex_color")
                        .withSampler("Sampler0")
                        .withBlend(layer == TextMesh.Layer.GLOW ? BlendFunction.LIGHTNING : BlendFunction.TRANSLUCENT)
                        .withDepthWrite(false)
                        .withCull(false)
                        .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS);
                if (throughWalls) {
                    pipeline.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST);
                }
                PIPELINES[pipelineIndex(layer, throughWalls)] = pipeline.build();
            }
        }
    }

    private LyricsRenderer() {
    }

    /** Once, when the client starts. */
    public static void register() {
        WorldRenderEvents.END_MAIN.register(LyricsRenderer::render);
    }

    /** Vertices are relative to the camera; the pass's model-view holds only the camera rotation. */
    private static void render(WorldRenderContext context) {
        WorldLyrics lyrics = WorldLyrics.active();
        Minecraft mc = Minecraft.getInstance();
        if (lyrics == null || mc.level == null || mc.player == null) {
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        FRAME.cameraX = eye.x;
        FRAME.cameraY = eye.y;
        FRAME.cameraZ = eye.z;
        FRAME.rotation(camera.yRot(), camera.xRot());
        float fov = ((GameRendererAccessor) mc.gameRenderer)
                .recte$lyrics$fov(camera, camera.getPartialTickTime(), true);
        Window window = mc.getWindow();
        FRAME.tanHalfFovY = Math.tan(Math.toRadians(fov) / 2);
        FRAME.tanHalfFovX = FRAME.tanHalfFovY * window.getWidth() / Math.max(1, window.getHeight());
        FRAME.paused = mc.isPaused();
        FRAME.alive = mc.player.isAlive();
        FRAME.world = mc.level;
        FRAME.player = mc.player;
        TextMesh mesh = lyrics.frame(FRAME, BLOCKS);
        if (mesh != null) {
            MultiBufferSource consumers = context.consumers();
            drawLayer(consumers, mesh, TextMesh.Layer.TEXT);
            drawLayer(consumers, mesh, TextMesh.Layer.GLOW);
        }
    }

    private static double blockDistance(double x, double y, double z, double dx, double dy, double dz, double max) {
        ClientLevel level = Minecraft.getInstance().level;
        Vec3 from = new Vec3(x, y, z);
        Vec3 to = new Vec3(x + dx * max, y + dy * max, z + dz * max);
        if (!isLoaded(level, from) || !isLoaded(level, to)) {
            return Double.NaN;
        }
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
        boolean blocked = hit.getType() == HitResult.Type.BLOCK && !hit.isInside();
        return blocked ? from.distanceTo(hit.getLocation()) : Double.NaN;
    }

    private static boolean isLoaded(ClientLevel level, Vec3 point) {
        return level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(point.x),
                SectionPos.blockToSectionCoord(point.z));
    }

    private static void drawLayer(MultiBufferSource consumers, TextMesh mesh, TextMesh.Layer layer) {
        TextMesh.Buffer quads = mesh.buffer(layer);
        int page = -1;
        VertexConsumer buffer = null;
        for (int i = 0; i < quads.vertexCount(); i++) {
            if (quads.page(i) != page) {
                page = quads.page(i);
                buffer = consumers.getBuffer(pageTexture(mesh.atlas().page(page)).type(layer, mesh.throughWalls()));
            }
            buffer.addVertex(quads.x(i), quads.y(i), quads.z(i)).setUv(quads.u(i), quads.v(i)).setColor(quads.color(i));
        }
    }

    private static int pipelineIndex(TextMesh.Layer layer, boolean throughWalls) {
        return layer.ordinal() * 2 + (throughWalls ? 1 : 0);
    }

    /** The page as a registered texture holding every glyph looked up so far. */
    private static PageTexture pageTexture(Page page) {
        PageTexture texture = PAGES.computeIfAbsent(page, PageTexture::new);
        int version = page.version();
        if (texture.uploadedVersion != version) {
            NativeImage pixels = texture.texture.getPixels();
            // Page texels are white, so their ARGB ints read the same as the ABGR ints NativeImage stores.
            MemoryUtil.memIntBuffer(pixels.getPointer(), page.width() * page.height()).put(page.argb());
            texture.texture.upload();
            texture.uploadedVersion = version;
        }
        return texture;
    }

    private static GpuSampler linearSampler() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    private static final class PageTexture {
        final DynamicTexture texture;
        final RenderType[] types = new RenderType[PIPELINES.length];
        int uploadedVersion = -1;

        PageTexture(Page page) {
            int index = PAGES.size();
            Identifier id = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "lyrics/font_page_" + index);
            texture = new DynamicTexture(() -> "Recte lyrics font page " + index, page.width(), page.height(), false);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            for (int i = 0; i < PIPELINES.length; i++) {
                RenderSetup setup = RenderSetup.builder(PIPELINES[i])
                        .withTexture("Sampler0", id, LyricsRenderer::linearSampler)
                        .bufferSize(RenderType.SMALL_BUFFER_SIZE)
                        .createRenderSetup();
                types[i] = RenderType.create(Recte.MOD_ID + "_lyrics_" + index + "_" + i, setup);
            }
        }

        RenderType type(TextMesh.Layer layer, boolean throughWalls) {
            return types[pipelineIndex(layer, throughWalls)];
        }
    }
}
