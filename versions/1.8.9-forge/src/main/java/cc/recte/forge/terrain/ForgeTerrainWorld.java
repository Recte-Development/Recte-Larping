package cc.recte.forge.terrain;

import cc.recte.module.impl.terrain.SnowSimulation;
import cc.recte.module.impl.terrain.TerrainWorld;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** The client world as the terrain modules see it; listed in META-INF/services. */
public final class ForgeTerrainWorld implements TerrainWorld {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>();

    @Override
    public Object level() {
        return mc.theWorld;
    }

    @Override
    public Object player() {
        return mc.thePlayer;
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
        return mc.thePlayer.posX;
    }

    @Override
    public double feetY() {
        return mc.thePlayer.getEntityBoundingBox().minY;
    }

    @Override
    public double feetZ() {
        return mc.thePlayer.posZ;
    }

    @Override
    public boolean walking() {
        EntityPlayerSP player = mc.thePlayer;
        return player.onGround && player.ridingEntity == null && !player.isSpectator() && !player.isInWater()
                && !player.capabilities.isFlying;
    }

    @Override
    public void playerBox(double[] out) {
        AxisAlignedBB box = mc.thePlayer.getEntityBoundingBox();
        out[0] = box.minX;
        out[1] = box.minY;
        out[2] = box.minZ;
        out[3] = box.maxX;
        out[4] = box.maxY;
        out[5] = box.maxZ;
    }

    @Override
    public void playerMotion(double[] out) {
        out[0] = mc.thePlayer.motionX;
        out[1] = mc.thePlayer.motionY;
        out[2] = mc.thePlayer.motionZ;
    }

    @Override
    public SnowSimulation.Roof roof(int x, int z) {
        World world = mc.theWorld;
        BlockPos column = new BlockPos(x, 0, z);
        if (!world.isBlockLoaded(column)) {
            return SnowSimulation.Roof.UNAVAILABLE;
        }
        BlockPos top = world.getPrecipitationHeight(column).down();
        IBlockState state = world.getBlockState(top);
        Block block = state.getBlock();
        double height = top.getY() + 1.0;
        if (!block.getMaterial().isLiquid() && block.getMaterial().blocksMovement()) {
            block.setBlockBoundsBasedOnState(world, top);
            height = top.getY() + block.getBlockBoundsMaxY();
        }
        return new SnowSimulation.Roof(height, world.getLight(top.up()) / 15.0);
    }

    @Override
    public boolean isLoaded(int x, int y, int z) {
        return mc.theWorld.isBlockLoaded(new BlockPos(x, y, z));
    }

    @Override
    public void collisionBoxes(int x, int y, int z, BoxConsumer consumer) {
        BlockPos pos = new BlockPos(x, y, z);
        IBlockState state = mc.theWorld.getBlockState(pos);
        boxes.clear();
        state.getBlock().addCollisionBoxesToList(mc.theWorld, pos, state,
                new AxisAlignedBB(x - 1, y - 1, z - 1, x + 2, y + 2, z + 2), boxes, null);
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
