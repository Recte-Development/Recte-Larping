package cc.recte.module.impl.cosmetic;

/**
 * The hats drawn from an HRN1 mesh and its texture. Shakespeare ships with Recte; the others are Roblox catalog
 * exports it may not redistribute, read from the user's imports. Hooded hats cover the head, which is then not
 * drawn. Several Dominus hats share one mesh and differ only in texture.
 */
public enum MeshHat {
    BLACK_VALKYRIE("black_valkyrie", "Black Valkyrie", null, false, "Wear the Black Valkyrie helm"),
    BLUE_VALKYRIE("blue_valkyrie", "Blue Valkyrie", null, false, "Wear the Blue Valkyrie helm"),
    EMERALD_VALKYRIE("emerald_valkyrie", "Emerald Valkyrie", null, false, "Wear the Emerald Valkyrie helm"),
    BLACK_SPARKLE_FEDORA("black_sparkle_fedora", "Black Sparkle Time Fedora", null, false,
            "Wear the Black Sparkle Time Fedora"),
    PURPLE_SPARKLE_FEDORA("purple_sparkle_fedora", "Purple Sparkle Time Fedora", null, false,
            "Wear the Purple Sparkle Time Fedora"),
    VOID_STAR("void_star", "Void Star", null, false, "Wear The Void Star"),
    SHAKESPEARE("shakespeare", "Shakespeare", null, false, "Wear a sculpted Shakespeare bust"),
    DOMINUS_EMPYREUS("dominus_empyreus", "Dominus Empyreus", null, true, null),
    DOMINUS_FRIGIDUS("dominus_frigidus", "Dominus Frigidus", "dominus_empyreus", true, null),
    DOMINUS_INFERNUS("dominus_infernus", "Dominus Infernus", "dominus_empyreus", true, null),
    DOMINUS_MESSOR("dominus_messor", "Dominus Messor", "dominus_empyreus", true, null),
    DOMINUS_VESPERTILIO("dominus_vespertilio", "Dominus Vespertilio", null, true, null),
    DOMINUS_AUREUS("dominus_aureus", "Dominus Aureus", null, true, null),
    DOMINUS_ASTRA("dominus_astra", "Dominus Astra", null, true, null),
    DOMINUS_REX("dominus_rex", "Dominus Rex", "dominus_empyreus", true, null),
    DOMINUS_PITTACIUM("dominus_pittacium", "Dominus Pittacium", null, true, null),
    DOMINUS_PRAEFECTUS("dominus_praefectus", "Dominus Praefectus", null, true, null),
    DOMINUS_FORMIDULOSUS("dominus_formidulosus", "Dominus Formidulosus", null, true, null),
    DOMINUS_DESPERATIONIS("dominus_desperationis", "Dominus Desperationis", null, true, null),
    DEADLY_DARK_DOMINUS("deadly_dark_dominus", "Deadly Dark Dominus", null, true, null),
    DIY_DOMINUS_EMPYREUS("diy_dominus_empyreus", "DIY Dominus Empyreus", null, true, null),
    DIY_DEADLY_DARK_DOMINUS("diy_deadly_dark_dominus", "DIY Deadly Dark Dominus", "diy_dominus_empyreus", true,
            null);

    /** The shipped bust's texture, in the recte namespace. */
    public static final String SHAKESPEARE_TEXTURE = "cosmetics/hats/shakespeare.png";
    public static final String SHAKESPEARE_MESH = "/assets/recte/cosmetics/hats/shakespeare.bin";

    private final String id;
    private final String label;
    private final String meshId;
    private final boolean hooded;
    private final String description;

    MeshHat(String id, String label, String sharedMesh, boolean hooded, String description) {
        this.id = id;
        this.label = label;
        this.meshId = sharedMesh != null ? sharedMesh : id;
        this.hooded = hooded;
        this.description = description != null ? description : "Wear Roblox's " + label;
    }

    /** The toggle's name, and the start of its Size setting's. */
    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    public boolean isHooded() {
        return hooded;
    }

    public boolean isShipped() {
        return this == SHAKESPEARE;
    }

    /** Where the user imports the mesh, under the imported folder; shared by hats with the same mesh. */
    public String meshPath() {
        return "models/hats/" + meshId + ".bin";
    }

    public String texturePath() {
        return "models/hats/" + id + ".png";
    }

    String meshId() {
        return meshId;
    }
}
