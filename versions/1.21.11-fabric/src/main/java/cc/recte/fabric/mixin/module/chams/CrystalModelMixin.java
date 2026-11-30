package cc.recte.fabric.mixin.module.chams;

import cc.recte.module.impl.CrystalChams;
import net.minecraft.client.model.object.crystal.EndCrystalModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Crystal Chams' spin rate on the vanilla end crystal's three turning parts. */
@Mixin(EndCrystalModel.class)
public abstract class CrystalModelMixin {
    private static final String recte$chams$SETUP =
            "setupAnim(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;)V";

    @ModifyArg(method = recte$chams$SETUP, at = @At(value = "INVOKE",
            target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;"))
    private float recte$chams$spinOuter(float degrees) {
        return degrees * recte$chams$spinScale();
    }

    @ModifyArg(method = recte$chams$SETUP, at = @At(value = "INVOKE",
            target = "Lorg/joml/Quaternionf;rotateY(F)Lorg/joml/Quaternionf;"))
    private float recte$chams$spinInner(float radians) {
        return radians * recte$chams$spinScale();
    }

    @Unique
    private static float recte$chams$spinScale() {
        CrystalChams chams = CrystalChams.enabled();
        return chams == null ? 1 : chams.spinScale();
    }
}
