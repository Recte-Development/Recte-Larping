package cc.recte.fabric.anim;

import cc.recte.module.impl.anim.EmoteSample;

/** Implemented on every player render state: the local player's emote and walk style for its models to apply. */
public interface AnimatedAvatar {
    /** 0 unless the local player emotes. */
    float recte$emoteWeight();

    void recte$setEmoteWeight(float weight);

    EmoteSample recte$emoteSample();

    boolean recte$walks();

    void recte$setWalks(boolean walks);
}
