package cc.recte.module.impl.lyrics;

/** The block query World Lyrics needs from the version's world while it places a line. */
public interface LyricsWorld {
    /**
     * Distance from (x, y, z) along the unit direction to the first block collision shape within maxDistance,
     * ignoring fluids; NaN when nothing is hit, the ray starts inside a block, or it reaches an unloaded chunk.
     */
    double blockDistance(double x, double y, double z, double dx, double dy, double dz, double maxDistance);
}
