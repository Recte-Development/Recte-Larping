package cc.recte.fabric.effects;

import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.VanillaParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The loaded level as effects see it. Fed by the effect hooks on the client thread. */
public final class FabricEffectWorld implements EffectWorld {
    public static final FabricEffectWorld INSTANCE = new FabricEffectWorld();

    private final PlayerState player = new PlayerState();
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
    }

    /** The local player jumped. */
    public void onJump() {
        jumped = true;
    }

    /** The server set the local player's position. */
    public void onTeleport() {
        teleported = true;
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
        p.pitch = self.getXRot();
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
        p.jumped = jumped;
        p.teleported = teleported || fresh;
    }

    @Override
    public PlayerState player() {
        return player;
    }

    @Override
    public boolean isOverworld() {
        return level.dimension() == Level.OVERWORLD;
    }

    @Override
    public int surfaceY(int x, int z) {
        if (!level.hasChunkAt(x, z)) {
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
        if (!level.hasChunkAt(pos)) {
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
}
