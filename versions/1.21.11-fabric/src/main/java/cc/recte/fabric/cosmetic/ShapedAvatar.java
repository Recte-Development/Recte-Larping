package cc.recte.fabric.cosmetic;

import cc.recte.module.impl.cosmetic.JigglePhysics;

/** Implemented on every AvatarRenderState: the avatar's boobs and butt sizes, 0 for none, and their jiggle. */
public interface ShapedAvatar {
    float recte$cosmetics$boobs();

    float recte$cosmetics$butt();

    void recte$cosmetics$setSizes(float boobs, float butt);

    /** {@link JigglePhysics#MOTION_SIZE} values, all 0 while the shapes hold still. */
    float[] recte$cosmetics$motion();
}
