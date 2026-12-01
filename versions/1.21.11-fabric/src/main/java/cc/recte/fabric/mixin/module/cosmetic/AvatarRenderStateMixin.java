package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.ShapedAvatar;
import cc.recte.module.impl.cosmetic.JigglePhysics;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements ShapedAvatar {
    @Unique
    private float recte$cosmetics$boobs;
    @Unique
    private float recte$cosmetics$butt;
    @Unique
    private final float[] recte$cosmetics$motion = new float[JigglePhysics.MOTION_SIZE];

    @Override
    public float recte$cosmetics$boobs() {
        return recte$cosmetics$boobs;
    }

    @Override
    public float recte$cosmetics$butt() {
        return recte$cosmetics$butt;
    }

    @Override
    public void recte$cosmetics$setSizes(float boobs, float butt) {
        recte$cosmetics$boobs = boobs;
        recte$cosmetics$butt = butt;
    }

    @Override
    public float[] recte$cosmetics$motion() {
        return recte$cosmetics$motion;
    }
}
