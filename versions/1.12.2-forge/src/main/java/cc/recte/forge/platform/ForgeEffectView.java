package cc.recte.forge.platform;

import cc.recte.platform.EffectView;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.PotionEffect;

final class ForgeEffectView implements EffectView {
    private final PotionEffect effect;

    ForgeEffectView(PotionEffect effect) {
        this.effect = effect;
    }

    PotionEffect effect() {
        return effect;
    }

    @Override
    public String name() {
        return I18n.format(effect.getEffectName());
    }

    @Override
    public int amplifier() {
        return effect.getAmplifier();
    }

    /** The server caps durations at 32767 ticks and flags capped effects, which the inventory shows as **:**. */
    @Override
    public int durationTicks() {
        return effect.getIsPotionDurationMax() ? -1 : effect.getDuration();
    }

    @Override
    public boolean isBeneficial() {
        return effect.getPotion().isBeneficial();
    }
}
