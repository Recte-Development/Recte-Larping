package cc.recte.fabric.effects;

import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.PlayerState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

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
}
