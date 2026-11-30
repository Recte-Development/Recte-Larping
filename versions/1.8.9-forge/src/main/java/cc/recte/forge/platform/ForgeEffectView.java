package cc.recte.forge.platform;

import cc.recte.platform.EffectView;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/** A status effect for common code; the GUI renderer draws its icon from the game's inventory sheet. */
final class ForgeEffectView implements EffectView {
    final PotionEffect effect;

    ForgeEffectView(PotionEffect effect) {
        this.effect = effect;
    }

    Potion potion() {
        return Potion.potionTypes[effect.getPotionID()];
    }

    @Override
    public String name() {
        return I18n.format(effect.getEffectName());
    }

    @Override
    public int amplifier() {
        return effect.getAmplifier();
    }

    /** Servers flag effects without an end, which vanilla shows as "**:**". */
    @Override
    public int durationTicks() {
        return effect.getIsPotionDurationMax() ? -1 : effect.getDuration();
    }

    @Override
    public boolean isBeneficial() {
        return !potion().isBadEffect();
    }
}
