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
import net.minecraft.block.Block;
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
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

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
        EntityPlayerSP self = mc.thePlayer;
        if (self == null || mc.theWorld == null) {
            world = null;
            events.clear();
            hits.clear();
            nearbyFresh = false;
            return;
        }
        boolean fresh = mc.theWorld != world || self.getEntityId() != playerId;
        if (fresh) {
            Effects.clear();
            world = mc.theWorld;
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
        return world != null && world == Minecraft.getMinecraft().theWorld;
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
        p.gliding = false;
        p.hurtTime = self.hurtTime;
        p.blind = self.isPotionActive(Potion.blindness);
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
        return world.provider.getDimensionId() == 0;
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
        Block block = state.getBlock();
        if (block.getMaterial().isLiquid()) {
            return;
        }
        boxes.clear();
        block.addCollisionBoxesToList(world, pos, state, new AxisAlignedBB(x, y, z, x + 1, y + 1, z + 1), boxes,
                Minecraft.getMinecraft().thePlayer);
        for (AxisAlignedBB box : boxes) {
            consumer.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        }
    }

    /** 1.8.9 has no end rod or soul fire particles: fireworks sparks and flames stand in. */
    @Override
    public void spawnParticle(VanillaParticle particle, double x, double y, double z, double vx, double vy, double vz) {
        EnumParticleTypes type;
        switch (particle) {
            case CLOUD:
                type = EnumParticleTypes.CLOUD;
                break;
            case END_ROD:
                type = EnumParticleTypes.FIREWORKS_SPARK;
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

    /** 1.8.9 lacks most of these sounds; each plays the nearest old one. */
    @Override
    public void playSound(EffectSound sound, double x, double y, double z, float volume, float pitch) {
        String name;
        switch (sound) {
            case AMETHYST_RESONATE:
                name = "random.orb";
                break;
            case AMETHYST_CHIME:
                name = "note.pling";
                break;
            case TRIDENT_THUNDER:
                name = "ambient.weather.thunder";
                break;
            case RESPAWN_ANCHOR_DEPLETE:
                name = "mob.endermen.portal";
                break;
            case FIRE_CHARGE:
                name = "mob.ghast.fireball";
                break;
            case BEACON_ACTIVATE:
                name = "random.levelup";
                break;
            case BEACON_DEACTIVATE:
                name = "random.fizz";
                break;
            case CHERRY_LEAVES_BREAK:
                name = "dig.grass";
                break;
            case WIND_CHARGE_BURST:
                name = "fireworks.blast";
                break;
            case FREEZE_HURT:
                name = "dig.snow";
                break;
            case IRON_GOLEM_ATTACK:
                name = "mob.irongolem.throw";
                break;
            case ANVIL_LAND:
                name = "random.anvil_land";
                break;
            case ATTACK_SWEEP:
                name = "random.bow";
                break;
            case BIG_FALL:
                name = "game.player.hurt.fall.big";
                break;
            case NOTE_CHIME:
                name = "note.pling";
                break;
            case NOTE_BASS:
            case NOTE_DIDGERIDOO:
                name = "note.bass";
                break;
            case ORB_PICKUP:
                name = "random.orb";
                break;
            case MACE_SMASH:
                name = "mob.zombie.woodbreak";
                break;
            case VILLAGER_NO:
                name = "mob.villager.no";
                break;
            default:
                name = "dig.glass";
                break;
        }
        world.playSound(x, y, z, name, volume, pitch, false);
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
        MovingObjectPosition result = world.rayTraceBlocks(new Vec3(x0, y0, z0), new Vec3(x1, y1, z1), false, true, false);
        if (result == null || result.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return false;
        }
        hit[0] = result.hitVec.xCoord;
        hit[1] = result.hitVec.yCoord;
        hit[2] = result.hitVec.zCoord;
        hit[3] = result.sideHit.getFrontOffsetX();
        hit[4] = result.sideHit.getFrontOffsetY();
        hit[5] = result.sideHit.getFrontOffsetZ();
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
            Entity self = Minecraft.getMinecraft().thePlayer;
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
