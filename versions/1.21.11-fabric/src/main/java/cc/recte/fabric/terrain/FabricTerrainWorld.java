package cc.recte.fabric.terrain;

import cc.recte.module.impl.terrain.SnowSimulation;
import cc.recte.module.impl.terrain.TerrainWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The client world as the terrain modules see it; listed in META-INF/services. */
public final class FabricTerrainWorld implements TerrainWorld {
    private final Minecraft mc = Minecraft.getInstance();

    @Override
    public Object level() {
        return mc.level;
    }

    @Override
    public Object player() {
        return mc.player;
    }

    @Override
    public boolean paused() {
        return mc.isPaused();
    }

    @Override
    public double cameraX() {
        return mc.gameRenderer.getMainCamera().position().x;
    }

    @Override
    public double cameraY() {
        return mc.gameRenderer.getMainCamera().position().y;
    }

    @Override
    public double cameraZ() {
        return mc.gameRenderer.getMainCamera().position().z;
    }

    @Override
    public double feetX() {
        return mc.player.getX();
    }

    @Override
    public double feetY() {
        return mc.player.getBoundingBox().minY;
    }

    @Override
    public double feetZ() {
        return mc.player.getZ();
    }

    @Override
    public boolean walking() {
        LocalPlayer player = mc.player;
        return player.onGround() && !player.isPassenger() && !player.isSpectator() && !player.isInWater()
                && !player.getAbilities().flying;
    }

    @Override
    public void playerBox(double[] out) {
        AABB box = mc.player.getBoundingBox();
        out[0] = box.minX;
        out[1] = box.minY;
        out[2] = box.minZ;
        out[3] = box.maxX;
        out[4] = box.maxY;
        out[5] = box.maxZ;
    }

    @Override
    public void playerMotion(double[] out) {
        Vec3 motion = mc.player.getDeltaMovement();
        out[0] = motion.x;
        out[1] = motion.y;
        out[2] = motion.z;
    }

    @Override
    public SnowSimulation.Roof roof(int x, int z) {
        ClientLevel level = mc.level;
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return SnowSimulation.Roof.UNAVAILABLE;
        }
        BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        BlockState state = level.getBlockState(top);
        VoxelShape shape = state.getCollisionShape(level, top);
        double height = top.getY() + (!shape.isEmpty() && state.getFluidState().isEmpty()
                ? shape.max(Direction.Axis.Y) : 1.0);
        return new SnowSimulation.Roof(height, level.getMaxLocalRawBrightness(top.above()) / 15.0);
    }

    @Override
    public boolean isLoaded(int x, int y, int z) {
        return mc.level.isLoaded(new BlockPos(x, y, z));
    }

    @Override
    public void collisionBoxes(int x, int y, int z, BoxConsumer consumer) {
        BlockPos pos = new BlockPos(x, y, z);
        mc.level.getBlockState(pos).getCollisionShape(mc.level, pos)
                .forAllBoxes((x0, y0, z0, x1, y1, z1) -> consumer.box(x + x0, y + y0, z + z0, x + x1, y + y1, z + z1));
    }

    @Override
    public int minY() {
        return mc.level.getMinY();
    }

    @Override
    public void remesh(int x, int y, int z) {
        mc.levelRenderer.setSectionDirtyWithNeighbors(x >> 4, y >> 4, z >> 4);
    }
}
