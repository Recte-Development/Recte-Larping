package cc.recte.forge.terrain;

import cc.recte.module.impl.terrain.SnowSimulation;
import cc.recte.module.impl.terrain.TerrainWorld;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** The client world as the terrain modules see it; listed in META-INF/services. */
public final class ForgeTerrainWorld implements TerrainWorld {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>();

    @Override
    public Object level() {
        return mc.world;
    }

    @Override
    public Object player() {
        return mc.player;
    }

    @Override
    public boolean paused() {
        return mc.isGamePaused();
    }

    @Override
    public double cameraX() {
        return mc.getRenderViewEntity().posX;
    }

    @Override
    public double cameraY() {
        Entity view = mc.getRenderViewEntity();
        return view.posY + view.getEyeHeight();
    }

    @Override
    public double cameraZ() {
        return mc.getRenderViewEntity().posZ;
    }

    @Override
    public double feetX() {
        return mc.player.posX;
    }

    @Override
    public double feetY() {
        return mc.player.getEntityBoundingBox().minY;
    }

    @Override
    public double feetZ() {
        return mc.player.posZ;
    }

    @Override
    public boolean walking() {
        EntityPlayerSP player = mc.player;
        return player.onGround && !player.isRiding() && !player.isSpectator() && !player.isInWater()
                && !player.capabilities.isFlying;
    }

    @Override
    public void playerBox(double[] out) {
        AxisAlignedBB box = mc.player.getEntityBoundingBox();
        out[0] = box.minX;
        out[1] = box.minY;
        out[2] = box.minZ;
        out[3] = box.maxX;
        out[4] = box.maxY;
        out[5] = box.maxZ;
    }

    @Override
    public void playerMotion(double[] out) {
        out[0] = mc.player.motionX;
        out[1] = mc.player.motionY;
        out[2] = mc.player.motionZ;
    }

    @Override
    public SnowSimulation.Roof roof(int x, int z) {
        World world = mc.world;
        BlockPos column = new BlockPos(x, 0, z);
        if (!world.isBlockLoaded(column)) {
            return SnowSimulation.Roof.UNAVAILABLE;
        }
        BlockPos top = world.getPrecipitationHeight(column).down();
        IBlockState state = world.getBlockState(top);
        AxisAlignedBB box = state.getCollisionBoundingBox(world, top);
        double height = top.getY() + (box != Block.NULL_AABB && !state.getMaterial().isLiquid() ? box.maxY : 1.0);
        return new SnowSimulation.Roof(height, world.getLight(top.up()) / 15.0);
    }

    @Override
    public boolean isLoaded(int x, int y, int z) {
        return mc.world.isBlockLoaded(new BlockPos(x, y, z));
    }

    @Override
    public void collisionBoxes(int x, int y, int z, BoxConsumer consumer) {
        BlockPos pos = new BlockPos(x, y, z);
        IBlockState state = mc.world.getBlockState(pos);
        boxes.clear();
        state.addCollisionBoxToList(mc.world, pos, new AxisAlignedBB(x - 1, y - 1, z - 1, x + 2, y + 2, z + 2), boxes,
                null, false);
        for (AxisAlignedBB box : boxes) {
            consumer.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        }
    }

    @Override
    public int minY() {
        return 0;
    }

    @Override
    public void remesh(int x, int y, int z) {
        mc.renderGlobal.markBlockRangeForRenderUpdate(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1);
    }
}
