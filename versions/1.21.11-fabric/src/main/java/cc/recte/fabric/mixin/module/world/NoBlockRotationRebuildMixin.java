package cc.recte.fabric.mixin.module.world;

import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rebuilds every section once No Block Rotation is toggled, since meshes keep the seed they were built with. */
@Mixin(LevelRenderer.class)
public abstract class NoBlockRotationRebuildMixin {
    @Shadow
    private ClientLevel level;

    @Unique
    private boolean recte$world$uniformSeed;

    @Shadow
    public abstract void allChanged();

    @Inject(method = "allChanged", at = @At("HEAD"))
    private void recte$world$recordSeed(CallbackInfo ci) {
        recte$world$uniformSeed = EnabledModules.get(NoBlockRotation.class) != null;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void recte$world$rebuildAfterToggle(Camera camera, CallbackInfo ci) {
        if (level != null && (EnabledModules.get(NoBlockRotation.class) != null) != recte$world$uniformSeed) {
            allChanged();
        }
    }
}
