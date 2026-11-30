package cc.recte.forge.chams;

import cc.recte.Recte;
import cc.recte.forge.mixin.module.chams.ModelEnderCrystalAccessor;
import cc.recte.module.impl.CrystalView;
import cc.recte.module.impl.chams.CrystalBuffer;
import cc.recte.module.impl.chams.CrystalShader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.model.ModelEnderCrystal;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

import java.nio.FloatBuffer;
import java.util.Locale;

/**
 * Crystal View on 1.8.9: crystals are tracked as the world pass starts, so entity rendering knows which vanilla
 * models to hide, and the shapes, shells and pops are drawn with the world's last effects. Shells re-draw the
 * vanilla model's own cubes, posed as vanilla poses them, under the skin shader.
 */
public final class CrystalViewRenderer {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("textures/entity/endercrystal/endercrystal.png");
    private static final String[] PARAMETER_NAMES = {"CrystalA", "CrystalB", "CrystalRight", "CrystalUp",
            "CrystalBack"};
    private static final float[] PARAMETERS = new float[20];
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final CrystalBuffer SHAPES = new CrystalBuffer();
    private static final CrystalBuffer POPS = new CrystalBuffer();
    /** Programs by kind and variant; 0 until built, -1 once building failed. */
    private static final int[][] PROGRAMS = new int[CrystalShader.values().length][4];
    private static ModelEnderCrystal shell;
    private static int frameProgram;

    private CrystalViewRenderer() {
    }

    /** As the world pass starts: which crystals exist, which vanished, which an explosion hit. */
    public static void track(float partialTicks) {
        CrystalView view = CrystalView.enabled();
        Minecraft mc = Minecraft.getMinecraft();
        if (view == null || mc.theWorld == null) {
            return;
        }
        long now = System.nanoTime();
        view.beginFrame();
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (entity instanceof EntityEnderCrystal) {
                view.track(entity.getEntityId(), entity,
                        entity.prevPosX + (entity.posX - entity.prevPosX) * partialTicks,
                        entity.prevPosY + (entity.posY - entity.prevPosY) * partialTicks,
                        entity.prevPosZ + (entity.posZ - entity.prevPosZ) * partialTicks,
                        ((EntityEnderCrystal) entity).innerRotation + partialTicks, entity.isDead, now);
            }
        }
        // 1.8.9 removes entities the same way however they leave, so only the distance tells a kill.
        view.endFrame(now, mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ, entity -> false,
                CrystalViewRenderer::playPop);
    }

    public static boolean hidesModel(Entity crystal) {
        CrystalView view = CrystalView.enabled();
        return view != null && view.hidesModel(crystal.getEntityId());
    }

    public static void explosion(double x, double y, double z) {
        CrystalView view = CrystalView.enabled();
        if (view != null) {
            view.explosion(x, y, z, System.nanoTime());
        }
    }

    /** Mute Vanilla Boom: the explosion sound at a crystal. */
    public static boolean mutes(ISound sound) {
        CrystalView view = CrystalView.enabled();
        return view != null && view.mutesVanillaBoom()
                && sound.getSoundLocation().getResourcePath().equals("random.explode")
                && view.nearCrystal(sound.getXPosF(), sound.getYPosF(), sound.getZPosF(), System.nanoTime());
    }

    /** Hide Vanilla Particles: explosion smoke and blasts at a crystal. */
    public static boolean hidesParticle(int particleId, double x, double y, double z) {
        CrystalView view = CrystalView.enabled();
        return view != null && view.hidesVanillaParticles()
                && (particleId == EnumParticleTypes.EXPLOSION_NORMAL.getParticleID()
                || particleId == EnumParticleTypes.EXPLOSION_LARGE.getParticleID()
                || particleId == EnumParticleTypes.EXPLOSION_HUGE.getParticleID()
                || particleId == EnumParticleTypes.SMOKE_NORMAL.getParticleID()
                || particleId == EnumParticleTypes.SMOKE_LARGE.getParticleID())
                && view.nearCrystal(x, y, z, System.nanoTime());
    }

    private static void playPop(String sound, double x, double y, double z, float volume, float pitch) {
        String event;
        switch (sound) {
            case "Shatter":
                event = Recte.MOD_ID + ":chams.pop.shatter";
                break;
            case "Kill Pop":
                event = Recte.MOD_ID + ":chams.pop.burst";
                break;
            case "Chime":
                event = "note.harp";
                break;
            case "Amethyst":
                event = "dig.glass";
                break;
            default:
                // Crystal and Glass use sounds Recte may not ship; see the module's status.
                return;
        }
        Minecraft.getMinecraft().getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation(event),
                volume, pitch, (float) x, (float) y, (float) z));
    }

    /** With the world's last effects, before the hand. */
    public static void draw() {
        CrystalView view = CrystalView.enabled();
        Minecraft mc = Minecraft.getMinecraft();
        if (view == null || mc.theWorld == null) {
            return;
        }
        if (!OpenGlHelper.shadersSupported) {
            view.unavailable("Needs OpenGL shaders, which this graphics driver does not offer");
            return;
        }
        long now = System.nanoTime();
        RenderManager origin = mc.getRenderManager();
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        float[] right = {MATRIX.get(0), MATRIX.get(4), MATRIX.get(8)};
        float[] up = {MATRIX.get(1), MATRIX.get(5), MATRIX.get(9)};
        float[] back = {MATRIX.get(2), MATRIX.get(6), MATRIX.get(10)};
        view.parameters(PARAMETERS, now, right, up, back);
        SHAPES.clear();
        POPS.clear();
        view.drawShapes(SHAPES, now, origin.viewerPosX, origin.viewerPosY, origin.viewerPosZ, right, up);
        view.drawPops(POPS, now, origin.viewerPosX, origin.viewerPosY, origin.viewerPosZ, right, up);
        if (!view.shapeStyle()) {
            mc.getTextureManager().bindTexture(TEXTURE);
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(false);
        boolean drawn;
        if (view.shapeStyle()) {
            SHAPES.sortBackToFront();
            drawn = quads(CrystalShader.SHAPE, view.variant(), SHAPES);
        } else {
            drawn = skins(view, now, origin);
        }
        POPS.sortBackToFront();
        drawn &= quads(CrystalShader.POP, 0, POPS);
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
        view.unavailable(drawn ? "" : "Its shaders did not build on this graphics driver; see the log");
    }

    private static boolean quads(CrystalShader kind, int variant, CrystalBuffer quads) {
        if (quads.vertexCount() == 0) {
            return true;
        }
        if (!use(kind, variant)) {
            return false;
        }
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < quads.vertexCount(); i++) {
            int argb = quads.color(i);
            GL11.glColor4ub((byte) (argb >> 16), (byte) (argb >> 8), (byte) argb, (byte) (argb >>> 24));
            GL11.glTexCoord2f(quads.get(i, 3), quads.get(i, 4));
            GL13.glMultiTexCoord2f(GL13.GL_TEXTURE1, quads.get(i, 5), quads.get(i, 6));
            GL11.glVertex3f(quads.get(i, 0), quads.get(i, 1), quads.get(i, 2));
        }
        GL11.glEnd();
        return true;
    }

    /** Each shell re-draws the vanilla crystal's two glass cubes and its core, layer by layer, as vanilla poses them. */
    private static boolean skins(CrystalView view, long now, RenderManager origin) {
        if (!use(CrystalShader.SKIN, view.variant())) {
            return false;
        }
        if (shell == null) {
            shell = new ModelEnderCrystal(0, false);
        }
        ModelEnderCrystalAccessor parts = (ModelEnderCrystalAccessor) shell;
        // The camera sits at minus the model-view translation turned back into world axes.
        double eyeY = origin.viewerPosY - (MATRIX.get(4) * MATRIX.get(12) + MATRIX.get(5) * MATRIX.get(13)
                + MATRIX.get(6) * MATRIX.get(14));
        int location = GL20.glGetUniformLocation(frameProgram, "SkinParameters");
        view.drawSkins(now, (x, y, z, age, strength, inflate, seed) -> {
            float spin = age * 3;
            float wave = (float) Math.sin(age * 0.2f) / 2 + 0.5f;
            float bob = (wave * wave + wave) * 0.2f;
            GL11.glPushMatrix();
            GL11.glTranslated(x - origin.viewerPosX, y - origin.viewerPosY, z - origin.viewerPosZ);
            GL11.glScalef(2, 2, 2);
            GL11.glTranslatef(0, -0.5f, 0);
            GL11.glRotatef(spin, 0, 1, 0);
            GL11.glTranslatef(0, 0.8f + bob, 0);
            GL11.glRotatef(60, 0.7071f, 0, 0.7071f);
            for (int layer = 0; layer < 3; layer++) {
                if (layer > 0) {
                    GL11.glScalef(0.875f, 0.875f, 0.875f);
                    GL11.glRotatef(60, 0.7071f, 0, 0.7071f);
                    GL11.glRotatef(spin, 0, 1, 0);
                }
                GL20.glUniform4f(location, strength, seed, layer, (float) eyeY);
                GL11.glPushMatrix();
                GL11.glScalef(inflate, inflate, inflate);
                (layer < 2 ? parts.recte$chams$glass() : parts.recte$chams$cube()).render(0.0625f);
                GL11.glPopMatrix();
            }
            GL11.glPopMatrix();
        });
        return true;
    }

    private static boolean use(CrystalShader kind, int variant) {
        int[] built = PROGRAMS[kind.ordinal()];
        if (built[variant] == 0) {
            int program = ScreenPrograms.link("Crystal View " + kind.name().toLowerCase(Locale.ROOT),
                    kind.vertex(false), kind.fragment(false, variant));
            built[variant] = program == 0 ? -1 : program;
            if (program != 0) {
                GL20.glUseProgram(program);
                GL20.glUniform1i(GL20.glGetUniformLocation(program, "Sampler0"), 0);
            }
        }
        if (built[variant] < 0) {
            return false;
        }
        frameProgram = built[variant];
        GL20.glUseProgram(frameProgram);
        for (int i = 0; i < PARAMETER_NAMES.length; i++) {
            GL20.glUniform4f(GL20.glGetUniformLocation(frameProgram, PARAMETER_NAMES[i]), PARAMETERS[i * 4],
                    PARAMETERS[i * 4 + 1], PARAMETERS[i * 4 + 2], PARAMETERS[i * 4 + 3]);
        }
        return true;
    }
}
