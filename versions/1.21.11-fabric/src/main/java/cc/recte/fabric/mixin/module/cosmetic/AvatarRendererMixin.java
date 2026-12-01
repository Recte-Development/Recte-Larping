package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.BodyShapes;
import cc.recte.fabric.cosmetic.CharacterView;
import cc.recte.fabric.cosmetic.CosmeticHatsLayer;
import cc.recte.fabric.cosmetic.CosmeticKorbloxLayer;
import cc.recte.fabric.cosmetic.CosmeticWingsLayer;
import cc.recte.fabric.cosmetic.OwnedPlayerModel;
import cc.recte.module.impl.HeadlessKorblox;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void recte$cosmetics$addCosmeticLayers(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
        AvatarRenderer<?> renderer = (AvatarRenderer<?>) (Object) this;
        ((OwnedPlayerModel) renderer.getModel()).recte$cosmetics$markOwned();
        BodyShapes.tag(renderer.getModel(), BodyShapes.Kind.SKIN);
        LivingEntityRendererAccessor layers = (LivingEntityRendererAccessor) renderer;
        layers.recte$cosmetics$addLayer(new CosmeticWingsLayer(renderer));
        layers.recte$cosmetics$addLayer(new CosmeticHatsLayer(renderer));
        layers.recte$cosmetics$addLayer(new CosmeticKorbloxLayer(renderer));
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void recte$cosmetics$showCharacter(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        CharacterView.replace(avatar, state);
    }

    /** With Hide Helmets, nothing draws on a hidden head: no helmet, carried block, pumpkin or skull. */
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void recte$cosmetics$clearHiddenHead(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (CosmeticKorbloxLayer.headLevel(avatar) == HeadlessKorblox.HEAD_AND_HELMET_HIDDEN) {
            state.headEquipment = ItemStack.EMPTY;
            state.headItem.clear();
            state.wornHeadType = null;
            state.wornHeadProfile = null;
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void recte$cosmetics$extractShapes(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        BodyShapes.extract(avatar, state, partialTick);
    }
}
