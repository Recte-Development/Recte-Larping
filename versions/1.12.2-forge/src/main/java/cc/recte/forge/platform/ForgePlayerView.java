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
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;

import java.util.ArrayList;
import java.util.List;

/** The local player as Minecraft 1.12.2 has it, read when asked. */
final class ForgePlayerView implements PlayerView {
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
        return Math.hypot(player.posX - player.prevPosX, player.posZ - player.prevPosZ) * 20;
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
        List<ItemStack> slots = player.inventory.armorInventory;
        List<ItemView> armor = new ArrayList<ItemView>(slots.size());
        for (int slot = slots.size() - 1; slot >= 0; slot--) {
            armor.add(ForgeItemView.of(slots.get(slot)));
        }
        return armor;
    }

    @Override
    public ItemView mainHand() {
        return ForgeItemView.of(player.getHeldItemMainhand());
    }

    @Override
    public ItemView offHand() {
        return ForgeItemView.of(player.getHeldItemOffhand());
    }

    @Override
    public List<ItemView> inventory() {
        List<ItemView> inventory = new ArrayList<ItemView>(player.inventory.mainInventory.size());
        for (ItemStack stack : player.inventory.mainInventory) {
            inventory.add(ForgeItemView.of(stack));
        }
        return inventory;
    }

    @Override
    public int selectedSlot() {
        return player.inventory.currentItem;
    }

    @Override
    public List<EffectView> effects() {
        List<EffectView> effects = new ArrayList<EffectView>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            effects.add(new ForgeEffectView(effect));
        }
        return effects;
    }

    @Override
    public String biome() {
        return player.world.getBiome(new BlockPos(player)).getBiomeName();
    }

    /** Mods' dimensions have no namespace on 1.12.2, so only the vanilla ones get "minecraft:". */
    @Override
    public String dimension() {
        DimensionType type = player.world.provider.getDimensionType();
        boolean vanilla = type == DimensionType.OVERWORLD || type == DimensionType.NETHER
                || type == DimensionType.THE_END;
        return vanilla ? "minecraft:" + type.getName() : type.getName();
    }

    @Override
    public int ping() {
        if (minecraft.isSingleplayer()) {
            return -1;
        }
        NetworkPlayerInfo info = player.connection.getPlayerInfo(player.getUniqueID());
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
        return new VanillaTexture(minecraft.getTextureManager(), player.getLocationSkin(), 64, 64);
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
        throw new IllegalArgumentException("No 1.12.2 key binding for " + key);
    }
}
