package cc.recte.forge.chams;

import cc.recte.module.impl.FlameHands;
import cc.recte.module.impl.chams.FlameSprites;
import cc.recte.module.impl.chams.SpriteQuads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * Flame Hands on the OpenGL 2 versions. The hooks call {@link #emit} where each hand is drawn, with that hand's
 * frame on the model-view stack, and {@link #draw} once the hands are done, so the additive flames go over the items
 * they come from and depth testing hides them only behind what is really in front.
 */
public final class FlameHandsRenderer {
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final float[] MODEL_VIEW = new float[16];
    private static final ViewQuads QUADS = new ViewQuads();
    private static float partialTicks;
    private static int bloomTexture;
    private static int glowTexture;

    private FlameHandsRenderer() {
    }

    /** At the start of the first-person hands. */
    public static void begin(float partialTicks) {
        FlameHandsRenderer.partialTicks = partialTicks;
        QUADS.count = 0;
        FlameHands flames = FlameHands.enabled();
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        if (flames != null) {
            flames.sync(player.worldObj, player, player.posX, player.posY, player.posZ);
        }
    }

    /** Where a hand is drawn: steps its flames and keeps their quads for {@link #draw}. */
    public static void emit(boolean leftArm, boolean mainArm, boolean holding) {
        FlameHands flames = FlameHands.enabled();
        if (flames == null) {
            return;
        }
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        MATRIX.get(MODEL_VIEW);
        float yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
        float pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
        // World to view space: the camera turns by yaw + 180 about Y, then by pitch about X.
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        double sideways = -player.motionX * Math.cos(yawRadians) - player.motionZ * Math.sin(yawRadians);
        double ahead = player.motionX * Math.sin(yawRadians) - player.motionZ * Math.cos(yawRadians);
        double up = player.motionY * Math.cos(pitchRadians) - ahead * Math.sin(pitchRadians);
        double back = player.motionY * Math.sin(pitchRadians) + ahead * Math.cos(pitchRadians);
        flames.drawHand(leftArm, mainArm, holding, MODEL_VIEW, System.nanoTime() / 1e9, yaw, pitch,
                (float) sideways, (float) up, (float) back, QUADS);
    }

    /** After the hands: draws the frame's flames in view space under the hand projection. */
    public static void draw() {
        FlameHands flames = FlameHands.enabled();
        if (flames == null || QUADS.count == 0) {
            return;
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
        if (bloomTexture == 0) {
            bloomTexture = texture(FlameSprites.bloom(), FlameSprites.BLOOM_SIZE);
            glowTexture = texture(FlameSprites.glow(), FlameSprites.GLOW_SIZE);
        }
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, flames.glowSprite() ? glowTexture : bloomTexture);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(false);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glBegin(GL11.GL_QUADS);
        float[] v = QUADS.vertices;
        for (int i = 0; i < QUADS.count; i++) {
            int argb = QUADS.colors[i];
            GL11.glColor4ub((byte) (argb >> 16), (byte) (argb >> 8), (byte) argb, (byte) (argb >>> 24));
            GL11.glTexCoord2f(v[i * 5 + 3], v[i * 5 + 4]);
            GL11.glVertex3f(v[i * 5], v[i * 5 + 1], v[i * 5 + 2]);
        }
        GL11.glEnd();
        GL11.glPopMatrix();
        GL11.glPopAttrib();
        QUADS.count = 0;
    }

    private static int texture(int[] argb, int size) {
        IntBuffer pixels = BufferUtils.createIntBuffer(argb.length);
        pixels.put(argb).flip();
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, size, size, 0, GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        return texture;
    }

    /** The frame's quads in view space: x, y, z, u, v per vertex, and its color. */
    private static final class ViewQuads implements SpriteQuads {
        float[] vertices = new float[5 * 1024];
        int[] colors = new int[1024];
        int count;

        @Override
        public void vertex(float x, float y, float z, float u, float v, int argb) {
            if (count == colors.length) {
                vertices = Arrays.copyOf(vertices, vertices.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }
            int at = count * 5;
            vertices[at] = x;
            vertices[at + 1] = y;
            vertices[at + 2] = z;
            vertices[at + 3] = u;
            vertices[at + 4] = v;
            colors[count++] = argb;
        }
    }
}
