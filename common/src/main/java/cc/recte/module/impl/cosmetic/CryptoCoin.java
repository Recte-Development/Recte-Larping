package cc.recte.module.impl.cosmetic;

/** The coins Crypto Pets and the crown share; every one uses the same mesh with its own texture. */
public enum CryptoCoin {
    BITCOIN("Bitcoin", "bitcoin", 0xFFF7931A),
    SOLANA("Solana", "solana", 0xFF9945FF),
    ETHEREUM("Ethereum", "ethereum", 0xFF627EEA),
    LITECOIN("Litecoin", "litecoin", 0xFF345D9D),
    MONERO("Monero", "monero", 0xFFFF6600);

    private final String label;
    private final String folder;
    final int sparkColor;

    CryptoCoin(String label, String folder, int sparkColor) {
        this.label = label;
        this.folder = folder;
        this.sparkColor = sparkColor;
    }

    public String label() {
        return label;
    }

    /** In the recte namespace. */
    public String texture() {
        return "cosmetics/pets/" + folder + "/albedo.png";
    }
}
