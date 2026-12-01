package cc.recte.fabric.guiworld;

import cc.recte.module.impl.guiworld.CameraFrame;
import cc.recte.module.impl.guiworld.WorldView;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** The 3D UI and 3D Click UI's view of the game; {@link #capture} records each world frame's camera. */
public final class FabricWorldView implements WorldView {
    private static CameraFrame camera;

    /** Called as the level renders, with the matrices it is drawn with: the view only rotates, around the camera. */
    public static void capture(Camera drawnFrom, Matrix4fc viewRotation, Matrix4fc projection) {
        Vec3 position = drawnFrom.position();
        float[] view = new float[16];
        float[] projected = new float[16];
        viewRotation.get(view);
        projection.get(projected);
        double fov = Math.toDegrees(2.0 * Math.atan(1.0 / projection.m11()));
        camera = new CameraFrame(position.x, position.y, position.z, view, projected, fov,
                Minecraft.getInstance().options.fov().get());
    }

    @Override
    public boolean isReady() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.level != null
                && minecraft.gameRenderer.getMainCamera().isInitialized();
    }

    @Override
    public Object level() {
        return Minecraft.getInstance().level;
    }

    @Override
    public boolean isWorldFocused() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.screen == null && minecraft.getOverlay() == null && minecraft.mouseHandler.isMouseGrabbed();
    }

    @Override
    public boolean isHudHidden() {
        return Minecraft.getInstance().options.hideGui;
    }

    @Override
    public CameraFrame camera() {
        return Minecraft.getInstance().level == null ? null : camera;
    }

    @Override
    public double clip(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return Double.POSITIVE_INFINITY;
        }
        Vec3 from = new Vec3(fromX, fromY, fromZ);
        BlockHitResult hit = minecraft.level.clip(new ClipContext(from, new Vec3(toX, toY, toZ),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, minecraft.player));
        return hit.getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY : hit.getLocation().distanceTo(from);
    }

    @Override
    public double crosshairDistance() {
        Minecraft minecraft = Minecraft.getInstance();
        HitResult hit = minecraft.hitResult;
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            return Double.POSITIVE_INFINITY;
        }
        return hit.getLocation().distanceTo(minecraft.gameRenderer.getMainCamera().position());
    }

    @Override
    public int guiWidth() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    @Override
    public int guiHeight() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    @Override
    public int guiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }
}
