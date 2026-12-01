package cc.recte.forge.mixin.module.guiworld;

import cc.recte.Recte;
import cc.recte.forge.guiworld.ForgeWorldView;
import cc.recte.forge.guiworld.GlWarp;
import cc.recte.forge.guiworld.MenuView;
import cc.recte.forge.guiworld.WarpedScreen;
import cc.recte.forge.platform.ForgePlatform;
import cc.recte.forge.platform.GuiRenderer;
import cc.recte.module.impl.GuiAnimation;
import cc.recte.module.impl.Ui3d;
import cc.recte.module.impl.WorldMenu;
import cc.recte.module.impl.guiworld.CameraFrame;
import cc.recte.module.impl.guiworld.Homography;
import cc.recte.module.impl.guiworld.Pose;
import cc.recte.module.impl.guiworld.WorldView;
import cc.recte.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.ForgeHooksClient;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.FloatBuffer;

/**
 * Camera and screen hooks of GUI Animation, 3D UI and the 3D Click UI. A priority above the default applies these
 * last, so the camera changes at the end of orientCamera come after SmoothCamera's.
 */
@Mixin(value = EntityRenderer.class, priority = 1100)
public abstract class EntityRendererMixin {
    @Shadow
    private Minecraft mc;
    // Static, as Mixin 0.7 drops all but the last instance field initialiser of a mixin.
    @Unique
    private static final FloatBuffer recte$guiworld$beforeCamera = BufferUtils.createFloatBuffer(16);
    @Unique
    private static final FloatBuffer recte$guiworld$matrix = BufferUtils.createFloatBuffer(16);
    @Unique
    private boolean recte$guiworld$worldFov;
    @Unique
    private boolean recte$guiworld$warped;
    @Unique
    private boolean recte$guiworld$scaled;

    @Shadow
    public abstract void setupOverlayRendering();

    @Inject(method = "updateCameraAndRender", at = @At("HEAD"))
    private void recte$guiworld$takeView(float partialTicks, long nanoTime, CallbackInfo ci) {
        int perspective = mc.gameSettings.thirdPersonView;
        Ui3d ui = Ui3d.active();
        int switchTo = ui == null ? Ui3d.releaseInactive(perspective)
                : ui.updateCamera(MenuView.isViewAvailable(), MenuView.isMenuOpen(ui), perspective);
        if (switchTo != Ui3d.KEEP) {
            mc.gameSettings.thirdPersonView = switchTo;
            GuiAnimation animation = GuiAnimation.active();
            if (animation != null) {
                animation.skipPerspectiveEase(switchTo);
            }
        }
    }

    /** The 3D Click UI's panel goes first, under the HUD; 3D UI's Show HUD off leaves the HUD out. */
    @Redirect(method = "updateCameraAndRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiIngame;renderGameOverlay(F)V"))
    private void recte$guiworld$drawHud(GuiIngame hud, float partialTicks) {
        WorldMenu menu = WorldMenu.active();
        WorldMenu.Frame frame = menu == null ? null : menu.prepare();
        if (frame != null) {
            setupOverlayRendering();
            GuiRenderer renderer = ((ForgePlatform) Recte.platform()).renderer();
            GlWarp clipper = new GlWarp();
            GlWarp.push(frame.projection);
            renderer.beginFrame(new ScaledResolution(mc).getScaleFactor());
            try {
                menu.draw(frame, renderer, Recte.platform().fonts(), clipper, partialTicks);
            } finally {
                renderer.endFrame();
                clipper.unclip();
                GlWarp.pop();
            }
        }
        Ui3d ui = Ui3d.active();
        if (ui == null || !ui.hidesHud(MenuView.isMenuOpen(ui))) {
            hud.renderGameOverlay(partialTicks);
        }
    }

    /**
     * Container screens: GUI Animation grows them in around the center and 3D UI turns them aside, with its own
     * backdrop behind. The mouse coordinates the screen draws with go through both backwards. A redirect rather
     * than @ModifyArgs: Mixin 0.7's generated Args class names the deobfuscated GuiScreen and fails in a release game.
     */
    @Redirect(method = "updateCameraAndRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;drawScreen(Lnet/minecraft/client/gui/GuiScreen;IIF)V"))
    private void recte$guiworld$drawScreen(GuiScreen screen, int mouseX, int mouseY, float partialTicks) {
        boolean container = screen instanceof GuiContainer;
        Homography warp = null;
        Ui3d ui = Ui3d.active();
        if (ui != null && container) {
            double[] own = MenuView.containerBox((GuiContainer) screen);
            boolean open = MenuView.isViewAvailable() && MenuView.isMenu(ui, screen);
            warp = ui.warp(open, null, own, screen.width, screen.height);
        }
        GuiAnimation animation = GuiAnimation.active();
        float scale = container && animation != null && animation.animatesContainers()
                ? animation.containerScale(((WarpedScreen) screen).recte$guiworld$openedAt(), System.nanoTime()) : 1f;
        ((WarpedScreen) screen).recte$guiworld$drawnWith(warp, scale);
        if (warp == null && scale == 1f) {
            ForgeHooksClient.drawScreen(screen, mouseX, mouseY, partialTicks);
            return;
        }
        double x = mouseX;
        double y = mouseY;
        if (warp != null) {
            float backdrop = ui.backdropOpacity(true);
            if (backdrop > 0.01f) {
                GuiRenderer renderer = ((ForgePlatform) Recte.platform()).renderer();
                renderer.beginFrame(new ScaledResolution(mc).getScaleFactor());
                renderer.verticalGradient(0, 0, screen.width, screen.height, Ui3d.backdropTop(backdrop),
                        Ui3d.backdropBottom(backdrop));
                renderer.endFrame();
            }
            double[] onScreen = warp.inverse(x, y);
            x = Math.floor(onScreen[0]);
            y = Math.floor(onScreen[1]);
            GlWarp.push(warp);
            recte$guiworld$warped = true;
        }
        if (scale != 1f) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(screen.width / 2f, screen.height / 2f, 0);
            GlStateManager.scale(scale, scale, 1);
            GlStateManager.translate(-screen.width / 2f, -screen.height / 2f, 0);
            x = Math.round(GuiAnimation.towardCenter(x, screen.width / 2.0, scale));
            y = Math.round(GuiAnimation.towardCenter(y, screen.height / 2.0, scale));
            recte$guiworld$scaled = true;
        }
        ForgeHooksClient.drawScreen(screen, (int) x, (int) y, partialTicks);
    }

    @Inject(method = "updateCameraAndRender", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraftforge/client/ForgeHooksClient;drawScreen(Lnet/minecraft/client/gui/GuiScreen;IIF)V"))
    private void recte$guiworld$endScreen(float partialTicks, long nanoTime, CallbackInfo ci) {
        if (recte$guiworld$scaled) {
            GlStateManager.popMatrix();
            recte$guiworld$scaled = false;
        }
        if (recte$guiworld$warped) {
            GlWarp.pop();
            recte$guiworld$warped = false;
        }
    }

    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;dispatchRenderLast(Lnet/minecraft/client/renderer/RenderGlobal;F)V"))
    private void recte$guiworld$captureCamera(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        ForgeWorldView.capture(partialTicks);
    }

    @Inject(method = "getFOVModifier", at = @At("HEAD"))
    private void recte$guiworld$noteFovUse(float partialTicks, boolean useFOVSetting,
                                           CallbackInfoReturnable<Float> cir) {
        recte$guiworld$worldFov = useFOVSetting;
    }

    /** Camera Zoom smooths the world's field of view before Forge's event, where Custom FOV and Zoom may change it. */
    @ModifyArg(method = "getFOVModifier", index = 4, at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;getFOVModifier(Lnet/minecraft/client/renderer/EntityRenderer;Lnet/minecraft/entity/Entity;Lnet/minecraft/block/state/IBlockState;DF)F"))
    private float recte$guiworld$smoothFov(float fov) {
        GuiAnimation animation = GuiAnimation.active();
        return animation != null && recte$guiworld$worldFov ? animation.smoothFov(fov, System.nanoTime()) : fov;
    }

    @Inject(method = "orientCamera", at = @At("HEAD"))
    private void recte$guiworld$noteCamera(float partialTicks, CallbackInfo ci) {
        recte$guiworld$beforeCamera.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, recte$guiworld$beforeCamera);
    }

    /** Perspective Change: the third person distance, before vanilla stops it short of walls. */
    @ModifyVariable(method = "orientCamera", at = @At(value = "STORE", ordinal = 0), index = 10)
    private double recte$guiworld$easeDistance(double distance) {
        GuiAnimation animation = GuiAnimation.active();
        if (animation == null || !animation.easesPerspective()) {
            return distance;
        }
        return distance * animation.perspectiveProgress(mc.gameSettings.thirdPersonView, true);
    }

    @Inject(method = "orientCamera", at = @At("TAIL"))
    private void recte$guiworld$placeCamera(float partialTicks, CallbackInfo ci) {
        Entity entity = mc.getRenderViewEntity();
        if (entity == null) {
            return;
        }
        double[] feet = {entity.prevPosX + (entity.posX - entity.prevPosX) * partialTicks,
                entity.prevPosY + (entity.posY - entity.prevPosY) * partialTicks,
                entity.prevPosZ + (entity.posZ - entity.prevPosZ) * partialTicks};
        float yaw = entity.prevRotationYaw + (entity.rotationYaw - entity.prevRotationYaw) * partialTicks;
        float pitch = entity.prevRotationPitch + (entity.rotationPitch - entity.prevRotationPitch) * partialTicks;
        boolean sleeping = entity instanceof EntityLivingBase && ((EntityLivingBase) entity).isPlayerSleeping();
        GuiAnimation animation = GuiAnimation.active();
        if (animation != null && animation.easesPerspective() && mc.gameSettings.thirdPersonView == 0 && !sleeping) {
            float back = animation.perspectiveProgress(GuiAnimation.FIRST_PERSON, false);
            if (back > 0.001f) {
                double[] eye = {feet[0], feet[1] + entity.getEyeHeight(), feet[2]};
                double[] forward = Pose.forward(yaw, pitch);
                double distance = recte$guiworld$clearBehind(eye, forward, 4.0 * back);
                // Pushing the world along the view moves the camera back along it.
                GlStateManager.translate((float) (forward[0] * distance), (float) (forward[1] * distance),
                        (float) (forward[2] * distance));
            }
        }
        Ui3d ui = Ui3d.active();
        if (ui == null) {
            return;
        }
        recte$guiworld$matrix.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, recte$guiworld$matrix);
        float[] view = new float[16];
        recte$guiworld$matrix.get(view);
        float[] none = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
        double[] camera = new CameraFrame(feet[0], feet[1], feet[2], view, none, 70, 70).position();
        Pose pose = ui.cameraPose(MenuView.isMenuOpen(ui), camera, yaw, pitch, feet, entity.getEyeHeight(),
                entity.height, 1.0, yaw, Services.get(WorldView.class));
        if (pose == null) {
            return;
        }
        // The camera's own transform replaces vanilla's, after the hurt and bobbing effects that came before it.
        recte$guiworld$beforeCamera.rewind();
        GL11.glLoadMatrix(recte$guiworld$beforeCamera);
        GlStateManager.rotate((float) pose.pitch, 1, 0, 0);
        GlStateManager.rotate((float) pose.yaw + 180f, 0, 1, 0);
        GlStateManager.translate((float) (feet[0] - pose.x), (float) (feet[1] - pose.y), (float) (feet[2] - pose.z));
    }

    /** How far the camera may go back from the eye before a block's face, as vanilla's third person checks it. */
    @Unique
    private double recte$guiworld$clearBehind(double[] eye, double[] forward, double distance) {
        WorldView world = Services.get(WorldView.class);
        double clear = distance;
        for (int corner = 0; corner < 8; corner++) {
            double dx = ((corner & 1) * 2 - 1) * 0.1;
            double dy = ((corner >> 1 & 1) * 2 - 1) * 0.1;
            double dz = ((corner >> 2 & 1) * 2 - 1) * 0.1;
            double hit = world.clip(eye[0] + dx, eye[1] + dy, eye[2] + dz, eye[0] - forward[0] * distance + dx + dz,
                    eye[1] - forward[1] * distance + dy, eye[2] - forward[2] * distance + dz);
            clear = Math.min(clear, hit);
        }
        return clear;
    }
}
