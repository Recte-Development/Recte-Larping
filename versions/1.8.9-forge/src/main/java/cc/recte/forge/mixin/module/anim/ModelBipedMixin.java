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
    private ModelAnimation recte$animation;

    @Override
    public ModelAnimation recte$animation() {
        if (recte$animation == null) {
            recte$animation = new ModelAnimation((ModelBiped) (Object) this);
        }
        return recte$animation;
    }

    @Inject(method = "setRotationAngles(FFFFFFLnet/minecraft/entity/Entity;)V", at = @At("HEAD"))
    private void recte$restore(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                               float headPitch, float scale, Entity entity, CallbackInfo ci) {
        if (recte$animation != null) {
            recte$animation.restore();
        }
    }

    @Inject(method = "setRotationAngles(FFFFFFLnet/minecraft/entity/Entity;)V", at = @At("TAIL"))
    private void recte$animate(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                               float headPitch, float scale, Entity entity, CallbackInfo ci) {
        PlayerAnimation.pose((ModelBiped) (Object) this, entity, limbSwing, limbSwingAmount);
    }
}
