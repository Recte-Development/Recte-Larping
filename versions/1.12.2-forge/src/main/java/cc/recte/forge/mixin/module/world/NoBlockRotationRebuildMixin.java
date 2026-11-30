package cc.recte.forge.mixin.module.world;

import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reloads every chunk renderer once No Block Rotation is toggled, since meshes keep the variants they were built
 * with. Checked where vanilla checks for a render distance change.
 */
@Mixin(RenderGlobal.class)
public abstract class NoBlockRotationRebuildMixin {
    @Unique
    private boolean recte$world$uniformSeed;

    @Shadow
    public abstract void loadRenderers();

    @Inject(method = "loadRenderers", at = @At("HEAD"))
    private void recte$world$recordSeed(CallbackInfo ci) {
        recte$world$uniformSeed = EnabledModules.get(NoBlockRotation.class) != null;
    }

    @Inject(method = "setupTerrain", at = @At("HEAD"))
    private void recte$world$reloadAfterToggle(Entity viewEntity, double partialTicks, ICamera camera, int frameCount,
                                               boolean playerSpectator, CallbackInfo ci) {
        if ((EnabledModules.get(NoBlockRotation.class) != null) != recte$world$uniformSeed) {
            loadRenderers();
        }
    }
}
