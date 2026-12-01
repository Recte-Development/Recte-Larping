package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.guiworld.MenuView;
import cc.recte.forge.guiworld.WorldPass;
import cc.recte.module.impl.Ui3d;
import cc.recte.module.impl.guiworld.CameraFrame;
import cc.recte.module.impl.guiworld.WorldView;
import cc.recte.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 3D UI's Player Facing: your model turns toward the camera, or by Player Turn, while a 3D menu is open. The turn
 * is set on the player for the one draw in the world, and the inventory's own preview keeps its pose.
 */
@Mixin(RenderPlayer.class)
public abstract class RenderPlayerMixin {
    @Unique
    private float[] recte$guiworld$saved;

    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("HEAD"))
    private void recte$guiworld$face(AbstractClientPlayer player, double x, double y, double z, float yaw,
                                     float partialTicks, CallbackInfo ci) {
        recte$guiworld$saved = null;
        Minecraft minecraft = Minecraft.getMinecraft();
        Ui3d ui = Ui3d.active();
        CameraFrame frame = Services.get(WorldView.class).camera();
        if (ui == null || player != minecraft.thePlayer || !WorldPass.isDrawing() || frame == null) {
            return;
        }
        double[] eye = {player.prevPosX + (player.posX - player.prevPosX) * partialTicks,
                player.prevPosY + (player.posY - player.prevPosY) * partialTicks + player.getEyeHeight(),
                player.prevPosZ + (player.posZ - player.prevPosZ) * partialTicks};
        float viewYaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
        float[] target = ui.lookTarget(MenuView.isMenuOpen(ui), viewYaw, eye, frame.position());
        if (target == null) {
            return;
        }
        recte$guiworld$saved = new float[]{player.prevRenderYawOffset, player.renderYawOffset,
                player.prevRotationYawHead, player.rotationYawHead, player.prevRotationPitch, player.rotationPitch};
        float body = player.prevRenderYawOffset + (player.renderYawOffset - player.prevRenderYawOffset) * partialTicks;
        float head = player.prevRotationYawHead + (player.rotationYawHead - player.prevRotationYawHead) * partialTicks;
        float pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
        player.prevRenderYawOffset = player.renderYawOffset = Ui3d.turnToward(body, target);
        player.prevRotationYawHead = player.rotationYawHead = Ui3d.turnToward(head, target);
        player.prevRotationPitch = player.rotationPitch = Ui3d.tiltToward(pitch, target);
    }

    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("RETURN"))
    private void recte$guiworld$restore(AbstractClientPlayer player, double x, double y, double z, float yaw,
                                        float partialTicks, CallbackInfo ci) {
        float[] saved = recte$guiworld$saved;
        if (saved == null) {
            return;
        }
        recte$guiworld$saved = null;
        player.prevRenderYawOffset = saved[0];
        player.renderYawOffset = saved[1];
        player.prevRotationYawHead = saved[2];
        player.rotationYawHead = saved[3];
        player.prevRotationPitch = saved[4];
        player.rotationPitch = saved[5];
    }
}
