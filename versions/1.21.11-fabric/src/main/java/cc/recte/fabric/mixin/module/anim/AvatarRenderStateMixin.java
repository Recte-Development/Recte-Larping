package cc.recte.fabric.mixin.module.anim;

import cc.recte.fabric.anim.AnimatedAvatar;
import cc.recte.module.impl.anim.EmoteProp;
import cc.recte.module.impl.anim.EmoteSample;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements AnimatedAvatar {
    @Unique
    private float recte$anim$emoteWeight;
    @Unique
    private EmoteSample recte$anim$emoteSample;
    @Unique
    private boolean recte$anim$walks;
    @Unique
    private EmoteProp recte$anim$prop;
    @Unique
    private float recte$anim$cycle;

    @Override
    public float recte$anim$emoteWeight() {
        return recte$anim$emoteWeight;
    }

    @Override
    public void recte$anim$setEmoteWeight(float weight) {
        recte$anim$emoteWeight = weight;
    }

    /** Made on first use: render states are new every frame, and only the local player's emotes. */
    @Override
    public EmoteSample recte$anim$emoteSample() {
        if (recte$anim$emoteSample == null) {
            recte$anim$emoteSample = new EmoteSample();
        }
        return recte$anim$emoteSample;
    }

    @Override
    public boolean recte$anim$walks() {
        return recte$anim$walks;
    }

    @Override
    public void recte$anim$setWalks(boolean walks) {
        recte$anim$walks = walks;
    }

    @Override
    public EmoteProp recte$anim$prop() {
        return recte$anim$prop;
    }

    @Override
    public float recte$anim$cycle() {
        return recte$anim$cycle;
    }

    @Override
    public void recte$anim$setProp(EmoteProp prop, float cycle) {
        recte$anim$prop = prop;
        recte$anim$cycle = cycle;
    }
}
