package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.cosmetic.HeldItem;
import cc.recte.module.impl.cosmetic.KnifeGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;

/** The local player's hands and the texture manager as Sword Skins reads them; found through Services. */
public final class ForgeKnifeGame implements KnifeGame {
    @Override
    public boolean inWorld() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.player != null && minecraft.world != null;
    }

    @Override
    public boolean paused() {
        return Minecraft.getMinecraft().isGamePaused();
    }

    @Override
    public int selectedSlot() {
        return Minecraft.getMinecraft().player.inventory.currentItem;
    }

    @Override
    public HeldItem held(int hand) {
        return describe(Minecraft.getMinecraft().player.getHeldItem(
                hand == OFF_HAND ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND));
    }

    @Override
    public int swingingHand() {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (!player.isSwingInProgress) {
            return NO_HAND;
        }
        return player.swingingHand == EnumHand.OFF_HAND ? OFF_HAND : MAIN_HAND;
    }

    @Override
    public boolean usingItem() {
        return Minecraft.getMinecraft().player.isHandActive();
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

    /** Swords are the ItemSword items. */
    public static HeldItem describe(ItemStack stack) {
        if (stack.isEmpty()) {
            return new HeldItem(stack, HeldItem.AIR, false, false);
        }
        Item item = stack.getItem();
        return new HeldItem(stack, String.valueOf(Item.REGISTRY.getNameForObject(item)), item instanceof ItemSword,
                false);
    }
}
