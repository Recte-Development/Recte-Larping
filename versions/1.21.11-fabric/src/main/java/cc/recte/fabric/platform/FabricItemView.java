package cc.recte.fabric.platform;

import cc.recte.platform.ItemView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** A live stack: counts and durability read as they are when asked. */
record FabricItemView(ItemStack stack) implements ItemView {
    /** Null for an empty stack, as the API reports empty slots. */
    static @Nullable ItemView of(ItemStack stack) {
        return stack.isEmpty() ? null : new FabricItemView(stack);
    }

    @Override
    public String id() {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    @Override
    public String name() {
        return stack.getHoverName().getString();
    }

    @Override
    public int count() {
        return stack.getCount();
    }

    @Override
    public int damage() {
        return stack.isDamageableItem() ? stack.getDamageValue() : 0;
    }

    @Override
    public int maxDamage() {
        return stack.isDamageableItem() ? stack.getMaxDamage() : 0;
    }

    /** As the hotbar shades it. */
    @Override
    public float cooldown() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return 0;
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        return player.getCooldowns().getCooldownPercent(stack, partialTick);
    }
}
