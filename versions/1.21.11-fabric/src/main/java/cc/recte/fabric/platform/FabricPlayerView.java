package cc.recte.fabric.platform;

import cc.recte.platform.EffectView;
import cc.recte.platform.GameKey;
import cc.recte.platform.ItemView;
import cc.recte.platform.PlayerView;
import cc.recte.platform.Texture;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

final class FabricPlayerView implements PlayerView {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private final Minecraft minecraft = Minecraft.getInstance();
    private final LocalPlayer player;

    FabricPlayerView(LocalPlayer player) {
        this.player = player;
    }

    @Override
    public String name() {
        return player.getGameProfile().name();
    }

    @Override
    public double x() {
        return player.getX();
    }

    @Override
    public double y() {
        return player.getY();
    }

    @Override
    public double z() {
        return player.getZ();
    }

    @Override
    public float yaw() {
        return player.getYRot();
    }

    @Override
    public float pitch() {
        return player.getXRot();
    }

    @Override
    public double speed() {
        double blocksPerTick = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
        return blocksPerTick * player.level().tickRateManager().tickrate();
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
        return player.getFoodData().getFoodLevel();
    }

    @Override
    public int armorValue() {
        return player.getArmorValue();
    }

    @Override
    public List<ItemView> armor() {
        List<ItemView> armor = new ArrayList<>(ARMOR_SLOTS.length);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            armor.add(FabricItemView.of(player.getItemBySlot(slot)));
        }
        return armor;
    }

    @Override
    public @Nullable ItemView mainHand() {
        return FabricItemView.of(player.getMainHandItem());
    }

    @Override
    public @Nullable ItemView offHand() {
        return FabricItemView.of(player.getOffhandItem());
    }

    @Override
    public List<ItemView> inventory() {
        Inventory inventory = player.getInventory();
        List<ItemView> items = new ArrayList<>(Inventory.INVENTORY_SIZE);
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            items.add(FabricItemView.of(inventory.getItem(slot)));
        }
        return items;
    }

    @Override
    public int selectedSlot() {
        return player.getInventory().getSelectedSlot();
    }

    @Override
    public List<EffectView> effects() {
        List<EffectView> effects = new ArrayList<>();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            effects.add(new FabricEffectView(effect));
        }
        return effects;
    }

    @Override
    public String biome() {
        ResourceKey<Biome> biome = player.level().getBiome(player.blockPosition()).unwrapKey().orElseThrow();
        return I18n.get(Util.makeDescriptionId("biome", biome.identifier()));
    }

    @Override
    public String dimension() {
        return player.level().dimension().identifier().toString();
    }

    @Override
    public int ping() {
        if (minecraft.hasSingleplayerServer()) {
            return -1;
        }
        // Also -1 until the server lists the player.
        PlayerInfo info = player.connection.getPlayerInfo(player.getUUID());
        return info == null ? -1 : info.getLatency();
    }

    @Override
    public @Nullable String serverAddress() {
        ServerData server = minecraft.getCurrentServer();
        return server == null ? null : server.ip;
    }

    @Override
    public boolean isKeyDown(GameKey key) {
        Options options = minecraft.options;
        KeyMapping mapping = switch (key) {
            case FORWARD -> options.keyUp;
            case BACK -> options.keyDown;
            case LEFT -> options.keyLeft;
            case RIGHT -> options.keyRight;
            case JUMP -> options.keyJump;
            case SNEAK -> options.keyShift;
            case SPRINT -> options.keySprint;
            case ATTACK -> options.keyAttack;
            case USE -> options.keyUse;
        };
        return mapping.isDown();
    }

    @Override
    public Texture skin() {
        return new SkinTexture(player.getSkin().body().texturePath());
    }
}
