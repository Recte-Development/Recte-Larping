package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.guiworld.WorldPass;
import cc.recte.module.impl.Ui3d;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 3D UI: Player Facing turns the player only while entities are drawn into the world, and while the camera is
 * still inside the player's head the player is drawn as in first person, which is not at all.
 */
@Mixin(RenderGlobal.class)
public abstract class RenderGlobalMixin {
    /** The perspective to put back after the entities, or -1 when it was left alone. */
    @Unique
    private int recte$guiworld$perspective = -1;

    @Inject(method = "renderEntities", at = @At("HEAD"))
    private void recte$guiworld$startEntities(Entity viewer, ICamera camera, float partialTicks, CallbackInfo ci) {
        WorldPass.setDrawing(true);
        Ui3d ui = Ui3d.active();
        if (ui != null && ui.hidesPlayer()) {
            Minecraft minecraft = Minecraft.getMinecraft();
            recte$guiworld$perspective = minecraft.gameSettings.thirdPersonView;
            minecraft.gameSettings.thirdPersonView = 0;
        }
    }

    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void recte$guiworld$endEntities(Entity viewer, ICamera camera, float partialTicks, CallbackInfo ci) {
        WorldPass.setDrawing(false);
        if (recte$guiworld$perspective >= 0) {
            Minecraft.getMinecraft().gameSettings.thirdPersonView = recte$guiworld$perspective;
            recte$guiworld$perspective = -1;
        }
    }
}
