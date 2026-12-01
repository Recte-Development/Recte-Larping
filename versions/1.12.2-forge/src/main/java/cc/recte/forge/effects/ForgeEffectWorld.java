package cc.recte.forge.effects;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.CombatEvent;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.HitEvent;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.TrackedEntity;
import cc.recte.module.impl.effect.VanillaParticle;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The loaded world as effects see it. Fed by the effect mixins on the client thread. */
public final class ForgeEffectWorld implements EffectWorld {
    public static final ForgeEffectWorld INSTANCE = new ForgeEffectWorld();

    private final PlayerState player = new PlayerState();
    private final List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>();
    private final List<CombatEvent> events = new ArrayList<CombatEvent>();
    private final List<HitEvent> hits = new ArrayList<HitEvent>();
    private final List<TrackedEntity> nearby = new ArrayList<TrackedEntity>();
    private boolean nearbyFresh;
    private WorldClient world;
    private int playerId;
    private boolean jumped;
    private boolean teleported;

    private ForgeEffectWorld() {
    }

    /** End of every client tick. */
    public void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP self = mc.player;
        if (self == null || mc.world == null) {
            world = null;
            events.clear();
            hits.clear();
            nearbyFresh = false;
            return;
        }
        boolean fresh = mc.world != world || self.getEntityId() != playerId;
        if (fresh) {
            Effects.clear();
            world = mc.world;
            playerId = self.getEntityId();
        }
        if (mc.isGamePaused()) {
            return;
        }
        capture(self, fresh);
        jumped = false;
        teleported = false;
        Effects.tick(this);
        events.clear();
        hits.clear();
        nearbyFresh = false;
    }

    /** The local player jumped. */
    public void onJump() {
        jumped = true;
    }

    /** The server set the local player's position. */
    public void onTeleport() {
        teleported = true;
    }

    /** Something happened to another entity; effects read it at the end of the tick. */
    public void onCombat(CombatEvent.Kind kind, int entityId) {
        events.add(new CombatEvent(kind, entityId));
    }

    /** The local player hit a living entity with these bounds. */
    public void onHit(int entityId, boolean player, double minX, double minY, double minZ,
                      double maxX, double maxY, double maxZ) {
        hits.add(new HitEvent(entityId, player, minX, minY, minZ, maxX, maxY, maxZ));
    }

    /** False until a tick captured the player in the current world. */
    public boolean isLoaded() {
        return world != null && world == Minecraft.getMinecraft().world;
    }

    private void capture(EntityPlayerSP self, boolean fresh) {
        PlayerState p = player;
        p.entityId = self.getEntityId();
        p.x = self.posX;
        p.y = self.posY;
        p.z = self.posZ;
        p.prevX = fresh ? self.posX : self.lastTickPosX;
        p.prevY = fresh ? self.posY : self.lastTickPosY;
        p.prevZ = fresh ? self.posZ : self.lastTickPosZ;
        p.motionX = p.x - p.prevX;
        p.motionY = p.y - p.prevY;
        p.motionZ = p.z - p.prevZ;
        p.yaw = self.rotationYaw;
        p.prevYaw = self.prevRotationYaw;
        p.bodyYaw = self.renderYawOffset;
        p.prevBodyYaw = self.prevRenderYawOffset;
        p.headYaw = self.rotationYawHead;
        p.pitch = self.rotationPitch;
        p.limbSwing = self.limbSwing;
        p.limbSwingAmount = self.limbSwingAmount;
        p.width = self.width;
        p.height = self.height;
        p.eyeHeight = self.getEyeHeight();
        p.fallDistance = self.fallDistance;
        p.onGround = self.onGround;
        p.sprinting = self.isSprinting();
        p.sneaking = self.isSneaking();
        p.alive = self.isEntityAlive();
        p.spectator = self.isSpectator();
        p.inWater = self.isInWater();
        p.inLava = self.isInLava();
        p.onLadder = self.isOnLadder();
        p.riding = self.isRiding();
        p.flying = self.capabilities.isFlying;
        p.gliding = self.isElytraFlying();
        p.hurtTime = self.hurtTime;
        p.attackStrength = self.getCooledAttackStrength(1f);
        p.blind = self.isPotionActive(MobEffects.BLINDNESS);
        p.jumped = jumped;
        p.teleported = teleported || fresh;
    }

    @Override
    public PlayerState player() {
        return player;
    }

    @Override
    public float fieldOfView() {
        return Minecraft.getMinecraft().gameSettings.fovSetting;
    }

    @Override
    public boolean isOverworld() {
        return world.provider.getDimension() == 0;
    }

    @Override
    public int surfaceY(int x, int z) {
        BlockPos column = new BlockPos(x, 0, z);
        if (!world.isBlockLoaded(column)) {
            return Integer.MIN_VALUE;
        }
        return world.getPrecipitationHeight(column).getY();
    }

    @Override
    public boolean canSeeSky(int x, int y, int z) {
        return world.canSeeSky(new BlockPos(x, y, z));
    }

    @Override
    public void collisionBoxes(int x, int y, int z, BoxConsumer consumer) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!world.isBlockLoaded(pos)) {
            return;
        }
        IBlockState state = world.getBlockState(pos);
        if (state.getMaterial().isLiquid()) {
            return;
        }
        boxes.clear();
        state.addCollisionBoxToList(world, pos, new AxisAlignedBB(x, y, z, x + 1, y + 1, z + 1), boxes,
                Minecraft.getMinecraft().player, false);
        for (AxisAlignedBB box : boxes) {
            consumer.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        }
    }

    /** 1.12.2 has no soul fire particle: flames stand in. */
    @Override
    public void spawnParticle(VanillaParticle particle, double x, double y, double z, double vx, double vy, double vz) {
        EnumParticleTypes type;
        switch (particle) {
            case CLOUD:
                type = EnumParticleTypes.CLOUD;
                break;
            case END_ROD:
                type = EnumParticleTypes.END_ROD;
                break;
            case CRIT:
                type = EnumParticleTypes.CRIT;
                break;
            case HAPPY_VILLAGER:
                type = EnumParticleTypes.VILLAGER_HAPPY;
                break;
            default:
                type = EnumParticleTypes.FLAME;
                break;
        }
        Minecraft.getMinecraft().effectRenderer.spawnEffectParticle(type.getParticleID(), x, y, z, vx, vy, vz);
    }

    /** 1.12.2 lacks most of these sounds; each plays the nearest old one. */
    @Override
    public void playSound(EffectSound sound, double x, double y, double z, float volume, float pitch) {
        SoundEvent name;
        switch (sound) {
            case AMETHYST_RESONATE:
                name = SoundEvents.BLOCK_NOTE_CHIME;
                break;
            case AMETHYST_CHIME:
                name = SoundEvents.BLOCK_NOTE_BELL;
                break;
            case TRIDENT_THUNDER:
                name = SoundEvents.ENTITY_LIGHTNING_THUNDER;
                break;
            case RESPAWN_ANCHOR_DEPLETE:
                name = SoundEvents.ENTITY_ENDERMEN_TELEPORT;
                break;
            case FIRE_CHARGE:
                name = SoundEvents.ITEM_FIRECHARGE_USE;
                break;
            case BEACON_ACTIVATE:
                name = SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE;
                break;
            case BEACON_DEACTIVATE:
                name = SoundEvents.BLOCK_FIRE_EXTINGUISH;
                break;
            case CHERRY_LEAVES_BREAK:
                name = SoundEvents.BLOCK_GRASS_BREAK;
                break;
            case WIND_CHARGE_BURST:
                name = SoundEvents.ENTITY_FIREWORK_BLAST;
                break;
            case FREEZE_HURT:
                name = SoundEvents.BLOCK_SNOW_BREAK;
                break;
            case AMETHYST_CLUSTER_FALL:
                name = SoundEvents.BLOCK_GLASS_FALL;
                break;
            case IRON_GOLEM_ATTACK:
                name = SoundEvents.ENTITY_IRONGOLEM_ATTACK;
                break;
            case ANVIL_LAND:
                name = SoundEvents.BLOCK_ANVIL_LAND;
                break;
            case ATTACK_SWEEP:
                name = SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP;
                break;
            case BIG_FALL:
                name = SoundEvents.ENTITY_PLAYER_BIG_FALL;
                break;
            case NOTE_CHIME:
                name = SoundEvents.BLOCK_NOTE_CHIME;
                break;
            case NOTE_BASS:
            case NOTE_DIDGERIDOO:
                name = SoundEvents.BLOCK_NOTE_BASS;
                break;
            case ORB_PICKUP:
                name = SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
                break;
            case MACE_SMASH:
                name = SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD;
                break;
            case VILLAGER_NO:
                name = SoundEvents.ENTITY_VILLAGER_NO;
                break;
            default:
                name = SoundEvents.BLOCK_GLASS_BREAK;
                break;
        }
        world.playSound(x, y, z, name, SoundCategory.PLAYERS, volume, pitch, false);
    }

    @Override
    public boolean raycast(double x0, double y0, double z0, double x1, double y1, double z1, double[] hit) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dz = z1 - z0;
        if (dx * dx + dy * dy + dz * dz > 64 || !world.isBlockLoaded(new BlockPos(x0, y0, z0))
                || !world.isBlockLoaded(new BlockPos(x1, y1, z1))) {
            return false;
        }
        RayTraceResult result = world.rayTraceBlocks(new Vec3d(x0, y0, z0), new Vec3d(x1, y1, z1), false, true, false);
        if (result == null || result.typeOfHit != RayTraceResult.Type.BLOCK) {
            return false;
        }
        hit[0] = result.hitVec.x;
        hit[1] = result.hitVec.y;
        hit[2] = result.hitVec.z;
        hit[3] = result.sideHit.getXOffset();
        hit[4] = result.sideHit.getYOffset();
        hit[5] = result.sideHit.getZOffset();
        return true;
    }

    @Override
    public List<CombatEvent> combatEvents() {
        return events;
    }

    @Override
    public List<HitEvent> hits() {
        return hits;
    }

    @Override
    public List<TrackedEntity> nearby() {
        if (!nearbyFresh) {
            nearbyFresh = true;
            nearby.clear();
            Entity self = Minecraft.getMinecraft().player;
            for (Entity entity : world.loadedEntityList) {
                boolean living = entity instanceof EntityLivingBase;
                boolean projectile = entity instanceof IProjectile || entity instanceof EntityFireball;
                double dx = entity.posX - self.posX;
                double dy = entity.posY - self.posY;
                double dz = entity.posZ - self.posZ;
                if (entity != self && (living || projectile) && dx * dx + dy * dy + dz * dz <= 48 * 48) {
                    nearby.add(new TrackedEntity(entity.getEntityId(), living, projectile, entity.posX, entity.posY,
                            entity.posZ, entity.lastTickPosX, entity.lastTickPosY, entity.lastTickPosZ, entity.width,
                            entity.height));
                }
            }
        }
        return nearby;
    }

    @Override
    public Avatar avatar(int entityId) {
        Entity entity = world.getEntityByID(entityId);
        if (!(entity instanceof AbstractClientPlayer)) {
            return null;
        }
        AbstractClientPlayer other = (AbstractClientPlayer) entity;
        Avatar avatar = new Avatar();
        avatar.x = other.posX;
        avatar.y = other.posY;
        avatar.z = other.posZ;
        avatar.bodyYaw = other.renderYawOffset;
        UUID id = other.getUniqueID();
        avatar.uuidBits = id.getMostSignificantBits() ^ id.getLeastSignificantBits();
        avatar.skin = other.getLocationSkin();
        avatar.slim = "slim".equals(other.getSkinType());
        avatar.layers = (other.isWearing(EnumPlayerModelParts.HAT) ? Avatar.HAT : 0)
                | (other.isWearing(EnumPlayerModelParts.JACKET) ? Avatar.JACKET : 0)
                | (other.isWearing(EnumPlayerModelParts.LEFT_SLEEVE) ? Avatar.LEFT_SLEEVE : 0)
                | (other.isWearing(EnumPlayerModelParts.RIGHT_SLEEVE) ? Avatar.RIGHT_SLEEVE : 0)
                | (other.isWearing(EnumPlayerModelParts.LEFT_PANTS_LEG) ? Avatar.LEFT_PANTS : 0)
                | (other.isWearing(EnumPlayerModelParts.RIGHT_PANTS_LEG) ? Avatar.RIGHT_PANTS : 0);
        return avatar;
    }
}
