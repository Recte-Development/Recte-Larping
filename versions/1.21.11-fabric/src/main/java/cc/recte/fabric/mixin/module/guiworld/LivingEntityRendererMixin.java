package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.guiworld.MenuView;
import cc.recte.module.impl.Ui3d;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D UI's Player Facing: your model turns toward the camera, or by Player Turn, while a 3D menu is open. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("RETURN"))
    private void recte$guiworld$face(LivingEntity entity, LivingEntityRenderState state, float partialTick,
                                     CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        Ui3d ui = Ui3d.active();
        if (ui == null || entity != minecraft.player) {
            return;
        }
        Vec3 eye = entity.getEyePosition(partialTick);
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        float[] target = ui.lookTarget(MenuView.isMenuOpen(ui), entity.getViewYRot(partialTick),
                new double[]{eye.x, eye.y, eye.z}, new double[]{camera.x, camera.y, camera.z});
        if (target == null) {
            return;
        }
        float body = Ui3d.turnToward(state.bodyRot, target);
        float head = Ui3d.turnToward(state.bodyRot + state.yRot, target);
        state.bodyRot = body;
        state.yRot = Ui3d.wrapDegrees(head - body);
        state.xRot = Ui3d.tiltToward(state.xRot, target);
    }
}
