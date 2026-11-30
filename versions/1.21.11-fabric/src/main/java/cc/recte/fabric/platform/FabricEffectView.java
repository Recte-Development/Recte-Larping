package cc.recte.fabric.platform;

import cc.recte.platform.EffectView;
import net.minecraft.world.effect.MobEffectInstance;

record FabricEffectView(MobEffectInstance instance) implements EffectView {
    @Override
    public String name() {
        return instance.getEffect().value().getDisplayName().getString();
    }

    @Override
    public int amplifier() {
        return instance.getAmplifier();
    }

    /** Vanilla's infinite duration is already -1. */
    @Override
    public int durationTicks() {
        return instance.getDuration();
    }

    @Override
    public boolean isBeneficial() {
        return instance.getEffect().value().isBeneficial();
    }
}
