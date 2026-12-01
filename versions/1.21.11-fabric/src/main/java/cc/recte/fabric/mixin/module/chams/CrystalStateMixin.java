package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.CrystalStateAccess;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EndCrystalRenderState.class)
public abstract class CrystalStateMixin implements CrystalStateAccess {
    @Unique
    private int recte$chams$id = Integer.MIN_VALUE;

    @Override
    public int recte$chams$id() {
        return recte$chams$id;
    }

    @Override
    public void recte$chams$id(int id) {
        recte$chams$id = id;
    }
}
