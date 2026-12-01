package cc.recte.forge.chams;

import cc.recte.module.impl.SelfVisuals;
import cc.recte.module.impl.chams.CometSprites;
import cc.recte.module.impl.chams.ScreenShader;
import cc.recte.module.impl.chams.SelfMaterial;
import cc.recte.module.impl.chams.SpriteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Locale;

/**
 * SelfVisuals on 1.8.9. The world's entity pass draws the local player as usual, and each of its models goes through
 * {@link #drawModel} or {@link #drawHeldItem}: under the SelfVisuals material where the settings say, and also into
 * the outline, glass and glow masks, which test against a copy of the scene's depth taken as the player's first
 * model is drawn. When the entity pass ends, before translucent terrain, the outline and the glow are composited
 * and the comets drawn. In first person the arms and held items are drawn under the material instead.
 */
public final class SelfVisualsRenderer {
    private static final String NO_SHADERS = "Needs OpenGL shaders, which this graphics driver does not offer";
    private static final String NO_FRAMEBUFFERS = "Needs framebuffers, which are turned off in the video settings";
    private static final String SHADER_FAILED = "Its shaders did not build on this graphics driver; see the log";
    private static final int ATTRIBUTES = GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
            | GL11.GL_TEXTURE_BIT | GL11.GL_VIEWPORT_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT;
    private static final ScreenShader[] PASSES = {ScreenShader.SELF_HALO, ScreenShader.BLOOM_BLUR,
            ScreenShader.SELF_REFRACTION, ScreenShader.BLOOM};

    private static final float[] PARAMETERS = new float[16];
    private static final float[] SCREEN = new float[8];
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final SpriteBuffer COMETS = new SpriteBuffer();
    /** Built programs by material; null until first use. */
    private static final Program[] PROGRAMS = new Program[SelfMaterial.values().length];
    /** The camera's right, up and back vectors in world axes, from the world pass's model-view. */
    private static final float[] RIGHT = new float[3];
    private static final float[] UP = new float[3];
    private static final float[] BACK = new float[3];

    /** The module while this frame's entity pass restyles the local player, else null. */
    private static SelfVisuals frame;
    /** The module while the hand pass styles first-person arms or items, else null. */
    private static SelfVisuals hands;
    private static float partialTicks;
    /** The render origin, the view entity's interpolated feet, and the camera relative to it. */
    private static double originX;
    private static double originY;
    private static double originZ;
    private static double cameraX;
    private static double cameraY;
    private static double cameraZ;
    /** The local player's feet relative to the camera, in world axes: where the rainbow's height starts. */
    private static float feetX;
    private static float feetY;
    private static float feetZ;
    private static boolean prepared;
    private static boolean masked;
    private static boolean bloomed;
    private static boolean armStyled;
    private static boolean handItemAlphaTest;
    private static int width;
    private static int height;
    private static Framebuffer mask;
    private static Framebuffer glass;
    private static Framebuffer bloom;
    private static Framebuffer ping;
    private static Framebuffer pong;
    private static int sceneColor;
    private static int sceneDepth;
    private static int glassDepth;
    private static int bloomDepth;
    private static int cometTexture;
    /** The glass program whose box bounds the model parts set as they draw, or null. */
    private static Program boxed;
    /** The program a copy of an item is drawn with, set aside while vanilla draws the item's glint over it. */
    private static Program glintSuspends;
    /** Copies of an item in a mask, and first-person items, go without a glint. */
    private static boolean glintSkipped;

    private SelfVisualsRenderer() {
    }

    /** As the entity pass starts, with the camera's model-view current. */
    public static void beginEntities(float partialTicks) {
        SelfVisualsRenderer.partialTicks = partialTicks;
        prepared = false;
        masked = false;
        bloomed = false;
        frame = null;
        Minecraft mc = Minecraft.getMinecraft();
        captureCamera(mc, partialTicks);
        SelfVisuals visuals = SelfVisuals.enabled();
        if (visuals == null) {
            release();
            return;
        }
        EntityPlayerSP player = mc.thePlayer;
        if (!visuals.stylesThirdPerson() || mc.gameSettings.thirdPersonView == 0 || player.isSpectator()
                || !ready(visuals, true)) {
            return;
        }
        resize(mc.getFramebuffer());
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_FOG_COLOR, MATRIX);
        visuals.environment(0xFF000000 | channel(MATRIX.get(0)) << 16 | channel(MATRIX.get(1)) << 8
                | channel(MATRIX.get(2)));
        frame = visuals;
    }

    /**
     * The world pass leaves the camera on the model-view with the render origin at the view entity's interpolated
     * feet: its rows are the camera's axes, and its translation gives the camera relative to the origin.
     */
    private static void captureCamera(Minecraft mc, float partialTicks) {
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        for (int i = 0; i < 3; i++) {
            RIGHT[i] = MATRIX.get(i * 4);
            UP[i] = MATRIX.get(i * 4 + 1);
            BACK[i] = MATRIX.get(i * 4 + 2);
        }
        float tx = MATRIX.get(12);
        float ty = MATRIX.get(13);
        float tz = MATRIX.get(14);
        cameraX = -(RIGHT[0] * tx + UP[0] * ty + BACK[0] * tz);
        cameraY = -(RIGHT[1] * tx + UP[1] * ty + BACK[1] * tz);
        cameraZ = -(RIGHT[2] * tx + UP[2] * ty + BACK[2] * tz);
        Entity view = mc.getRenderViewEntity();
        originX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTicks;
        originY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTicks;
        originZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTicks;
        EntityPlayerSP player = mc.thePlayer;
        feetX = (float) (player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks - originX - cameraX);
        feetY = (float) (player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks - originY - cameraY);
        feetZ = (float) (player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks - originZ - cameraZ);
    }

    /** As the entity pass ends: the outline and the glow over the frame, and the comets. */
    public static void endEntities() {
        SelfVisuals visuals = SelfVisuals.enabled();
        Minecraft mc = Minecraft.getMinecraft();
        if (visuals != null) {
            EntityPlayerSP player = mc.thePlayer;
            visuals.updateComets(frame != null && player.isEntityAlive() && !player.isInvisible(), mc.theWorld,
                    player, player.posX, player.posY, player.posZ,
                    player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks,
                    player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks,
                    player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks,
                    player.height, player.width, partialTicks);
        }
        if (frame == null) {
            return;
        }
        Framebuffer main = mc.getFramebuffer();
        GL11.glPushAttrib(ATTRIBUTES);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        if (masked) {
            drawOutline(main);
        }
        COMETS.clear();
        frame.drawComets(COMETS, originX, originY, originZ, originX + cameraX, originY + cameraY, originZ + cameraZ,
                RIGHT, UP);
        if (COMETS.vertexCount() > 0) {
            drawComets();
            if (frame.cometBloom()) {
                if (!bloomed) {
                    copy(bloomDepth);
                    clear(bloom);
                    bloomed = true;
                }
                bloom.bindFramebuffer(false);
                drawComets();
                main.bindFramebuffer(false);
            }
        }
        if (bloomed) {
            drawBloom(main);
        }
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
        frame = null;
    }

    /** Whether the models drawn now are the local player's, and this frame restyles or outlines them. */
    public static boolean styles(Entity entity) {
        return frame != null && (frame.rendersModel() || frame.drawsOutline())
                && entity == Minecraft.getMinecraft().thePlayer;
    }

    /** In place of the player's body model draw. */
    public static void drawBody(Runnable draw) {
        drawModel(draw, frame.rendersModel(), frame.refracts());
    }

    /** In place of an armor model draw. */
    public static void drawArmor(Runnable draw) {
        drawModel(draw, frame.stylesArmor(), false);
    }

    /** In place of the cape draw; a cape the settings leave alone is also left out of the outline. */
    public static void drawCape(Runnable draw) {
        if (!frame.stylesCape()) {
            draw.run();
            return;
        }
        drawModel(draw, true, false);
    }

    /**
     * Draws a model into the outline mask, refracts the scene behind it for Liquid Glass, then draws it under the
     * material or as it is, and into the glow mask. Model draws only move the matrix and call display lists, so
     * they can run between saved attributes.
     */
    private static void drawModel(Runnable draw, boolean styled, boolean refracted) {
        prepare();
        SelfMaterial material = frame.material();
        boolean outlined = frame.drawsOutline();
        boolean glows = styled && frame.modelBloom();
        Framebuffer main = Minecraft.getMinecraft().getFramebuffer();
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int textureWidth = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int textureHeight = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        GL11.glPushAttrib(ATTRIBUTES);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        if (outlined) {
            mask.bindFramebuffer(false);
            translucent();
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            useOnPlayer(SelfMaterial.SILHOUETTE, 1, textureWidth, textureHeight);
            draw.run();
            masked = true;
        }
        if (refracted) {
            glass.bindFramebuffer(false);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_CULL_FACE);
            useOnPlayer(SelfMaterial.GLASS_MASK, frame.opacity(), textureWidth, textureHeight);
            draw.run();
            main.bindFramebuffer(false);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            ScreenPrograms.draw(ScreenPrograms.get(ScreenShader.SELF_REFRACTION),
                    frame.refractionParameters(SCREEN, width, height), sceneColor, glass.framebufferTexture,
                    sceneDepth, glassDepth);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
        main.bindFramebuffer(false);
        if (styled) {
            translucent();
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_CULL_FACE);
            useOnPlayer(material, frame.opacity(), textureWidth, textureHeight);
            draw.run();
        }
        if (glows) {
            bloom.bindFramebuffer(false);
            translucent();
            GL11.glDepthMask(frame.bloomMaterial() != SelfMaterial.GLASS_GLOW);
            GL11.glEnable(GL11.GL_CULL_FACE);
            useOnPlayer(frame.bloomMaterial(), frame.bloomAlpha(), textureWidth, textureHeight);
            draw.run();
            bloomed = true;
            main.bindFramebuffer(false);
        }
        unuse();
        GL11.glPopAttrib();
        if (!styled) {
            draw.run();
        }
    }

    /**
     * The held item as vanilla draws it, then its copies: in the outline mask always, and under the material over
     * the vanilla item and into the glow mask with Affect Held Items. Item draws keep their own state through
     * GlStateManager, so only the target and the program change around them.
     */
    // The redirected call takes vanilla's TransformType, which Forge deprecates; 1.8.9 has no other type for it.
    @SuppressWarnings("deprecation")
    public static void drawHeldItem(ItemRenderer renderer, EntityLivingBase entity, ItemStack stack,
                                    net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType transform) {
        renderer.renderItem(entity, stack, transform);
        if (!styles(entity)) {
            return;
        }
        prepare();
        boolean outlined = frame.drawsOutline();
        boolean styled = frame.stylesHeldItems();
        if (!outlined && !styled) {
            return;
        }
        Framebuffer main = Minecraft.getMinecraft().getFramebuffer();
        int[] atlas = atlasSize();
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        if (outlined) {
            mask.bindFramebuffer(false);
            useOnPlayer(SelfMaterial.SILHOUETTE, 1, atlas[0], atlas[1]);
            glintSkipped = true;
            renderer.renderItem(entity, stack, transform);
            glintSkipped = false;
            masked = true;
            main.bindFramebuffer(false);
        }
        if (styled) {
            glintSuspends = useOnPlayer(frame.material(), frame.opacity(), atlas[0], atlas[1]);
            renderer.renderItem(entity, stack, transform);
            glintSuspends = null;
            if (frame.modelBloom()) {
                bloom.bindFramebuffer(false);
                useOnPlayer(frame.bloomMaterial(), frame.bloomAlpha(), atlas[0], atlas[1]);
                glintSkipped = true;
                renderer.renderItem(entity, stack, transform);
                glintSkipped = false;
                bloomed = true;
                main.bindFramebuffer(false);
            }
        }
        unuse();
        if (alphaTest) {
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        }
    }

    /** As an item's enchantment glint starts: true to skip it, else it draws with the fixed pipeline. */
    public static boolean beginGlint() {
        if (glintSkipped) {
            return true;
        }
        if (glintSuspends != null) {
            GL20.glUseProgram(0);
        }
        return false;
    }

    public static void endGlint() {
        if (glintSuspends != null) {
            GL20.glUseProgram(glintSuspends.id);
        }
    }

    /** As the first-person hands start. */
    public static void beginHands() {
        hands = null;
        SelfVisuals visuals = SelfVisuals.enabled();
        if (visuals != null && (visuals.stylesArms() || visuals.stylesHeldItems()) && ready(visuals, false)) {
            hands = visuals;
        }
    }

    public static void endHands() {
        hands = null;
    }

    /** As a first-person arm starts, with the skin bound and the arm's frame on the model-view. */
    public static void beginArm() {
        if (hands == null || !hands.stylesArms()) {
            return;
        }
        int textureWidth = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int textureHeight = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        GL11.glPushAttrib(ATTRIBUTES);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(true);
        translucent();
        useInHand(hands.material(), textureWidth, textureHeight);
        armStyled = true;
    }

    public static void endArm() {
        if (!armStyled) {
            return;
        }
        armStyled = false;
        unuse();
        GL11.glPopAttrib();
    }

    /** Before the first-person held item is drawn; it is drawn under the material instead, without its glint. */
    public static void beginHandItem() {
        if (hands == null || !hands.stylesHeldItems()) {
            return;
        }
        int[] atlas = atlasSize();
        handItemAlphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        useInHand(hands.material(), atlas[0], atlas[1]);
        glintSkipped = true;
    }

    public static void endHandItem() {
        if (glintSkipped) {
            glintSkipped = false;
            unuse();
            if (handItemAlphaTest) {
                GL11.glEnable(GL11.GL_ALPHA_TEST);
            }
        }
    }

    /** The first-person rainbow runs from the hand's own origin. */
    private static void useInHand(SelfMaterial material, int textureWidth, int textureHeight) {
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        float tx = MATRIX.get(12);
        float ty = MATRIX.get(13);
        float tz = MATRIX.get(14);
        use(hands, material, hands.opacity(), RIGHT[0] * tx + UP[0] * ty + BACK[0] * tz,
                RIGHT[1] * tx + UP[1] * ty + BACK[1] * tz, RIGHT[2] * tx + UP[2] * ty + BACK[2] * tz,
                textureWidth, textureHeight);
    }

    /** As a model part draws: its box's bounds, which Liquid Glass's face edges are measured from. */
    public static void box(ModelRenderer part, float scale) {
        if (boxed == null || part.cubeList.isEmpty()) {
            return;
        }
        ModelBox box = part.cubeList.get(0);
        GL20.glUniform4f(boxed.boxMin, box.posX1 * scale, box.posY1 * scale, box.posZ1 * scale, 0);
        GL20.glUniform4f(boxed.boxMax, box.posX2 * scale, box.posY2 * scale, box.posZ2 * scale, 0);
    }

    /**
     * Whether everything this frame needs builds, reported to the module: the body's material and its masks for
     * the third-person pass, or only the material for the hands.
     */
    private static boolean ready(SelfVisuals visuals, boolean thirdPerson) {
        String problem = !OpenGlHelper.shadersSupported ? NO_SHADERS
                : !OpenGlHelper.isFramebufferEnabled() ? NO_FRAMEBUFFERS : "";
        if (problem.isEmpty()) {
            boolean built = visuals.material() == null || program(visuals.material()) != null;
            if (thirdPerson) {
                built &= program(SelfMaterial.SILHOUETTE) != null && program(SelfMaterial.GLASS_MASK) != null
                        && (visuals.bloomMaterial() == null || program(visuals.bloomMaterial()) != null);
                for (ScreenShader pass : PASSES) {
                    built &= ScreenPrograms.get(pass) != null;
                }
            }
            problem = built ? "" : SHADER_FAILED;
        }
        visuals.unavailable(problem);
        return problem.isEmpty();
    }

    /** The material's program, built on first use; null if it did not build, which is logged once. */
    private static Program program(SelfMaterial material) {
        Program program = PROGRAMS[material.ordinal()];
        if (program == null) {
            int id = ScreenPrograms.link("SelfVisuals " + material.name().toLowerCase(Locale.ROOT),
                    material.vertex(false), material.fragment(false));
            program = new Program(id);
            PROGRAMS[material.ordinal()] = program;
        }
        return program.id == 0 ? null : program;
    }

    private static Program useOnPlayer(SelfMaterial material, float k, int textureWidth, int textureHeight) {
        return use(frame, material, k, feetX, feetY, feetZ, textureWidth, textureHeight);
    }

    private static Program use(SelfVisuals visuals, SelfMaterial material, float k, float originX, float originY,
                               float originZ, int textureWidth, int textureHeight) {
        Program program = program(material);
        GL20.glUseProgram(program.id);
        visuals.materialParameters(PARAMETERS, material, k, partialTicks);
        for (int i = 0; i < program.parameters.length; i++) {
            GL20.glUniform4f(program.parameters[i], PARAMETERS[i * 4], PARAMETERS[i * 4 + 1], PARAMETERS[i * 4 + 2],
                    PARAMETERS[i * 4 + 3]);
        }
        GL20.glUniform4f(program.origin, originX, originY, originZ, 0);
        GL20.glUniform4f(program.right, RIGHT[0], RIGHT[1], RIGHT[2], 0);
        GL20.glUniform4f(program.up, UP[0], UP[1], UP[2], 0);
        GL20.glUniform4f(program.back, BACK[0], BACK[1], BACK[2], 0);
        GL20.glUniform4f(program.texture, textureWidth, textureHeight, 0, 0);
        boxed = material.isGlass() ? program : null;
        return program;
    }

    private static void unuse() {
        GL20.glUseProgram(0);
        boxed = null;
    }

    private static void translucent() {
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** Once a frame, before the player's first model: the depth the masks test against, and empty masks. */
    private static void prepare() {
        if (prepared) {
            return;
        }
        prepared = true;
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        copy(sceneDepth);
        if (frame.refracts()) {
            copy(sceneColor);
            copy(glassDepth);
            clear(glass);
        }
        if (frame.modelBloom()) {
            copy(bloomDepth);
            clear(bloom);
        }
        if (frame.drawsOutline()) {
            clear(mask);
        }
        Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(false);
        GL11.glPopAttrib();
    }

    private static void drawOutline(Framebuffer main) {
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_BLEND);
        int source = mask.framebufferTexture;
        if (frame.outlineBloom()) {
            blur(mask.framebufferTexture);
            source = pong.framebufferTexture;
        }
        main.bindFramebuffer(true);
        translucent();
        ScreenPrograms.draw(ScreenPrograms.get(ScreenShader.SELF_HALO), frame.haloParameters(SCREEN, width, height),
                source, mask.framebufferTexture);
    }

    private static void drawBloom(Framebuffer main) {
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_BLEND);
        blur(bloom.framebufferTexture);
        main.bindFramebuffer(true);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        ScreenPrograms.draw(ScreenPrograms.get(ScreenShader.BLOOM), ScreenShader.bloomStrength(SCREEN),
                pong.framebufferTexture);
    }

    /** One Gaussian pass across and one down, at half resolution, into {@link #pong}. */
    private static void blur(int source) {
        ScreenPrograms.Program program = ScreenPrograms.get(ScreenShader.BLOOM_BLUR);
        ping.bindFramebuffer(true);
        ScreenPrograms.draw(program, ScreenShader.blurStep(SCREEN, true, ping.framebufferWidth,
                ping.framebufferHeight), source);
        pong.bindFramebuffer(true);
        ScreenPrograms.draw(program, ScreenShader.blurStep(SCREEN, false, pong.framebufferWidth,
                pong.framebufferHeight), ping.framebufferTexture);
    }

    /** The frame's comets, additive and depth-tested without depth writes, relative to the render origin. */
    private static void drawComets() {
        if (cometTexture == 0) {
            cometTexture = texture(GL11.GL_LINEAR, GL11.GL_RGBA8, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
                    CometSprites.WIDTH, CometSprites.HEIGHT);
            IntBuffer pixels = BufferUtils.createIntBuffer(CometSprites.WIDTH * CometSprites.HEIGHT);
            pixels.put(CometSprites.pixels()).flip();
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, CometSprites.WIDTH, CometSprites.HEIGHT, GL12.GL_BGRA,
                    GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        }
        GL20.glUseProgram(0);
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, cometTexture);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(false);
        GL11.glBegin(GL11.GL_QUADS);
        float[] v = COMETS.vertices();
        for (int i = 0; i < COMETS.vertexCount(); i++) {
            int argb = COMETS.color(i);
            GL11.glColor4ub((byte) (argb >> 16), (byte) (argb >> 8), (byte) argb, (byte) (argb >>> 24));
            GL11.glTexCoord2f(v[i * 5 + 3], v[i * 5 + 4]);
            GL11.glVertex3f(v[i * 5], v[i * 5 + 1], v[i * 5 + 2]);
        }
        GL11.glEnd();
    }

    /** The block and item atlas's size, which held items sample. */
    private static int[] atlasSize() {
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, Minecraft.getMinecraft().getTextureMapBlocks().getGlTextureId());
        int[] size = {GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH),
                GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT)};
        GL11.glPopAttrib();
        return size;
    }

    /** Copies the bound framebuffer's color into a color texture, or its depth into a depth texture. */
    private static void copy(int texture) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
    }

    private static void clear(Framebuffer target) {
        target.bindFramebuffer(false);
        GL11.glClearColor(0, 0, 0, 0);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
    }

    /** Matches the targets to the frame's size. Creating and deleting framebuffers binds the default one. */
    private static void resize(Framebuffer main) {
        if (mask != null && main.framebufferWidth == width && main.framebufferHeight == height) {
            return;
        }
        release();
        width = main.framebufferWidth;
        height = main.framebufferHeight;
        sceneColor = texture(GL11.GL_LINEAR, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, width, height);
        sceneDepth = depthTexture();
        glassDepth = depthTexture();
        bloomDepth = depthTexture();
        mask = target(width, height, sceneDepth);
        glass = target(width, height, glassDepth);
        bloom = target(width, height, bloomDepth);
        ping = target(Math.max(1, width / 2), Math.max(1, height / 2), 0);
        pong = target(Math.max(1, width / 2), Math.max(1, height / 2), 0);
        main.bindFramebuffer(true);
    }

    private static void release() {
        if (mask == null) {
            return;
        }
        for (Framebuffer target : new Framebuffer[] {mask, glass, bloom, ping, pong}) {
            target.deleteFramebuffer();
        }
        mask = glass = bloom = ping = pong = null;
        GL11.glDeleteTextures(sceneColor);
        GL11.glDeleteTextures(sceneDepth);
        GL11.glDeleteTextures(glassDepth);
        GL11.glDeleteTextures(bloomDepth);
        sceneColor = sceneDepth = glassDepth = bloomDepth = 0;
        Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
    }

    /** A color target, linearly filtered, with a depth texture attached if one is given. */
    private static Framebuffer target(int width, int height, int depth) {
        Framebuffer target = new Framebuffer(width, height, false);
        target.setFramebufferFilter(GL11.GL_LINEAR);
        if (depth != 0) {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target.framebufferObject);
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_DEPTH_ATTACHMENT,
                    GL11.GL_TEXTURE_2D, depth, 0);
        }
        return target;
    }

    private static int depthTexture() {
        return texture(GL11.GL_NEAREST, GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT,
                width, height);
    }

    private static int texture(int filter, int internalFormat, int format, int type, int width, int height) {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, type, (ByteBuffer) null);
        return texture;
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255)));
    }

    /** A linked material program and its uniform locations; id 0 if it did not build. */
    private static final class Program {
        final int id;
        final int[] parameters = new int[SelfMaterial.PARAMETERS.size()];
        final int origin;
        final int right;
        final int up;
        final int back;
        final int boxMin;
        final int boxMax;
        final int texture;

        Program(int id) {
            this.id = id;
            for (int i = 0; i < parameters.length; i++) {
                parameters[i] = location(SelfMaterial.PARAMETERS.get(i));
            }
            origin = location("SelfOrigin");
            right = location("SelfRight");
            up = location("SelfUp");
            back = location("SelfBack");
            boxMin = location("SelfBoxMin");
            boxMax = location("SelfBoxMax");
            texture = location("SelfTexture");
            if (id != 0) {
                GL20.glUseProgram(id);
                GL20.glUniform1i(GL20.glGetUniformLocation(id, "Sampler0"), 0);
                GL20.glUseProgram(0);
            }
        }

        private int location(String name) {
            return id == 0 ? -1 : GL20.glGetUniformLocation(id, name);
        }
    }
}
