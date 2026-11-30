package cc.recte.fabric.anim;

import cc.recte.module.impl.anim.EmoteSample;

/** Implemented on every player render state: the local player's emote and walk style for its models to apply. */
public interface AnimatedAvatar {
    /** 0 unless the local player emotes. */
    float recte$anim$emoteWeight();

    void recte$anim$setEmoteWeight(float weight);

    EmoteSample recte$anim$emoteSample();

    boolean recte$anim$walks();

    void recte$anim$setWalks(boolean walks);
}
