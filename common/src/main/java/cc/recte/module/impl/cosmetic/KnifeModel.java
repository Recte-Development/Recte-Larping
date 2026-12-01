package cc.recte.module.impl.cosmetic;

/**
 * The first-person sword replacements: four knives with their own equip, inspect and attack clips, and three novelty
 * models posed in code. Equip and inspect times are seconds at inspect speed 1; for the knives they are the lengths of
 * the clips in their files.
 */
public enum KnifeModel {
    BAYONET("Bayonet", "bayonet", Kind.KNIFE, 1.0, 6.2, 0.85, 0, -0.03f, true),
    STILETTO("Stiletto", "stiletto", Kind.KNIFE, 1.0, 118 / 30.0, 1.0, 0, -0.07f, true),
    BUTTERFLY("Butterfly", "butterfly", Kind.KNIFE, 23 / 30.0, 4.1, 1.0, -0.021f, -0.09f, true),
    KARAMBIT("Karambit", "karambit", Kind.KNIFE, 1.0, 145 / 30.0, 1.0, 0, 0, false),
    LUXURY_WATCH("Luxury Watch", "dress_watch", Kind.WATCH, 0.3, 5.2, 1.0, 0, 0, false),
    LEDGER_NANO_S("Ledger Nano S", "ledger_nano_s", Kind.LEDGER, 1, 1, 1, 0, 0, false),
    PURPLE_SILICONE("Purple Silicone", "purple_silicone", Kind.SILICONE, 1, 1, 1, 0, 0, false);

    enum Kind {
        KNIFE, WATCH, LEDGER, SILICONE
    }

    private final String option;
    private final String assetId;
    final Kind kind;
    final double equipSeconds;
    final double inspectSeconds;
    /** Divides the inspect duration; the Bayonet's long clip plays a little faster. */
    final double inspectRate;
    /** Where Model Scale scales the knife about, in raw model units across the blade. */
    final float offsetX;
    /** How far the grip sits along the knife's up axis from the palm, in raw model units before scaling. */
    final float gripDepth;
    /** Whether the forearm is tilted to 70 degrees from the knife's up axis; the Karambit is held as modeled. */
    final boolean tiltsPalm;

    KnifeModel(String option, String assetId, Kind kind, double equipSeconds, double inspectSeconds,
               double inspectRate, float offsetX, float gripDepth, boolean tiltsPalm) {
        this.option = option;
        this.assetId = assetId;
        this.kind = kind;
        this.equipSeconds = equipSeconds;
        this.inspectSeconds = inspectSeconds;
        this.inspectRate = inspectRate;
        this.offsetX = offsetX;
        this.gripDepth = gripDepth;
        this.tiltsPalm = tiltsPalm;
    }

    /** The Model setting's stored value. */
    public String option() {
        return option;
    }

    /** What the Model list shows: the stored value, except that the silicone case reads as pink. */
    public String label() {
        return this == PURPLE_SILICONE ? "Pink Silicone" : option;
    }

    /** The file name under the knives folder, without extension. */
    public String assetId() {
        return assetId;
    }

    public boolean isKnife() {
        return kind == Kind.KNIFE;
    }

    /** The knives and the watch; the Ledger and the silicone case have no inspect. */
    public boolean hasInspect() {
        return kind == Kind.KNIFE || kind == Kind.WATCH;
    }

    /** Model files Recte may not redistribute, which the user imports. */
    public boolean isImported() {
        return kind == Kind.KNIFE;
    }

    /** The palm sits half a pixel further down the arm for the novelty models. */
    float palmOffsetY() {
        return kind == Kind.KNIFE ? 7.5f : 8.0f;
    }

    /** Unknown values fall back to the Bayonet. */
    public static KnifeModel byOption(String option) {
        for (KnifeModel model : values()) {
            if (model.option.equals(option)) {
                return model;
            }
        }
        return BAYONET;
    }

    public static String[] options() {
        KnifeModel[] models = values();
        String[] options = new String[models.length];
        for (int i = 0; i < models.length; i++) {
            options[i] = models[i].option;
        }
        return options;
    }
}
