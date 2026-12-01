package cc.recte.forge.mixin.module.world2;

import cc.recte.forge.world2.TimeCommand;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ClientCommandHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class TimeCommandMixin {
    @Inject(method = "startGame", at = @At("TAIL"))
    private void recte$world2$registerTimeCommand(CallbackInfo ci) {
        ClientCommandHandler.instance.registerCommand(new TimeCommand());
    }
}
