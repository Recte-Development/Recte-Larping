package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.cosmetic.HeldItem;
import cc.recte.module.impl.cosmetic.KnifeGame;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** The local player's hands and the texture manager as Sword Skins reads them; found through Services. */
public final class FabricKnifeGame implements KnifeGame {
    @Override
    public boolean inWorld() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.level != null;
    }

    @Override
    public boolean paused() {
        return Minecraft.getInstance().isPaused();
    }

    @Override
    public int selectedSlot() {
        return Minecraft.getInstance().player.getInventory().getSelectedSlot();
    }

    @Override
    public HeldItem held(int hand) {
        return describe(Minecraft.getInstance().player.getItemInHand(
                hand == OFF_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND));
    }

    @Override
    public int swingingHand() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!player.swinging) {
            return NO_HAND;
        }
        return player.swingingArm == InteractionHand.OFF_HAND ? OFF_HAND : MAIN_HAND;
    }

    @Override
    public boolean usingItem() {
        return Minecraft.getInstance().player.isUsingItem();
    }

    @Override
    public void upload(String name, int width, int height, int[] argb) {
        NativeImage image = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setPixel(x, y, argb[y * width + x]);
            }
        }
        Minecraft.getInstance().getTextureManager().register(Identifier.fromNamespaceAndPath(Recte.MOD_ID, name),
                new DynamicTexture(() -> "Recte " + name, image));
    }

    /** Swords are the #minecraft:swords items; a stack whose item_model component names one is drawn as a sword. */
    public static HeldItem describe(ItemStack stack) {
        if (stack.isEmpty()) {
            return new HeldItem(stack, HeldItem.AIR, false, false);
        }
        boolean sword = stack.is(ItemTags.SWORDS);
        Identifier model = sword ? null : stack.get(DataComponents.ITEM_MODEL);
        boolean skinned = model != null && BuiltInRegistries.ITEM.get(model)
                .map(item -> item.is(ItemTags.SWORDS)).orElse(false);
        return new HeldItem(stack, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), sword, skinned);
    }
}
