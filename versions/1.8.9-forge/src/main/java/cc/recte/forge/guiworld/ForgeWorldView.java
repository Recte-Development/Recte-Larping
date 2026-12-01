package cc.recte.forge.guiworld;

import cc.recte.module.impl.guiworld.CameraFrame;
import cc.recte.module.impl.guiworld.WorldView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/** The 3D UI and 3D Click UI's view of the game; {@link #capture} records each world frame's camera. */
public final class ForgeWorldView implements WorldView {
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static CameraFrame camera;

    /**
     * Called at the end of the world pass, while GL still holds its matrices: the modelview places the world
     * relative to the view entity's interpolated position.
     */
    public static void capture(float partialTicks) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity viewer = minecraft.getRenderViewEntity();
        if (viewer == null) {
            return;
        }
        float[] view = read(GL11.GL_MODELVIEW_MATRIX);
        float[] projection = read(GL11.GL_PROJECTION_MATRIX);
        double fov = Math.toDegrees(2.0 * Math.atan(1.0 / projection[5]));
        camera = new CameraFrame(viewer.prevPosX + (viewer.posX - viewer.prevPosX) * partialTicks,
                viewer.prevPosY + (viewer.posY - viewer.prevPosY) * partialTicks,
                viewer.prevPosZ + (viewer.posZ - viewer.prevPosZ) * partialTicks, view, projection, fov,
                minecraft.gameSettings.fovSetting);
    }

    private static float[] read(int matrix) {
        MATRIX.clear();
        GL11.glGetFloat(matrix, MATRIX);
        float[] values = new float[16];
        MATRIX.get(values);
        return values;
    }

    @Override
    public boolean isReady() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.thePlayer != null && minecraft.theWorld != null && camera != null;
    }

    @Override
    public Object level() {
        return Minecraft.getMinecraft().theWorld;
    }

    @Override
    public boolean isWorldFocused() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.currentScreen == null && minecraft.inGameHasFocus;
    }

    @Override
    public boolean isHudHidden() {
        return Minecraft.getMinecraft().gameSettings.hideGUI;
    }

    @Override
    public CameraFrame camera() {
        return Minecraft.getMinecraft().theWorld == null ? null : camera;
    }

    @Override
    public double clip(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld == null) {
            return Double.POSITIVE_INFINITY;
        }
        Vec3 from = new Vec3(fromX, fromY, fromZ);
        // Blocks without a collision box, such as grass and flowers, do not stop the view.
        MovingObjectPosition hit = minecraft.theWorld.rayTraceBlocks(from, new Vec3(toX, toY, toZ), false, true,
                false);
        return hit == null || hit.hitVec == null ? Double.POSITIVE_INFINITY : hit.hitVec.distanceTo(from);
    }

    @Override
    public double crosshairDistance() {
        MovingObjectPosition hit = Minecraft.getMinecraft().objectMouseOver;
        CameraFrame frame = camera;
        if (hit == null || hit.typeOfHit == MovingObjectPosition.MovingObjectType.MISS || hit.hitVec == null
                || frame == null) {
            return Double.POSITIVE_INFINITY;
        }
        double[] eye = frame.position();
        return hit.hitVec.distanceTo(new Vec3(eye[0], eye[1], eye[2]));
    }

    @Override
    public int guiWidth() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaledWidth();
    }

    @Override
    public int guiHeight() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaledHeight();
    }

    @Override
    public int guiScale() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
    }
}
