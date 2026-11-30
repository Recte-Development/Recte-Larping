package cc.recte.fabric.anim;

import cc.recte.module.impl.anim.EmoteProp;
import cc.recte.module.impl.anim.EmoteSample;

/** Implemented on every player render state: the local player's emote and walk style for its models to apply. */
public interface AnimatedAvatar {
    /** 0 unless the local player emotes. */
    float recte$anim$emoteWeight();

    void recte$anim$setEmoteWeight(float weight);

    EmoteSample recte$anim$emoteSample();

    boolean recte$anim$walks();

    void recte$anim$setWalks(boolean walks);

    /** The prop of the local player's emote or Yart hit, or null. */
    EmoteProp recte$anim$prop();

    /** Times the prop's effects: the emote's loop progress or the hit's animation frame. */
    float recte$anim$cycle();

    void recte$anim$setProp(EmoteProp prop, float cycle);
}
