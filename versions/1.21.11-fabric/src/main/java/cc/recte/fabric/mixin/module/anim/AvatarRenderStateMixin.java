package cc.recte.fabric.mixin.module.anim;

import cc.recte.fabric.anim.AnimatedAvatar;
import cc.recte.module.impl.anim.EmoteSample;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements AnimatedAvatar {
    @Unique
    private float recte$emoteWeight;
    @Unique
    private EmoteSample recte$emoteSample;
    @Unique
    private boolean recte$walks;

    @Override
    public float recte$emoteWeight() {
        return recte$emoteWeight;
    }

    @Override
    public void recte$setEmoteWeight(float weight) {
        recte$emoteWeight = weight;
    }

    /** Made on first use: render states are new every frame, and only the local player's emotes. */
    @Override
    public EmoteSample recte$emoteSample() {
        if (recte$emoteSample == null) {
            recte$emoteSample = new EmoteSample();
        }
        return recte$emoteSample;
    }

    @Override
    public boolean recte$walks() {
        return recte$walks;
    }

    @Override
    public void recte$setWalks(boolean walks) {
        recte$walks = walks;
    }
}
