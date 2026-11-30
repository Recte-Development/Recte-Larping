package cc.recte.platform;

/** A status effect on the player; draw its icon with {@link Renderer#effectIcon}. */
public interface EffectView {
    String name();

    /** 0 for level I. */
    int amplifier();

    /** Remaining duration; negative for infinite effects. */
    int durationTicks();

    boolean isBeneficial();
}
