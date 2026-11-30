package cc.recte.forge.platform;

import cc.recte.platform.ItemView;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;

/** A stack in the player's inventory, read when asked. */
final class ForgeItemView implements ItemView {
    private final ItemStack stack;

    private ForgeItemView(ItemStack stack) {
        this.stack = stack;
    }

    /** Null for an empty stack, as {@link cc.recte.platform.PlayerView} reports empty slots. */
    static ItemView of(ItemStack stack) {
        return stack.isEmpty() ? null : new ForgeItemView(stack);
    }

    ItemStack stack() {
        return stack;
    }

    @Override
    public String id() {
        return stack.getItem().getRegistryName().toString();
    }

    @Override
    public String name() {
        return stack.getDisplayName();
    }

    @Override
    public int count() {
        return stack.getCount();
    }

    /** Items without durability keep their variant in the damage value, as wool keeps its color. */
    @Override
    public int damage() {
        return stack.isItemStackDamageable() ? stack.getItemDamage() : 0;
    }

    @Override
    public int maxDamage() {
        return stack.isItemStackDamageable() ? stack.getMaxDamage() : 0;
    }

    @Override
    public float cooldown() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.player == null ? 0
                : minecraft.player.getCooldownTracker().getCooldown(stack.getItem(), minecraft.getRenderPartialTicks());
    }
}
