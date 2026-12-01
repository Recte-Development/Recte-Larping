package cc.recte.module.impl.terrain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolumetricWaterTest {
    private final Floor world = new Floor();

    @Test
    void aBucketPourFillsItsBlockWithDroplets() {
        VolumetricWater water = new VolumetricWater();
        water.onBlockChange(world, 2, 0, 3, bucketPour());

        assertEquals(1000, water.count());
        assertTrue(water.isVolumetric(2, 0, 3));
        assertEquals(1, world.remeshed.size());
        assertTrue(water.lerpX(0, 1f) > 2 && water.lerpX(0, 1f) < 3);
    }

    @Test
    void dropletsSettleOnTheFloorWithoutPassingThroughIt() {
        VolumetricWater water = new VolumetricWater();
        water.onBlockChange(world, 0, 3, 0, bucketPour());
        for (int i = 0; i < 100; i++) {
            water.tick(world);
        }

        assertEquals(1000, water.count());
        double lowest = Double.MAX_VALUE;
        for (int i = 0; i < water.count(); i++) {
            lowest = Math.min(lowest, water.lerpY(i, 1f));
        }
        assertTrue(lowest > -0.001 && lowest < 0.1, "lowest droplet at " + lowest);
    }

    @Test
    void breakingABlockBesideWaterReleasesIt() {
        VolumetricWater water = new VolumetricWater();
        VolumetricWater.Change broken = new VolumetricWater.Change();
        broken.newAir = true;
        broken.waterBeside = true;
        water.onBlockChange(world, 5, 1, 5, broken);

        assertEquals(1000, water.count());
    }

    @Test
    void waterSpreadingFromDropletWaterJoinsIt() {
        VolumetricWater water = new VolumetricWater();
        water.onBlockChange(world, 0, 0, 0, bucketPour());
        VolumetricWater.Change spread = new VolumetricWater.Change();
        spread.oldAir = true;
        spread.newWater = true;
        water.onBlockChange(world, 1, 0, 0, spread);

        assertTrue(water.isVolumetric(1, 0, 0));
        assertEquals(1000, water.count());

        VolumetricWater.Change drained = new VolumetricWater.Change();
        drained.oldWater = true;
        drained.newAir = true;
        water.onBlockChange(world, 1, 0, 0, drained);
        assertFalse(water.isVolumetric(1, 0, 0));
    }

    @Test
    void poursPastTheCapacityStayOrdinaryWater() {
        VolumetricWater water = new VolumetricWater();
        for (int i = 0; i < 5; i++) {
            water.onBlockChange(world, i * 3, 0, 0, bucketPour());
        }

        assertEquals(4000, water.count());
        assertFalse(water.isVolumetric(12, 0, 0));
    }

    @Test
    void aNewWorldForgetsEveryDroplet() {
        VolumetricWater water = new VolumetricWater();
        water.onBlockChange(world, 0, 0, 0, bucketPour());
        world.level = new Object();
        water.tick(world);

        assertEquals(0, water.count());
        assertFalse(water.isVolumetric(0, 0, 0));
    }

    private static VolumetricWater.Change bucketPour() {
        VolumetricWater.Change change = new VolumetricWater.Change();
        change.oldAir = true;
        change.newWater = true;
        change.newSource = true;
        change.bucketPour = true;
        return change;
    }

    /** Solid ground below y = 0 and air above, all loaded, with the player far away. */
    private static final class Floor implements TerrainWorld {
        Object level = new Object();
        final List<long[]> remeshed = new ArrayList<long[]>();

        @Override
        public Object level() {
            return level;
        }

        @Override
        public Object player() {
            return this;
        }

        @Override
        public boolean paused() {
            return false;
        }

        @Override
        public double cameraX() {
            return 100;
        }

        @Override
        public double cameraY() {
            return 100;
        }

        @Override
        public double cameraZ() {
            return 100;
        }

        @Override
        public double feetX() {
            return 100;
        }

        @Override
        public double feetY() {
            return 100;
        }

        @Override
        public double feetZ() {
            return 100;
        }

        @Override
        public boolean walking() {
            return false;
        }

        @Override
        public void playerBox(double[] out) {
            out[0] = 99.7;
            out[1] = 100;
            out[2] = 99.7;
            out[3] = 100.3;
            out[4] = 101.8;
            out[5] = 100.3;
        }

        @Override
        public void playerMotion(double[] out) {
            out[0] = 0;
            out[1] = 0;
            out[2] = 0;
        }

        @Override
        public SnowSimulation.Roof roof(int x, int z) {
            return new SnowSimulation.Roof(0, 1);
        }

        @Override
        public boolean isLoaded(int x, int y, int z) {
            return true;
        }

        @Override
        public void collisionBoxes(int x, int y, int z, BoxConsumer consumer) {
            if (y < 0) {
                consumer.box(x, y, z, x + 1, y + 1, z + 1);
            }
        }

        @Override
        public int minY() {
            return -64;
        }

        @Override
        public void remesh(int x, int y, int z) {
            remeshed.add(new long[]{x, y, z});
        }
    }
}
