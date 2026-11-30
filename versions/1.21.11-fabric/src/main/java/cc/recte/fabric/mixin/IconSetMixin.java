package cc.recte.fabric.mixin;

import cc.recte.Recte;
import com.mojang.blaze3d.platform.IconSet;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Swaps Minecraft's window icons for Recte's; vanilla's window code still sets them. They are read from the mod
 * jar, since the window opens before any resources are loaded.
 */
@Mixin(IconSet.class)
public abstract class IconSetMixin {
    @Inject(method = "getStandardIcons", at = @At("HEAD"), cancellable = true)
    private void recte$getStandardIcons(PackResources pack, CallbackInfoReturnable<List<IoSupplier<InputStream>>> cir) {
        cir.setReturnValue(List.of(recte$icon("icon_16x16.png"), recte$icon("icon_32x32.png")));
    }

    @Unique
    private static IoSupplier<InputStream> recte$icon(String name) {
        String path = "assets/recte/icons/" + name;
        return FabricLoader.getInstance().getModContainer(Recte.MOD_ID)
                .flatMap(mod -> mod.findPath(path))
                .map(IoSupplier::create)
                .orElse(() -> {
                    throw new FileNotFoundException(path);
                });
    }
}
