package cc.recte.forge.anim;

/** Implemented on every biped model, so emotes and walk styles can pose it and restore it. */
public interface AnimatedModel {
    /** Made on first use. */
    ModelAnimation recte$anim$animation();
}
