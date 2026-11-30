package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.AnimatedModel;
import cc.recte.forge.anim.ModelAnimation;
import cc.recte.forge.anim.PlayerAnimation;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses every biped model drawn for the local player: its skin and its armor. */
@Mixin(ModelBiped.class)
public abstract class ModelBipedMixin implements AnimatedModel {
    @Unique
    private ModelAnimation recte$anim$animation;

    @Override
    public ModelAnimation recte$anim$animation() {
        if (recte$anim$animation == null) {
            recte$anim$animation = new ModelAnimation((ModelBiped) (Object) this);
        }
        return recte$anim$animation;
    }

    @Inject(method = "setRotationAngles(FFFFFFLnet/minecraft/entity/Entity;)V", at = @At("HEAD"))
    private void recte$anim$restore(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                               float headPitch, float scale, Entity entity, CallbackInfo ci) {
        if (recte$anim$animation != null) {
            recte$anim$animation.restore();
        }
    }

    @Inject(method = "setRotationAngles(FFFFFFLnet/minecraft/entity/Entity;)V", at = @At("TAIL"))
    private void recte$anim$animate(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                               float headPitch, float scale, Entity entity, CallbackInfo ci) {
        PlayerAnimation.pose((ModelBiped) (Object) this, entity, limbSwing, limbSwingAmount);
    }
}
