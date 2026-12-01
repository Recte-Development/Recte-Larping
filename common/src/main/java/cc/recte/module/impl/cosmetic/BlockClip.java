package cc.recte.module.impl.cosmetic;

/** The blocks around a pet, for keeping it out of walls and finding the ground under it. */
public interface BlockClip {
    /**
     * Whether the segment meets a block's collision shape, or with liquids also a liquid surface, writing the first
     * point it meets into hit as x, y, z.
     */
    boolean clip(double fromX, double fromY, double fromZ, double toX, double toY, double toZ, boolean liquids,
            double[] hit);
}
