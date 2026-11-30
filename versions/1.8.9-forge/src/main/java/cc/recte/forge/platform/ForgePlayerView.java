package cc.recte.forge.platform;

import cc.recte.platform.EffectView;
import cc.recte.platform.GameKey;
import cc.recte.platform.ItemView;
import cc.recte.platform.PlayerView;
import cc.recte.platform.Texture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** The local player for common code. Every call reads the player entity again, so a kept view stays current. */
final class ForgePlayerView implements PlayerView {
    /** Skins are 64x64 from 1.8 on: legacy 64x32 skins are converted when downloaded, and the defaults are 64x64. */
    private static final int SKIN_SIZE = 64;
    private static final int TICKS_PER_SECOND = 20;
    private final Minecraft minecraft;
    private final EntityPlayerSP player;

    ForgePlayerView(Minecraft minecraft, EntityPlayerSP player) {
        this.minecraft = minecraft;
        this.player = player;
    }

    @Override
    public String name() {
        return player.getName();
    }

    @Override
    public double x() {
        return player.posX;
    }

    @Override
    public double y() {
        return player.posY;
    }

    @Override
    public double z() {
        return player.posZ;
    }

    @Override
    public float yaw() {
        return player.rotationYaw;
    }

    @Override
    public float pitch() {
        return player.rotationPitch;
    }

    @Override
    public double speed() {
        return Math.hypot(player.posX - player.prevPosX, player.posZ - player.prevPosZ) * TICKS_PER_SECOND;
    }

    @Override
    public float health() {
        return player.getHealth();
    }

    @Override
    public float maxHealth() {
        return player.getMaxHealth();
    }

    @Override
    public float absorption() {
        return player.getAbsorptionAmount();
    }

    @Override
    public int food() {
        return player.getFoodStats().getFoodLevel();
    }

    @Override
    public int armorValue() {
        return player.getTotalArmorValue();
    }

    /** The inventory keeps armor from the boots up. */
    @Override
    public List<ItemView> armor() {
        ItemStack[] armor = player.inventory.armorInventory;
        List<ItemView> views = new ArrayList<ItemView>(armor.length);
        for (int slot = armor.length - 1; slot >= 0; slot--) {
            views.add(ForgeItemView.of(armor[slot]));
        }
        return views;
    }

    @Override
    public ItemView mainHand() {
        return ForgeItemView.of(player.getHeldItem());
    }

    @Override
    public ItemView offHand() {
        return null;
    }

    @Override
    public List<ItemView> inventory() {
        ItemStack[] slots = player.inventory.mainInventory;
        List<ItemView> views = new ArrayList<ItemView>(slots.length);
        for (ItemStack stack : slots) {
            views.add(ForgeItemView.of(stack));
        }
        return views;
    }

    @Override
    public int selectedSlot() {
        return player.inventory.currentItem;
    }

    @Override
    public List<EffectView> effects() {
        List<EffectView> views = new ArrayList<EffectView>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            views.add(new ForgeEffectView(effect));
        }
        return views;
    }

    @Override
    public String biome() {
        return player.worldObj.getBiomeGenForCoords(new BlockPos(player)).biomeName;
    }

    /** Dimensions have numeric ids before 1.13; the vanilla ones get their later names, others keep their own. */
    @Override
    public String dimension() {
        switch (player.worldObj.provider.getDimensionId()) {
            case 0:
                return "minecraft:overworld";
            case -1:
                return "minecraft:the_nether";
            case 1:
                return "minecraft:the_end";
            default:
                return player.worldObj.provider.getDimensionName();
        }
    }

    @Override
    public int ping() {
        if (minecraft.isSingleplayer()) {
            return -1;
        }
        NetworkPlayerInfo info = minecraft.getNetHandler().getPlayerInfo(player.getUniqueID());
        return info == null ? -1 : info.getResponseTime();
    }

    @Override
    public String serverAddress() {
        ServerData server = minecraft.getCurrentServerData();
        return minecraft.isSingleplayer() || server == null ? null : server.serverIP;
    }

    @Override
    public boolean isKeyDown(GameKey key) {
        return binding(minecraft.gameSettings, key).isKeyDown();
    }

    @Override
    public Texture skin() {
        return new VanillaTexture(minecraft.getTextureManager(), player.getLocationSkin(), SKIN_SIZE, SKIN_SIZE);
    }

    private static KeyBinding binding(GameSettings settings, GameKey key) {
        switch (key) {
            case FORWARD:
                return settings.keyBindForward;
            case BACK:
                return settings.keyBindBack;
            case LEFT:
                return settings.keyBindLeft;
            case RIGHT:
                return settings.keyBindRight;
            case JUMP:
                return settings.keyBindJump;
            case SNEAK:
                return settings.keyBindSneak;
            case SPRINT:
                return settings.keyBindSprint;
            case ATTACK:
                return settings.keyBindAttack;
            case USE:
                return settings.keyBindUseItem;
        }
        throw new IllegalArgumentException("No 1.8.9 key binding for " + key);
    }
}
