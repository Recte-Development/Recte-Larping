package cc.recte.fabric.effects;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.CombatEvent;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.HitEvent;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.TrackedEntity;
import cc.recte.module.impl.effect.VanillaParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The loaded level as effects see it. Fed by the effect hooks on the client thread. */
public final class FabricEffectWorld implements EffectWorld {
    public static final FabricEffectWorld INSTANCE = new FabricEffectWorld();

    private final PlayerState player = new PlayerState();
    private final List<CombatEvent> events = new ArrayList<>();
    private final List<HitEvent> hits = new ArrayList<>();
    private final List<TrackedEntity> nearby = new ArrayList<>();
    private boolean nearbyFresh;
    private ClientLevel level;
    private int playerId;
    private boolean jumped;
    private boolean teleported;

    private FabricEffectWorld() {
    }

    /** End of every client tick. */
    public void tick(Minecraft mc) {
        LocalPlayer self = mc.player;
        if (self == null || mc.level == null) {
            level = null;
            events.clear();
            hits.clear();
            nearbyFresh = false;
            return;
        }
        boolean fresh = mc.level != level || self.getId() != playerId;
        if (fresh) {
            Effects.clear();
            level = mc.level;
            playerId = self.getId();
        }
        if (mc.isPaused()) {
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

    /** False until a tick captured the player in the current level. */
    public boolean isLoaded() {
        return level != null && level == Minecraft.getInstance().level;
    }

    private void capture(LocalPlayer self, boolean fresh) {
        PlayerState p = player;
        p.entityId = self.getId();
        p.x = self.getX();
        p.y = self.getY();
        p.z = self.getZ();
        p.prevX = fresh ? self.getX() : self.xOld;
        p.prevY = fresh ? self.getY() : self.yOld;
        p.prevZ = fresh ? self.getZ() : self.zOld;
        p.motionX = p.x - p.prevX;
        p.motionY = p.y - p.prevY;
        p.motionZ = p.z - p.prevZ;
        p.yaw = self.getYRot();
        p.prevYaw = self.yRotO;
        p.bodyYaw = self.yBodyRot;
        p.prevBodyYaw = self.yBodyRotO;
        p.headYaw = self.getYHeadRot();
        p.pitch = self.getXRot();
        p.limbSwing = self.walkAnimation.position();
        p.limbSwingAmount = self.walkAnimation.speed();
        p.width = self.getBbWidth();
        p.height = self.getBbHeight();
        p.eyeHeight = self.getEyeHeight();
        p.fallDistance = (float) self.fallDistance;
        p.onGround = self.onGround();
        p.sprinting = self.isSprinting();
        p.sneaking = self.isShiftKeyDown();
        p.alive = self.isAlive();
        p.spectator = self.isSpectator();
        p.inWater = self.isInWater();
        p.inLava = self.isInLava();
        p.onLadder = self.onClimbable();
        p.riding = self.isPassenger();
        p.flying = self.getAbilities().flying;
        p.gliding = self.isFallFlying();
        p.hurtTime = self.hurtTime;
        p.attackStrength = self.getAttackStrengthScale(1f);
        p.blind = self.hasEffect(MobEffects.BLINDNESS);
        p.jumped = jumped;
        p.teleported = teleported || fresh;
    }

    @Override
    public PlayerState player() {
        return player;
    }

    @Override
    public float fieldOfView() {
        return Minecraft.getInstance().options.fov().get();
    }

    @Override
    public boolean isOverworld() {
        return level.dimension() == Level.OVERWORLD;
    }

    @Override
    public int surfaceY(int x, int z) {
        if (!isLoaded(x, z)) {
            return Integer.MIN_VALUE;
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    @Override
    public boolean canSeeSky(int x, int y, int z) {
        return level.canSeeSky(new BlockPos(x, y, z));
    }

    @Override
    public void collisionBoxes(int x, int y, int z, BoxConsumer consumer) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!isLoaded(x, z)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.getFluidState().isEmpty()) {
            return;
        }
        state.getCollisionShape(level, pos, CollisionContext.of(Minecraft.getInstance().player))
                .forAllBoxes((x0, y0, z0, x1, y1, z1) -> consumer.box(x + x0, y + y0, z + z0, x + x1, y + y1, z + z1));
    }

    @Override
    public void spawnParticle(VanillaParticle particle, double x, double y, double z, double vx, double vy, double vz) {
        SimpleParticleType type = switch (particle) {
            case CLOUD -> ParticleTypes.CLOUD;
            case END_ROD -> ParticleTypes.END_ROD;
            case CRIT -> ParticleTypes.CRIT;
            case FLAME -> ParticleTypes.FLAME;
            case SOUL_FIRE_FLAME -> ParticleTypes.SOUL_FIRE_FLAME;
            case HAPPY_VILLAGER -> ParticleTypes.HAPPY_VILLAGER;
        };
        Minecraft.getInstance().particleEngine.createParticle(type, x, y, z, vx, vy, vz);
    }

    @Override
    public void playSound(EffectSound sound, double x, double y, double z, float volume, float pitch) {
        SoundEvent event = switch (sound) {
            case AMETHYST_RESONATE -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            case AMETHYST_CHIME -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case AMETHYST_CLUSTER_FALL -> SoundEvents.AMETHYST_CLUSTER_FALL;
            case TRIDENT_THUNDER -> SoundEvents.TRIDENT_THUNDER.value();
            case RESPAWN_ANCHOR_DEPLETE -> SoundEvents.RESPAWN_ANCHOR_DEPLETE.value();
            case FIRE_CHARGE -> SoundEvents.FIRECHARGE_USE;
            case BEACON_ACTIVATE -> SoundEvents.BEACON_ACTIVATE;
            case BEACON_DEACTIVATE -> SoundEvents.BEACON_DEACTIVATE;
            case CHERRY_LEAVES_BREAK -> SoundEvents.CHERRY_LEAVES_BREAK;
            case WIND_CHARGE_BURST -> SoundEvents.BREEZE_WIND_CHARGE_BURST.value();
            case FREEZE_HURT -> SoundEvents.PLAYER_HURT_FREEZE;
            case GLASS_BREAK -> SoundEvents.GLASS_BREAK;
            case IRON_GOLEM_ATTACK -> SoundEvents.IRON_GOLEM_ATTACK;
            case ANVIL_LAND -> SoundEvents.ANVIL_LAND;
            case ATTACK_SWEEP -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case BIG_FALL -> SoundEvents.PLAYER_BIG_FALL;
            case NOTE_CHIME -> SoundEvents.NOTE_BLOCK_CHIME.value();
            case NOTE_BASS -> SoundEvents.NOTE_BLOCK_BASS.value();
            case NOTE_DIDGERIDOO -> SoundEvents.NOTE_BLOCK_DIDGERIDOO.value();
            case ORB_PICKUP -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case MACE_SMASH -> SoundEvents.MACE_SMASH_GROUND_HEAVY;
            case VILLAGER_NO -> SoundEvents.VILLAGER_NO;
        };
        level.playLocalSound(x, y, z, event, SoundSource.PLAYERS, volume, pitch, false);
    }

    @Override
    public boolean raycast(double x0, double y0, double z0, double x1, double y1, double z1, double[] hit) {
        Vec3 from = new Vec3(x0, y0, z0);
        Vec3 to = new Vec3(x1, y1, z1);
        if (from.distanceToSqr(to) > 64 || !isLoaded(x0, z0) || !isLoaded(x1, z1)) {
            return false;
        }
        BlockHitResult result = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
        if (result.getType() == HitResult.Type.MISS || result.isInside()) {
            return false;
        }
        Vec3 point = result.getLocation();
        Direction face = result.getDirection();
        hit[0] = point.x;
        hit[1] = point.y;
        hit[2] = point.z;
        hit[3] = face.getStepX();
        hit[4] = face.getStepY();
        hit[5] = face.getStepZ();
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
            LocalPlayer self = Minecraft.getInstance().player;
            for (Entity entity : level.entitiesForRendering()) {
                boolean living = entity instanceof LivingEntity;
                boolean projectile = entity instanceof Projectile;
                if (entity != self && (living || projectile) && entity.distanceToSqr(self) <= 48 * 48) {
                    nearby.add(new TrackedEntity(entity.getId(), living, projectile, entity.getX(), entity.getY(),
                            entity.getZ(), entity.xo, entity.yo, entity.zo, entity.getBbWidth(), entity.getBbHeight()));
                }
            }
        }
        return nearby;
    }

    @Override
    public Avatar avatar(int entityId) {
        Entity entity = level.getEntity(entityId);
        if (!(entity instanceof AbstractClientPlayer other)) {
            return null;
        }
        Avatar avatar = new Avatar();
        avatar.x = other.getX();
        avatar.y = other.getY();
        avatar.z = other.getZ();
        avatar.bodyYaw = other.yBodyRot;
        UUID id = other.getUUID();
        avatar.uuidBits = id.getMostSignificantBits() ^ id.getLeastSignificantBits();
        PlayerSkin skin = other.getSkin();
        avatar.skin = skin.body().texturePath();
        avatar.slim = skin.model() == PlayerModelType.SLIM;
        avatar.layers = (other.isModelPartShown(PlayerModelPart.HAT) ? Avatar.HAT : 0)
                | (other.isModelPartShown(PlayerModelPart.JACKET) ? Avatar.JACKET : 0)
                | (other.isModelPartShown(PlayerModelPart.LEFT_SLEEVE) ? Avatar.LEFT_SLEEVE : 0)
                | (other.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE) ? Avatar.RIGHT_SLEEVE : 0)
                | (other.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG) ? Avatar.LEFT_PANTS : 0)
                | (other.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG) ? Avatar.RIGHT_PANTS : 0);
        return avatar;
    }

    private boolean isLoaded(double x, double z) {
        return level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
    }
}
