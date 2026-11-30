package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.CrystalRenderer;
import cc.recte.fabric.chams.CrystalStateAccess;
import cc.recte.module.impl.CrystalChams;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Crystal Chams' size, bob, base and colors on the vanilla end crystal, and the id Crystal View reads. */
@Mixin(EndCrystalRenderer.class)
public abstract class CrystalRendererMixin {
    private static final String recte$chams$SUBMIT =
            "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
                    + "Lnet/minecraft/client/renderer/state/CameraRenderState;)V";

    @WrapOperation(method = recte$chams$SUBMIT, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
    private void recte$chams$scaleCrystal(PoseStack poseStack, float x, float y, float z, Operation<Void> original) {
        CrystalChams chams = CrystalChams.enabled();
        float size = chams == null ? 1 : chams.scale();
        original.call(poseStack, x * size, y * size, z * size);
    }

    @WrapOperation(method = recte$chams$SUBMIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;"
                    + "Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/rendertype/RenderType;III"
                    + "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    @SuppressWarnings("unchecked")
    private void recte$chams$submitCrystal(SubmitNodeCollector collector, Model<?> model, Object state,
                                           PoseStack poseStack, RenderType renderType, int light, int overlay,
                                           int outlineColor, ModelFeatureRenderer.CrumblingOverlay crumbling,
                                           Operation<Void> original) {
        CrystalRenderer.submitVanilla(collector, (Model<? super EndCrystalRenderState>) model,
                (EndCrystalRenderState) state, poseStack, renderType, light, overlay, outlineColor, crumbling,
                () -> original.call(collector, model, state, poseStack, renderType, light, overlay, outlineColor,
                        crumbling));
    }

    /** Scales the bob, not the crystal's resting height under it. */
    @Inject(method = "getY", at = @At("RETURN"), cancellable = true)
    private static void recte$chams$bob(float age, CallbackInfoReturnable<Float> cir) {
        CrystalChams chams = CrystalChams.enabled();
        if (chams != null) {
            cir.setReturnValue((cir.getReturnValueF() + 1.4F) * chams.bounceScale() - 1.4F);
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;"
            + "Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;F)V", at = @At("TAIL"))
    private void recte$chams$base(EndCrystal crystal, EndCrystalRenderState state, float partialTick,
                                  CallbackInfo ci) {
        ((CrystalStateAccess) state).recte$chams$id(crystal.getId());
        CrystalChams chams = CrystalChams.enabled();
        Boolean showsBase = chams == null ? null : chams.showsBase();
        if (showsBase != null) {
            state.showsBottom = showsBase;
        }
    }
}
