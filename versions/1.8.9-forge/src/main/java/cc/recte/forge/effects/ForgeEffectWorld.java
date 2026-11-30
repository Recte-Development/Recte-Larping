package cc.recte.forge.effects;

import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.PlayerState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.BlockPos;

/** The loaded world as effects see it. Fed by the effect mixins on the client thread. */
public final class ForgeEffectWorld implements EffectWorld {
    public static final ForgeEffectWorld INSTANCE = new ForgeEffectWorld();

    private final PlayerState player = new PlayerState();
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
    }

    /** The local player jumped. */
    public void onJump() {
        jumped = true;
    }

    /** The server set the local player's position. */
    public void onTeleport() {
        teleported = true;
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
        p.pitch = self.rotationPitch;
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
        p.jumped = jumped;
        p.teleported = teleported || fresh;
    }

    @Override
    public PlayerState player() {
        return player;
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
}
