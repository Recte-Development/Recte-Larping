package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.BodyShapes;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tags the player renderer's chestplate and leggings models for boobs and butt in the armor's texture; other mobs'
 * armor stays as it is. The constructor without baby models passes the adult set twice.
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {
    @Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/RenderLayerParent;Lnet/minecraft/client/renderer/entity/ArmorModelSet;Lnet/minecraft/client/renderer/entity/ArmorModelSet;Lnet/minecraft/client/renderer/entity/layers/EquipmentLayerRenderer;)V",
            at = @At("TAIL"))
    private void recte$cosmetics$tagArmorShapes(RenderLayerParent<?, ?> parent, ArmorModelSet<?> adult,
                                                ArmorModelSet<?> baby, EquipmentLayerRenderer equipment,
                                                CallbackInfo ci) {
        if (parent instanceof AvatarRenderer) {
            BodyShapes.tag(adult.chest(), BodyShapes.Kind.CHESTPLATE);
            BodyShapes.tag(baby.chest(), BodyShapes.Kind.CHESTPLATE);
            BodyShapes.tag(adult.legs(), BodyShapes.Kind.LEGGINGS);
            BodyShapes.tag(baby.legs(), BodyShapes.Kind.LEGGINGS);
        }
    }
}
