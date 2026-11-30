package cc.recte.forge.terrain;

import cc.recte.Recte;
import cc.recte.module.impl.RealisticWater;
import cc.recte.module.impl.SnowGround;
import cc.recte.module.impl.WetGround;
import cc.recte.module.impl.terrain.MaterialBlock;
import cc.recte.module.impl.terrain.TerrainFrame;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.module.impl.terrain.VolumetricWater;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.FullscreenQuad;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.vector.Matrix3f;
import org.lwjgl.util.vector.Matrix4f;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Draws the terrain materials on 1.8.9: GLSL 1.20 programs replace fixed-function shading around the chunk layer
 * draws, chunk meshes carry material tags in their vertex alpha (see {@link ChunkTagging}), and full-screen passes
 * read copies of the framebuffer for reflections, droplets and the underwater grade. GL state outside the layer
 * draws is saved and restored around each pass, as the Fog pass does.
 */
public final class TerrainRenderer {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final MaterialBlock BLOCK = new MaterialBlock();
    private static final TerrainFrame FRAME = new TerrainFrame();
    private static final SceneCopy SCENE = new SceneCopy();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer ROTATION = BufferUtils.createFloatBuffer(9);
    private static final FloatBuffer ROTATION_INVERSE = BufferUtils.createFloatBuffer(9);
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f MODEL_VIEW = new Matrix4f();
    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
    private static final float[] RIGHT = new float[3];
    private static final float[] UP = new float[3];
    /** Programs that already have this frame's material values. */
    private static final Set<LegacyProgram> CURRENT =
            Collections.newSetFromMap(new IdentityHashMap<LegacyProgram, Boolean>());
    private static LegacyProgram terrain;
    private static LegacyProgram water;
    private static LegacyProgram wetReflection;
    private static LegacyProgram underwater;
    private static LegacyProgram snowflakes;
    private static LegacyProgram dropletSurface;
    private static LegacyProgram dropletComposite;
    private static boolean programsTried;
    /** The frame's values are set; the materials themselves may still be off. */
    private static boolean framed;
    private static boolean prepared;
    private static double cameraX, cameraY, cameraZ;
    private static boolean cameraInWater;
    private static LegacyProgram layerProgram;
    private static boolean layerAlphaTest;
    private static Object lastWorld;
    private static boolean shaderPackChecked;
    private static Field shaderPackLoaded;

    private TerrainRenderer() {
    }

    /** Once the GL context exists. */
    public static void init() {
        updateAvailability();
    }

    /** After a resource reload, a failed stage may work again. */
    public static void onResourcesReloaded() {
        deletePrograms();
        TerrainMaterials.retry();
    }

    /** At "prepareterrain", with this frame's camera set up. */
    public static void prepare(float partialTicks) {
        framed = false;
        prepared = false;
        SCENE.captured = false;
        CURRENT.clear();
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.theWorld;
        Entity view = mc.getRenderViewEntity();
        if (world == null || view == null) {
            return;
        }
        if (world != lastWorld) {
            lastWorld = world;
            BLOCK.reset();
            SCENE.delete();
            Droplets.delete();
        }
        updateAvailability();
        Vec3 eye = ActiveRenderInfo.getPosition();
        cameraX = lerp(view.lastTickPosX, view.posX, partialTicks) + eye.xCoord;
        cameraY = lerp(view.lastTickPosY, view.posY, partialTicks) + eye.yCoord;
        cameraZ = lerp(view.lastTickPosZ, view.posZ, partialTicks) + eye.zCoord;
        cameraInWater = ActiveRenderInfo.getBlockAtEntityViewpoint(world, view, partialTicks).getMaterial()
                == Material.water;
        SnowGround snow = EnabledModules.get(SnowGround.class);
        EntityPlayerSP player = mc.thePlayer;
        if (snow != null && player != null) {
            snow.prepareFrame(lerp(player.lastTickPosX, player.posX, partialTicks),
                    lerp(player.lastTickPosY, player.posY, partialTicks),
                    lerp(player.lastTickPosZ, player.posZ, partialTicks), cameraX, cameraY, cameraZ, partialTicks);
        }
        boolean snowfall = snow != null && snow.snowfallActive();
        boolean materials = TerrainMaterials.anyModuleOn() && !TerrainMaterials.hasFailed() && anyAvailable();
        if (!snowfall && !materials || !OpenGlHelper.shadersSupported || !buildPrograms()) {
            return;
        }
        readMatrices();
        Vec3 sky = world.getSkyColor(view, partialTicks);
        FRAME.seconds = TerrainMaterials.seconds();
        FRAME.rain = world.getRainStrength(partialTicks);
        FRAME.sunAngle = world.getCelestialAngleRadians(partialTicks);
        FRAME.skyColor = channel(sky.xCoord) << 16 | channel(sky.yCoord) << 8 | channel(sky.zCoord);
        FRAME.cameraX = cameraX;
        FRAME.cameraY = cameraY;
        FRAME.cameraZ = cameraZ;
        FRAME.sceneCaptured = false;
        FRAME.cameraInWater = cameraInWater;
        BLOCK.update(FRAME);
        framed = true;
        prepared = materials;
    }

    /** Before a chunk layer draws: binds the material program for it, if it has one this frame. */
    public static void beginLayer(EnumWorldBlockLayer layer) {
        if (!prepared) {
            return;
        }
        boolean translucent = layer == EnumWorldBlockLayer.TRANSLUCENT;
        if (translucent && (!SCENE.captured || !TerrainMaterials.active(TerrainMaterials.Material.WATER))) {
            return;
        }
        LegacyProgram program = translucent ? water : terrain;
        use(program);
        layerAlphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        program.setFloat("AlphaCutoff", layerAlphaTest ? GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF) : -1f);
        program.setInt("FogMode", GL11.glIsEnabled(GL11.GL_FOG) ? GL11.glGetInteger(GL11.GL_FOG_MODE) : 0);
        // The program cuts at the layer's alpha test itself. Left on, the fixed-function test would also cut the
        // alpha it writes: clear water, and Wet Ground's puddle mask, which cutout layers test against 0.5.
        if (layerAlphaTest) {
            GlStateManager.disableAlpha();
        }
        if (translucent) {
            Framebuffer framebuffer = Minecraft.getMinecraft().getFramebuffer();
            program.setVec2("ScreenSize", framebuffer.framebufferWidth, framebuffer.framebufferHeight);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 2);
            GlStateManager.bindTexture(SCENE.color);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 3);
            GlStateManager.bindTexture(SCENE.depth);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        }
        layerProgram = program;
    }

    public static void endLayer() {
        if (layerProgram == null) {
            return;
        }
        GL20.glUseProgram(0);
        if (layerAlphaTest) {
            GlStateManager.enableAlpha();
        }
        layerProgram = null;
    }

    /** Right after opaque entities: Wet Ground's world reflections. */
    public static void afterEntities() {
        WetGround wet = EnabledModules.get(WetGround.class);
        if (!prepared || wet == null || !wet.worldReflections()
                || !TerrainMaterials.available(TerrainMaterials.Material.WET)) {
            return;
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT);
        try {
            capture();
            drawScreenPass(wetReflection);
        } catch (RuntimeException e) {
            TerrainMaterials.fail("wet reflection", e);
        } finally {
            GL20.glUseProgram(0);
            GL11.glPopAttrib();
        }
    }

    /** At "translucent": the scene the water material refracts and reflects. */
    public static void beforeTranslucent() {
        if (!prepared || !TerrainMaterials.active(TerrainMaterials.Material.WATER)) {
            return;
        }
        try {
            capture();
        } catch (RuntimeException e) {
            TerrainMaterials.fail("capture scene for water", e);
        }
    }

    /** After translucent terrain: snowfall, Volumetric droplets and the underwater grade. */
    public static void afterTranslucent(float partialTicks) {
        if (!framed) {
            return;
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT);
        try {
            SnowGround snow = EnabledModules.get(SnowGround.class);
            if (snow != null && snow.snowfallActive() && snow.simulation().visibleCount() > 0) {
                use(snowflakes);
                Snowfall.draw(snow.simulation(), cameraX, cameraY, cameraZ, RIGHT, UP);
                GL20.glUseProgram(0);
            }
            RealisticWater realisticWater = EnabledModules.get(RealisticWater.class);
            if (prepared && realisticWater != null && realisticWater.volumetricActive()
                    && realisticWater.droplets().count() > 0) {
                drawDroplets(realisticWater.droplets(), partialTicks);
            }
            if (drawsUnderwater() && cameraInWater) {
                capture();
                drawScreenPass(underwater);
            }
        } catch (RuntimeException e) {
            TerrainMaterials.fail("after translucent terrain", e);
        } finally {
            GL20.glUseProgram(0);
            GL11.glPopAttrib();
        }
    }

    /** Snowfall shows, so the world's own rain and snow stay hidden. */
    public static boolean hidesWeather() {
        SnowGround snow = EnabledModules.get(SnowGround.class);
        return framed && snow != null && snow.snowfallVisible();
    }

    /** The underwater grade replaces vanilla's water overlay this frame. */
    public static boolean drawsUnderwater() {
        RealisticWater water = EnabledModules.get(RealisticWater.class);
        return prepared && water != null && water.underwater()
                && TerrainMaterials.available(TerrainMaterials.Material.WATER);
    }

    /** A block of the client world changes: feeds Realistic Water's Volumetric option. */
    public static void onBlockChanged(WorldClient world, BlockPos pos, IBlockState before, IBlockState after) {
        RealisticWater realisticWater = EnabledModules.get(RealisticWater.class);
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.thePlayer;
        if (realisticWater == null || !realisticWater.volumetricActive() || player == null
                || player.getDistanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 49) {
            return;
        }
        VolumetricWater.Change change = new VolumetricWater.Change();
        change.oldAir = before.getBlock().getMaterial() == Material.air;
        change.oldWater = before.getBlock().getMaterial() == Material.water;
        change.oldSource = change.oldWater && isSource(before);
        change.newAir = after.getBlock().getMaterial() == Material.air;
        change.newWater = after.getBlock().getMaterial() == Material.water;
        change.newSource = change.newWater && isSource(after);
        for (EnumFacing facing : EnumFacing.values()) {
            if (world.getBlockState(pos.offset(facing)).getBlock().getMaterial() == Material.water) {
                change.waterBeside = true;
                break;
            }
        }
        ItemStack held = player.getHeldItem();
        boolean bucket = held != null && (held.getItem() == Items.water_bucket || held.getItem() == Items.bucket);
        MovingObjectPosition hit = mc.objectMouseOver;
        boolean aimed = hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                && (pos.equals(hit.getBlockPos()) || pos.equals(hit.getBlockPos().offset(hit.sideHit)));
        change.bucketPour = bucket && aimed && mc.gameSettings.keyBindUseItem.isKeyDown();
        realisticWater.droplets().onBlockChange(new ForgeTerrainWorld(), pos.getX(), pos.getY(), pos.getZ(), change);
    }

    private static boolean isSource(IBlockState state) {
        return state.getValue(BlockLiquid.LEVEL) == 0;
    }

    private static void drawDroplets(VolumetricWater droplets, float partialTicks) {
        capture();
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer framebuffer = mc.getFramebuffer();
        int width = framebuffer.framebufferWidth;
        int height = framebuffer.framebufferHeight;
        use(dropletSurface);
        dropletSurface.setVec3("CameraRight", RIGHT[0], RIGHT[1], RIGHT[2]);
        dropletSurface.setVec3("CameraUp", UP[0], UP[1], UP[2]);
        dropletSurface.setVec2("ScreenSize", width, height);
        Droplets.drawMask(droplets, dropletSurface, cameraX, cameraY, cameraZ, partialTicks, width, height, () -> {
            if (OpenGlHelper.isFramebufferEnabled()) {
                framebuffer.bindFramebuffer(false);
            } else {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, 0);
            }
        });
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        Droplets.bind(2, Droplets.mask());
        Droplets.bind(3, Droplets.maskDepth());
        use(dropletComposite);
        dropletComposite.setVec2("ScreenSize", width, height);
        drawScreenPass(dropletComposite);
    }

    /** Draws a full-screen pass over the scene from its copies; the caller saves GL state. */
    private static void drawScreenPass(LegacyProgram program) {
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_BLEND);
        Droplets.bind(0, SCENE.color);
        Droplets.bind(1, SCENE.depth);
        use(program);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
        GL20.glUseProgram(0);
    }

    /** Copies the scene for passes that read it, and tells the shaders it is there. */
    private static void capture() {
        Framebuffer framebuffer = Minecraft.getMinecraft().getFramebuffer();
        SCENE.copy(framebuffer.framebufferWidth, framebuffer.framebufferHeight);
        BLOCK.setSceneCaptured(true);
        CURRENT.clear();
    }

    /** Puts the program in use with this frame's material values. */
    private static void use(LegacyProgram program) {
        program.use();
        if (CURRENT.add(program)) {
            program.setMaterial(BLOCK.values());
            if (program == terrain || program == water) {
                program.setMat3("ViewRotation", ROTATION);
                program.setMat3("ViewRotationInverse", ROTATION_INVERSE);
            }
        }
    }

    private static boolean buildPrograms() {
        if (programsTried) {
            return terrain != null;
        }
        programsTried = true;
        try {
            terrain = LegacyProgram.build("terrain.vsh", "terrain.fsh", Collections.<String>emptyList());
            water = LegacyProgram.build("terrain.vsh", "terrain.fsh", Collections.singletonList("RECTE_WATER"));
            wetReflection = LegacyProgram.build(FullscreenQuad.LEGACY_VERTEX, "wet_reflection.fsh",
                    Collections.<String>emptyList());
            underwater = LegacyProgram.build(FullscreenQuad.LEGACY_VERTEX, "underwater.fsh",
                    Collections.<String>emptyList());
            snowflakes = LegacyProgram.build("snowflake.vsh", "snowflake.fsh", Collections.<String>emptyList());
            dropletSurface = LegacyProgram.build("droplet_surface.vsh", "droplet_surface.fsh",
                    Collections.<String>emptyList());
            dropletComposite = LegacyProgram.build(FullscreenQuad.LEGACY_VERTEX, "droplet_composite.fsh",
                    Collections.<String>emptyList());
        } catch (IOException | RuntimeException e) {
            deletePrograms();
            programsTried = true;
            TerrainMaterials.fail("compile", e instanceof RuntimeException ? (RuntimeException) e
                    : new IllegalStateException(e));
            return false;
        }
        for (LegacyProgram program : new LegacyProgram[]{terrain, water}) {
            program.use();
            program.setInt("Sampler0", 0);
            program.setInt("Lightmap", 1);
            program.setInt("SceneColor", 2);
            program.setInt("SceneDepth", 3);
        }
        for (LegacyProgram program : new LegacyProgram[]{wetReflection, underwater, dropletComposite}) {
            program.use();
            program.setInt("SceneColor", 0);
            program.setInt("SceneDepth", 1);
            program.setInt("DropletMask", 2);
            program.setInt("DropletDepth", 3);
        }
        GL20.glUseProgram(0);
        LOGGER.info("Terrain material programs ready");
        return true;
    }

    private static void deletePrograms() {
        for (LegacyProgram program : new LegacyProgram[]{terrain, water, wetReflection, underwater, snowflakes,
                dropletSurface, dropletComposite}) {
            if (program != null) {
                program.delete();
            }
        }
        terrain = water = wetReflection = underwater = snowflakes = dropletSurface = dropletComposite = null;
        programsTried = false;
        CURRENT.clear();
    }

    /** Projection, camera rotation and the matrices derived from them, from the fixed-function state. */
    private static void readMatrices() {
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX);
        PROJECTION.load(MATRIX);
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        MODEL_VIEW.load(MATRIX);
        Matrix4f rotation = new Matrix4f(MODEL_VIEW);
        rotation.m30 = 0;
        rotation.m31 = 0;
        rotation.m32 = 0;
        Matrix4f.mul(PROJECTION, rotation, VIEW_PROJECTION);
        store(VIEW_PROJECTION, FRAME.viewProjection);
        store(Matrix4f.invert(VIEW_PROJECTION, new Matrix4f()), FRAME.inverseViewProjection);
        Matrix3f linear = new Matrix3f();
        linear.m00 = MODEL_VIEW.m00;
        linear.m01 = MODEL_VIEW.m01;
        linear.m02 = MODEL_VIEW.m02;
        linear.m10 = MODEL_VIEW.m10;
        linear.m11 = MODEL_VIEW.m11;
        linear.m12 = MODEL_VIEW.m12;
        linear.m20 = MODEL_VIEW.m20;
        linear.m21 = MODEL_VIEW.m21;
        linear.m22 = MODEL_VIEW.m22;
        ROTATION.clear();
        linear.store(ROTATION);
        ROTATION.flip();
        ROTATION_INVERSE.clear();
        Matrix3f.invert(linear, new Matrix3f()).store(ROTATION_INVERSE);
        ROTATION_INVERSE.flip();
        // The camera's axes in the world are the rows of its rotation.
        RIGHT[0] = linear.m00;
        RIGHT[1] = linear.m10;
        RIGHT[2] = linear.m20;
        UP[0] = linear.m01;
        UP[1] = linear.m11;
        UP[2] = linear.m21;
    }

    private static void store(Matrix4f matrix, float[] out) {
        MATRIX.clear();
        matrix.store(MATRIX);
        MATRIX.flip();
        MATRIX.get(out);
    }

    private static boolean anyAvailable() {
        for (TerrainMaterials.Material material : TerrainMaterials.Material.values()) {
            if (TerrainMaterials.available(material)) {
                return true;
            }
        }
        return false;
    }

    /** Every material is off without GLSL, and while an OptiFine shader pack replaces the world pipeline. */
    private static void updateAvailability() {
        if (!OpenGlHelper.shadersSupported) {
            TerrainMaterials.setOff("Shaders unavailable");
        } else {
            TerrainMaterials.setOff(shaderPackLoaded() ? "Off with shader packs" : "");
        }
    }

    private static boolean shaderPackLoaded() {
        if (!shaderPackChecked) {
            shaderPackChecked = true;
            try {
                shaderPackLoaded = Class.forName("shadersmod.client.Shaders").getField("shaderPackLoaded");
            } catch (ReflectiveOperationException e) {
                shaderPackLoaded = null;
            }
        }
        try {
            return shaderPackLoaded != null && shaderPackLoaded.getBoolean(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("OptiFine's shaderPackLoaded flag is not readable", e);
        }
    }

    private static double lerp(double previous, double current, float partialTicks) {
        return previous + (current - previous) * partialTicks;
    }

    private static int channel(double value) {
        return Math.max(0, Math.min(255, (int) Math.round(value * 255)));
    }
}
