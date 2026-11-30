package cc.recte.fabric.terrain;

import cc.recte.Recte;
import cc.recte.fabric.mixin.module.terrain.GlBufferAccessor;
import cc.recte.module.impl.RealisticWater;
import cc.recte.module.impl.SnowGround;
import cc.recte.module.impl.WetGround;
import cc.recte.module.impl.terrain.MaterialBlock;
import cc.recte.module.impl.terrain.TerrainFrame;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.module.impl.terrain.TerrainMaterials.Material;
import cc.recte.module.impl.terrain.VolumetricWater;
import cc.recte.module.impl.world.EnabledModules;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Draws the terrain materials on 1.21.11. With vanilla chunk rendering, chunk layers draw through material variants
 * of the terrain pipelines; with Sodium, Wet Ground and Snow Ground draw through a variant of Sodium's program
 * ({@link SodiumTerrain}) and the other materials fall back; with Iris installed, every material falls back.
 * Full-screen passes add Wet Ground's reflections, Volumetric droplets and the underwater grade. Snowfall draws in
 * all of these cases.
 */
public final class TerrainRenderer {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final Map<RenderPipeline, RenderPipeline> MATERIALS = new IdentityHashMap<>();
    private static final Map<RenderPipeline, RenderPipeline> DECODERS = new IdentityHashMap<>();
    private static final RenderPipeline WET_REFLECTION = screenPass("wet_reflection");
    private static final RenderPipeline UNDERWATER = screenPass("underwater");
    private static final MaterialBlock BLOCK = new MaterialBlock();
    private static final TerrainFrame FRAME = new TerrainFrame();
    private static final SceneCopy SCENE = new SceneCopy();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final ByteBuffer UPLOAD = ByteBuffer.allocateDirect(MaterialBlock.BYTES).order(ByteOrder.nativeOrder());
    private static boolean vanillaChunks;
    private static GpuBuffer uniforms;
    private static boolean prepared;
    private static Object lastLevel;

    private TerrainRenderer() {
    }

    /** Once, when the client starts. */
    public static void register() {
        FabricLoader loader = FabricLoader.getInstance();
        boolean sodium = loader.isModLoaded("sodium");
        boolean iris = loader.isModLoaded("iris");
        vanillaChunks = !sodium && !iris;
        if (iris) {
            LOGGER.warn("Iris is installed; terrain materials keep its output, Snow Ground still snows");
            TerrainMaterials.setSupported();
        } else if (sodium) {
            boolean variant = SodiumTerrain.isSupported();
            LOGGER.info("Sodium {} is installed; Wet Ground and Snow Ground {}", SodiumTerrain.version(),
                    variant ? "draw through a variant of its chunk program" : "keep its output");
            if (variant) {
                TerrainMaterials.setSupported(Material.WET, Material.SNOW);
            } else {
                TerrainMaterials.setSupported();
            }
        }
        WorldRenderEvents.START_MAIN.register(context -> prepare(context.worldState()));
        WorldRenderEvents.AFTER_ENTITIES.register(context -> drawWetReflection());
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> captureForWater());
        WorldRenderEvents.END_MAIN.register(context -> {
            Snowfall.draw(context.consumers());
            drawDroplets();
            drawUnderwater();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> release());
    }

    /** At the start of LevelRenderer.renderLevel: the camera rotation and projection of this frame. */
    public static void beginFrame(Matrix4f view, Matrix4f projection) {
        VIEW.set(view);
        PROJECTION.set(projection);
    }

    /** After shaders reload: compiled variants are stale and a failed stage may work again. */
    public static void onShadersReloaded() {
        MATERIALS.clear();
        DECODERS.clear();
        SodiumTerrain.reset();
        TerrainMaterials.retry();
    }

    /** The material parameters for this frame, or null when none were prepared. */
    static GpuBuffer uniforms() {
        return prepared ? uniforms : null;
    }

    static int uniformsHandle() {
        return ((GlBufferAccessor) uniforms).recte$terrain$handle();
    }

    private static void prepare(LevelRenderState state) {
        prepared = false;
        SCENE.captured = false;
        Minecraft mc = Minecraft.getInstance();
        if (lastLevel != mc.level) {
            release();
            lastLevel = mc.level;
        }
        SnowGround snow = EnabledModules.get(SnowGround.class);
        Camera camera = mc.gameRenderer.getMainCamera();
        if (snow != null && mc.player != null) {
            float partialTicks = camera.getPartialTickTime();
            Vec3 feet = mc.player.getEyePosition(partialTicks).subtract(0, mc.player.getEyeHeight(), 0);
            Vec3 eye = state.cameraRenderState.pos;
            snow.prepareFrame(feet.x, feet.y, feet.z, eye.x, eye.y, eye.z, partialTicks);
        }
        if (!TerrainMaterials.anyModuleOn() || TerrainMaterials.hasFailed() || !anyAvailable()) {
            return;
        }
        try {
            if (uniforms == null) {
                uniforms = RenderSystem.getDevice().createBuffer(() -> "Recte terrain materials",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, MaterialBlock.BYTES);
                compile(WET_REFLECTION);
                if (vanillaChunks) {
                    compile(UNDERWATER);
                }
            }
            Vec3 eye = state.cameraRenderState.pos;
            FRAME.seconds = TerrainMaterials.seconds();
            FRAME.rain = state.weatherRenderState.intensity;
            FRAME.sunAngle = state.skyRenderState.sunAngle;
            FRAME.skyColor = state.skyRenderState.skyColor & 0xFFFFFF;
            FRAME.cameraX = eye.x;
            FRAME.cameraY = eye.y;
            FRAME.cameraZ = eye.z;
            Matrix4f viewProjection = new Matrix4f(PROJECTION).mul(VIEW);
            viewProjection.get(FRAME.viewProjection);
            viewProjection.invert().get(FRAME.inverseViewProjection);
            FRAME.sceneCaptured = false;
            FRAME.cameraInWater = camera.getFluidInCamera() == FogType.WATER;
            BLOCK.update(FRAME);
            upload();
            prepared = true;
        } catch (RuntimeException e) {
            TerrainMaterials.fail("prepare", e);
            release();
        }
    }

    /** The pipeline a chunk layer draws with: its material variant, a decoder for tagged meshes, or itself. */
    public static RenderPipeline chunkPipeline(RenderPipeline pipeline) {
        if (!vanillaChunks || pipeline != RenderPipelines.SOLID_TERRAIN && pipeline != RenderPipelines.CUTOUT_TERRAIN
                && pipeline != RenderPipelines.TRANSLUCENT_TERRAIN) {
            return pipeline;
        }
        try {
            if (prepared && (pipeline != RenderPipelines.TRANSLUCENT_TERRAIN
                    || SCENE.captured && TerrainMaterials.active(Material.WATER))) {
                return MATERIALS.computeIfAbsent(pipeline, TerrainRenderer::material);
            }
            // Meshes tagged before a module turned off keep drawing until their rebuild completes.
            RenderPipeline decoder = DECODERS.get(pipeline);
            if (decoder == null && prepared) {
                decoder = DECODERS.computeIfAbsent(pipeline, TerrainRenderer::decoder);
            }
            return decoder != null ? decoder : pipeline;
        } catch (RuntimeException e) {
            TerrainMaterials.fail("compile " + pipeline.getLocation(), e);
            return pipeline;
        }
    }

    /** Binds the material parameters and, for water, the scene copy after a chunk layer set its pipeline. */
    public static void bindChunkMaterial(RenderPass pass, RenderPipeline pipeline) {
        if (!MATERIALS.containsValue(pipeline)) {
            return;
        }
        pass.setUniform("RecteMaterial", uniforms);
        if (pipeline == MATERIALS.get(RenderPipelines.TRANSLUCENT_TERRAIN)) {
            pass.bindTexture("SceneColor", SCENE.colorView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.bindTexture("SceneDepth", SCENE.depthView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        }
    }

    /** Snowfall shows, so the world's own rain and snow stay hidden. */
    public static boolean hidesWeather() {
        SnowGround snow = EnabledModules.get(SnowGround.class);
        return snow != null && snow.snowfallVisible();
    }

    /** The underwater grade replaces vanilla's water overlay this frame. */
    public static boolean drawsUnderwater() {
        RealisticWater water = EnabledModules.get(RealisticWater.class);
        return prepared && vanillaChunks && water != null && water.underwater()
                && TerrainMaterials.available(Material.WATER);
    }

    /** ClientLevel.sendBlockUpdated: feeds Realistic Water's Volumetric option. */
    public static void onBlockChanged(BlockPos pos, BlockState before, BlockState after) {
        RealisticWater water = EnabledModules.get(RealisticWater.class);
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (water == null || !water.volumetricActive() || mc.level == null || player == null
                || player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 49) {
            return;
        }
        VolumetricWater.Change change = new VolumetricWater.Change();
        change.oldAir = before.isAir();
        change.oldWater = before.getFluidState().is(FluidTags.WATER);
        change.oldSource = before.getFluidState().isSource();
        change.newAir = after.isAir();
        change.newWater = after.getFluidState().is(FluidTags.WATER);
        change.newSource = after.getFluidState().isSource();
        for (Direction direction : Direction.values()) {
            if (mc.level.getFluidState(pos.relative(direction)).is(FluidTags.WATER)) {
                change.waterBeside = true;
                break;
            }
        }
        boolean bucket = player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.WATER_BUCKET)
                || player.getItemInHand(InteractionHand.OFF_HAND).is(Items.WATER_BUCKET)
                || player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BUCKET)
                || player.getItemInHand(InteractionHand.OFF_HAND).is(Items.BUCKET);
        boolean aimed = mc.hitResult instanceof BlockHitResult hit
                && (pos.equals(hit.getBlockPos()) || pos.equals(hit.getBlockPos().relative(hit.getDirection())));
        change.bucketPour = bucket && aimed && mc.options.keyUse.isDown();
        water.droplets().onBlockChange(new FabricTerrainWorld(), pos.getX(), pos.getY(), pos.getZ(), change);
    }

    private static boolean anyAvailable() {
        for (Material material : Material.values()) {
            if (TerrainMaterials.available(material)) {
                return true;
            }
        }
        return false;
    }

    private static void captureForWater() {
        if (!prepared || !vanillaChunks || !TerrainMaterials.active(Material.WATER)) {
            return;
        }
        try {
            capture();
        } catch (RuntimeException e) {
            TerrainMaterials.fail("capture scene for water", e);
        }
    }

    private static void drawWetReflection() {
        WetGround wet = EnabledModules.get(WetGround.class);
        if (!prepared || wet == null || !wet.worldReflections() || !TerrainMaterials.available(Material.WET)) {
            return;
        }
        try {
            capture();
            drawScreenPass(WET_REFLECTION);
        } catch (RuntimeException e) {
            TerrainMaterials.fail("wet reflection", e);
        }
    }

    private static void drawUnderwater() {
        if (!drawsUnderwater() || Minecraft.getInstance().gameRenderer.getMainCamera().getFluidInCamera() != FogType.WATER) {
            return;
        }
        try {
            capture();
            drawScreenPass(UNDERWATER);
        } catch (RuntimeException e) {
            TerrainMaterials.fail("underwater", e);
        }
    }

    private static void drawDroplets() {
        RealisticWater water = EnabledModules.get(RealisticWater.class);
        if (!prepared || !vanillaChunks || water == null || !water.volumetricActive() || water.droplets().count() == 0) {
            return;
        }
        try {
            capture();
            Droplets.draw(water.droplets(), SCENE, uniforms, VIEW);
        } catch (RuntimeException e) {
            TerrainMaterials.fail("volumetric surface", e);
        }
    }

    /** Copies the main target for passes that read the scene, and tells the shaders it is there. */
    private static void capture() {
        SCENE.copy(Minecraft.getInstance().getMainRenderTarget());
        BLOCK.setSceneCaptured(true);
        upload();
    }

    private static void upload() {
        UPLOAD.clear();
        UPLOAD.asFloatBuffer().put(BLOCK.values());
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniforms.slice(), UPLOAD);
    }

    private static void drawScreenPass(RenderPipeline pipeline) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass pass = encoder.createRenderPass(() -> "Recte " + pipeline.getLocation(),
                main.getColorTextureView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setUniform("RecteMaterial", uniforms);
            pass.bindTexture("SceneColor", SCENE.colorView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.bindTexture("SceneDepth", SCENE.depthView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(0, 3);
        }
    }

    private static RenderPipeline material(RenderPipeline source) {
        boolean water = source == RenderPipelines.TRANSLUCENT_TERRAIN;
        RenderPipeline.Builder builder = terrainLike(source)
                .withLocation(id("pipeline/terrain/" + source.getLocation().getPath()))
                .withVertexShader(id("terrain/terrain"))
                .withFragmentShader(id("terrain/terrain"))
                .withUniform("RecteMaterial", UniformType.UNIFORM_BUFFER);
        if (water) {
            builder.withSampler("SceneColor").withSampler("SceneDepth").withShaderDefine("RECTE_WATER");
        }
        return compile(builder.build());
    }

    private static RenderPipeline decoder(RenderPipeline source) {
        return compile(terrainLike(source)
                .withLocation(id("pipeline/terrain/decode/" + source.getLocation().getPath()))
                .withVertexShader(id("terrain/terrain_decode"))
                .build());
    }

    /** A builder with what the vanilla terrain pipelines differ in: their alpha cutoff and blending. */
    private static RenderPipeline.Builder terrainLike(RenderPipeline source) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.TERRAIN_SNIPPET);
        source.getShaderDefines().values().forEach((name, value) -> builder.withShaderDefine(name, Float.parseFloat(value)));
        source.getShaderDefines().flags().forEach(builder::withShaderDefine);
        source.getBlendFunction().ifPresent(builder::withBlend);
        return builder;
    }

    private static RenderPipeline compile(RenderPipeline pipeline) {
        if (!RenderSystem.getDevice().precompilePipeline(pipeline).isValid()) {
            throw new IllegalStateException("Shaders of " + pipeline.getLocation() + " did not compile; see the log above");
        }
        return pipeline;
    }

    private static RenderPipeline screenPass(String name) {
        return RenderPipeline.builder()
                .withLocation(id("pipeline/terrain/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(id("terrain/" + name))
                .withUniform("RecteMaterial", UniformType.UNIFORM_BUFFER)
                .withSampler("SceneColor")
                .withSampler("SceneDepth")
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .build();
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Recte.MOD_ID, path);
    }

    private static void release() {
        prepared = false;
        if (uniforms != null) {
            uniforms.close();
            uniforms = null;
        }
        SCENE.close();
        Droplets.close();
        BLOCK.reset();
    }
}
