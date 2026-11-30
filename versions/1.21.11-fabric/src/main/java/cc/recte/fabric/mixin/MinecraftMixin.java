package cc.recte.fabric.mixin;

import cc.recte.Recte;
import cc.recte.fabric.platform.HostScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    public @Nullable ClientLevel level;
    @Shadow
    private boolean clientLevelTeardownInProgress;

    @Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
    private void recte$createTitle(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(Recte.NAME + " 1.21.11");
    }

    // Vanilla shows a title screen when handed one, and when handed null outside a world.
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private @Nullable Screen recte$replaceTitleScreen(@Nullable Screen screen) {
        boolean titleScreen = screen instanceof TitleScreen
                || screen == null && level == null && !clientLevelTeardownInProgress;
        return titleScreen ? new HostScreen(Recte.createMainMenu(), null) : screen;
    }
}
