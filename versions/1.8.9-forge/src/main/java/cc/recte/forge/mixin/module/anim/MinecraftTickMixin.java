package cc.recte.forge.mixin.module.anim;

import cc.recte.Recte;
import cc.recte.forge.anim.LocalEmoteHost;
import cc.recte.module.impl.Emotes;
import cc.recte.module.impl.IdleEmote;
import cc.recte.module.impl.Yart;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftTickMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void recte$anim$tickEmotes(CallbackInfo ci) {
        Emotes emotes = Recte.modules().get(Emotes.class);
        IdleEmote idle = Recte.modules().get(IdleEmote.class);
        if (emotes.isEnabled() || idle.isEnabled()) {
            emotes.tick(LocalEmoteHost.INSTANCE);
            idle.tick(LocalEmoteHost.INSTANCE);
        }
        Recte.modules().get(Yart.class).tick(LocalEmoteHost.INSTANCE);
    }
}
