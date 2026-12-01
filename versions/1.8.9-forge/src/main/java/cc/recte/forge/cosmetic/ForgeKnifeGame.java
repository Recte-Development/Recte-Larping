package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.cosmetic.HeldItem;
import cc.recte.module.impl.cosmetic.KnifeGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.ResourceLocation;

/**
 * The local player's hand and the texture manager as Sword Skins reads them; found through Services. 1.8.9 has no
 * off hand, so it is always empty.
 */
public final class ForgeKnifeGame implements KnifeGame {
    @Override
    public boolean inWorld() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.thePlayer != null && minecraft.theWorld != null;
    }

    @Override
    public boolean paused() {
        return Minecraft.getMinecraft().isGamePaused();
    }

    @Override
    public int selectedSlot() {
        return Minecraft.getMinecraft().thePlayer.inventory.currentItem;
    }

    @Override
    public HeldItem held(int hand) {
        return hand == OFF_HAND ? HeldItem.EMPTY : describe(Minecraft.getMinecraft().thePlayer.getHeldItem());
    }

    @Override
    public int swingingHand() {
        return Minecraft.getMinecraft().thePlayer.isSwingInProgress ? MAIN_HAND : NO_HAND;
    }

    @Override
    public boolean usingItem() {
        return Minecraft.getMinecraft().thePlayer.isUsingItem();
    }

    @Override
    public void upload(String name, int width, int height, int[] argb) {
        ResourceLocation location = new ResourceLocation(Recte.MOD_ID, name);
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        DynamicTexture texture = new DynamicTexture(width, height);
        System.arraycopy(argb, 0, texture.getTextureData(), 0, argb.length);
        texture.updateDynamicTexture();
        textures.deleteTexture(location);
        textures.loadTexture(location, texture);
    }

    /** Swords are the ItemSword items; an empty hand holds null. */
    public static HeldItem describe(ItemStack stack) {
        if (stack == null) {
            return HeldItem.EMPTY;
        }
        Item item = stack.getItem();
        return new HeldItem(stack, String.valueOf(Item.itemRegistry.getNameForObject(item)),
                item instanceof ItemSword, false);
    }
}
