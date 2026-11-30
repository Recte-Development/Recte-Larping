package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.guiworld.GuiRenderStateAccess;
import cc.recte.fabric.guiworld.GuiWarps;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ScreenArea;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 3D UI and 3D Click UI: tells {@link GuiWarps} how many strata there are, what bounds elements are placed with
 * and which stratum the GUI renderer is walking, so it can draw warped strata through their homography.
 */
@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateMixin implements GuiRenderStateAccess {
    @Shadow
    @Final
    private List<?> strata;

    @Override
    public int recte$guiworld$strataCount() {
        return strata.size();
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void recte$guiworld$reset(CallbackInfo ci) {
        GuiWarps.reset();
    }

    @Inject(method = "findAppropriateNode", at = @At("HEAD"))
    private void recte$guiworld$place(ScreenArea area, CallbackInfoReturnable<Boolean> cir) {
        GuiWarps.placed(area.bounds());
    }

    @ModifyArg(method = "traverse(Ljava/util/function/Consumer;Lnet/minecraft/client/gui/render/state/GuiRenderState$TraverseRange;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;"))
    private int recte$guiworld$walk(int stratum) {
        GuiWarps.walk(stratum);
        return stratum;
    }
}
