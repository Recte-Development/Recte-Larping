package cc.recte.forge.anim;

/** Implemented on every model part: what a {@link LimbRig} needs to copy a limb and draw the copy in its place. */
public interface LimbPart {
    int recte$anim$textureU();

    int recte$anim$textureV();

    /** While set, the part draws its children but not its own box. */
    void recte$anim$skipBox(boolean skip);
}
