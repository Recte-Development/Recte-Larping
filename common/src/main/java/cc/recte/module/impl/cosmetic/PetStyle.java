package cc.recte.module.impl.cosmetic;

/** What the pet is. Bee needs Realism; Tung Tung Tung Sahur is a textured mesh rather than shapes. */
public enum PetStyle {
    DRAGON("Dragon", 0xFF58836D),
    JELLYFISH("Jellyfish", 0xFF90CADD),
    RUNE_ORB("Rune Orb", 0xFFC292FF),
    BEE("Bee", 0xFFDFB653),
    GHOST("Ghost", 0xFFE3E8E6),
    SAHUR("Tung Tung Tung Sahur", 0xFFFFFFFF);

    private final String label;
    private final int realistic;

    PetStyle(String label, int realistic) {
        this.label = label;
        this.realistic = realistic;
    }

    public String label() {
        return label;
    }

    /** The body color Realism gives it. */
    public int realistic() {
        return realistic;
    }

    public static PetStyle byLabel(String label) {
        for (PetStyle style : values()) {
            if (style.label.equals(label)) {
                return style;
            }
        }
        throw new IllegalArgumentException("No pet style " + label);
    }
}
