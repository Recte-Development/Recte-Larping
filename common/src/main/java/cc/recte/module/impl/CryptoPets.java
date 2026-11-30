package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.BlockClip;
import cc.recte.module.impl.cosmetic.CoinRing;
import cc.recte.module.impl.cosmetic.CryptoCoin;
import cc.recte.module.impl.cosmetic.PetMeshes;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Crypto coins circling the local player. Versions advance the ring once per rendered frame from their world pass
 * and draw it there; only you see it.
 */
public final class CryptoPets extends Module {
    private final NumberSetting count = add(new NumberSetting("Count", "How many coins circle you", 5, 1, 12, 1));
    private final NumberSetting size = add(new NumberSetting("Size", "Coin size", 1.3, 0.5, 2.5, 0.05));
    private final NumberSetting radius = add(new NumberSetting("Radius", "Distance from you in blocks",
            1.2, 0.6, 3.0, 0.05));
    private final NumberSetting orbitSpeed = add(new NumberSetting("Orbit speed", "How fast the ring turns",
            1.0, 0.0, 3.0, 0.05));
    private final BooleanSetting sparkleTrail = add(new BooleanSetting("Sparkle trail", "Sparks follow each coin",
            true));
    private final BooleanSetting inFirstPerson = add(new BooleanSetting("In first person",
            "Show the coins in first person", true));
    private final Map<CryptoCoin, BooleanSetting> included = new EnumMap<CryptoCoin, BooleanSetting>(CryptoCoin.class);
    private final CoinRing ring = new CoinRing();
    private long ticks;

    public CryptoPets() {
        super("Crypto Pets", "Crypto coins that spin around you", Category.COSMETICS);
        for (Setting<?> ring : new Setting<?>[] {count, size, radius, orbitSpeed, sparkleTrail, inFirstPerson}) {
            ring.inSection("Ring");
        }
        for (CryptoCoin coin : CryptoCoin.values()) {
            BooleanSetting toggle = add(new BooleanSetting(coin.label(), "Include " + coin.label() + " coins", true));
            toggle.inSection("Coins");
            included.put(coin, toggle);
        }
    }

    @Override
    protected void onEnable() {
        ring.reset();
    }

    @Override
    protected void onDisable() {
        ring.reset();
    }

    /** Game time stops while the game is paused, and the ring with it. */
    @Override
    public void onTick() {
        ticks++;
    }

    @Override
    public String status() {
        return isEnabled() && PetMeshes.coin() == null ? "The coin model failed to load; see the log" : "";
    }

    /**
     * Advances the ring to this frame; returns whether it has anything to draw. See {@link CoinRing#update} for the
     * arguments.
     */
    public boolean update(float partialTicks, Object level, double eyeX, double eyeY, double eyeZ, boolean swinging,
            int swingProgress, boolean firstPerson, BlockClip blocks) {
        if (PetMeshes.coin() == null) {
            return false;
        }
        List<CryptoCoin> kinds = new ArrayList<CryptoCoin>(included.size());
        for (Map.Entry<CryptoCoin, BooleanSetting> entry : included.entrySet()) {
            if (entry.getValue().isOn()) {
                kinds.add(entry.getKey());
            }
        }
        return ring.update((ticks + partialTicks) * 0.05, level, eyeX, eyeY, eyeZ, swinging, swingProgress,
                firstPerson, blocks, count.intValue(), size.get(), radius.get(), orbitSpeed.get(),
                sparkleTrail.isOn(), inFirstPerson.isOn(), kinds);
    }

    public CoinRing ring() {
        return ring;
    }

    /** The Size setting, which also sizes the sparks. */
    public double coinSize() {
        return size.get();
    }
}
