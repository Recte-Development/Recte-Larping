package cc.recte.forge.platform;

import cc.recte.platform.ItemView;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** An item stack for common code; the GUI renderer draws it with the game's item renderer. */
final class ForgeItemView implements ItemView {
    final ItemStack stack;

    private ForgeItemView(ItemStack stack) {
        this.stack = stack;
    }

    /** Null for an empty slot. */
    static ItemView of(ItemStack stack) {
        return stack == null ? null : new ForgeItemView(stack);
    }

    @Override
    public String id() {
        return Item.itemRegistry.getNameForObject(stack.getItem()).toString();
    }

    @Override
    public String name() {
        return stack.getDisplayName();
    }

    @Override
    public int count() {
        return stack.stackSize;
    }

    /** The damage field holds the metadata of items without durability, such as a wool color. */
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
        return 0;
    }
}
