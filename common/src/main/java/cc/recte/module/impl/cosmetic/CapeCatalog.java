package cc.recte.module.impl.cosmetic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Official Mojang capes, identified by the hash of their texture on textures.minecraft.net. */
public final class CapeCatalog {
    private static final List<Cape> CAPES;

    static {
        List<Cape> capes = new ArrayList<Cape>();
        capes.add(new Cape("MineCon 2011", "953cac8b779fe41383e675ee2b86071a71658f2180f56fbce8aa315ea70e2ed6"));
        capes.add(new Cape("MineCon 2012", "a2e8d97ec79100e90a75d369d1b3ba81273c4f82bc1b737e934eed4a854be1b6"));
        capes.add(new Cape("MineCon 2013", "153b1a0dfcbae953cdeb6f2c2bf6bf79943239b1372780da44bcbb29273131da"));
        capes.add(new Cape("MineCon 2015", "b0cc08840700447322d953a02b965f1d65a13a603bf64b17c803c21446fe1635"));
        capes.add(new Cape("MineCon 2016", "e7dfea16dc83c97df01a12fabbd1216359c0cd0ea42f9999b6e97c584963e980"));
        capes.add(new Cape("Migrator", "2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933"));
        capes.add(new Cape("Vanilla", "f9a76537647989f9a0b6d001e320dac591c359e9e61a31f4ce11c88f207f0ad4"));
        capes.add(new Cape("Cherry Blossom", "afd553b39358a24edfe3b8a9a939fa5fa4faa4d9a9c3d6af8eafb377fa05c2bb"));
        capes.add(new Cape("15th Anniversary", "cd9d82ab17fd92022dbd4a86cde4c382a7540e117fae7b9a2853658505a80625"));
        capes.add(new Cape("Purple Heart", "cb40a92e32b57fd732a00fc325e7afb00a7ca74936ad50d8e860152e482cfbde"));
        capes.add(new Cape("Followers", "Follower's", "569b7f2a1d00d26f30efe3f9ab9ac817b1e6d35f4f3cfb0324ef2d328223d350"));
        capes.add(new Cape("MCC 15th Year", "56c35628fe1c4d59dd52561a3d03bfa4e1a76d397c8b9c476c2f77cb6aebb1df"));
        capes.add(new Cape("Minecraft Experience", "7658c5025c77cfac7574aab3af94a46a8886e3b7722a895255fbf22ab8652434"));
        capes.add(new Cape("Mojang Office", "5c29410057e32abec02d870ecb52ec25fb45ea81e785a7854ae8429d7236ca26"));
        capes.add(new Cape("Founders", "Founder's", "99aba02ef05ec6aa4d42db8ee43796d6cd50e4b2954ab29f0caeb85f96bf52a1"));
        capes.add(new Cape("Pan", "28de4a81688ad18b49e735a273e086c18f1e3966956123ccb574034c06f5d336"));
        capes.add(new Cape("Common", "5ec930cdd2629c8771655c60eebeb867b4b6559b0e6d3bc71c40c96347fa03f0"));
        capes.add(new Cape("Home", "1de21419009db483900da6298a1e6cbf9f1bc1523a0dcdc16263fab150693edd"));
        capes.add(new Cape("Menace", "dbc21e222528e30dc88445314f7be6ff12d3aeebc3c192054fba7e3b3f8c77b1"));
        capes.add(new Cape("Yearn", "308b32a9e303155a0b4262f9e5483ad4a22e3412e84fe8385a0bdd73dc41fa89"));
        capes.add(new Cape("Copper", "5e6f3193e74cd16cdd6637d9bae5484e3a37ff2a14c2d157c659a07810b1bdca"));
        capes.add(new Cape("Zombie Horse", "a3f6e4f14801f3ea55e3d95b9b4ef3b5e8802d947f669de93d6ec4b9354a436b"));
        capes.add(new Cape("Moonlight Trail", "fe8a02dfe9e390e44ff33d69feef9d3943f76d3901015bbd50f0b67722d288bd"));
        capes.add(new Cape("Crafter", "479eacefa3cdd7aca94207f36c0dd449653ddf259daf40544a5866baf05eee22"));
        capes.add(new Cape("Builder", "2c579968c64c1719740fd8c2a451461879b238002574fce48f7d1a7c36a1c7d4"));
        capes.add(new Cape("Hero", "bb384a1079b9a6f2811520c7991b6e8150d02e5a96457e44509e30822f72f38e"));
        capes.add(new Cape("Twisted", "24aafc451aa2cc34ddc7265211678585c0ef4da4d32edb75ecec1bd8b5408381"));
        capes.add(new Cape("Aurora", "7c418dfbd37412a55e9f1425c9807a591ad10cf71b1edb576a587be9114c277f"));
        capes.add(new Cape("Mojang Studios", "9e507afc56359978a3eb3e32367042b853cddd0995d17d0da995662913fb00f7"));
        capes.add(new Cape("Mojang", "5786fe99be377dfb6858859f926c4dbc995751e91cee373468c5fbf4865e7151"));
        capes.add(new Cape("Mojang Classic", "Mojang (Classic)", "8f120319222a9f4a104e2f5cb97b2cda93199a2ee9e1585cb8d09d6f687cb761"));
        capes.add(new Cape("Realms MapMaker", "17912790ff164b93196f08ba71d0e62129304776d0f347334f8a6eae509f8a56"));
        capes.add(new Cape("Scrolls Champion", "3efadf6510961830f9fcc077f19b4daf286d502b5f5aafbd807c7bbffcaca245"));
        capes.add(new Cape("Cobalt", "ca35c56efe71ed290385f4ab5346a1826b546a54d519e6a3ff01efa01acce81"));
        capes.add(new Cape("Moderator", "ae677f7d98ac70a533713518416df4452fe5700365c09cf45d0d156ea9396551"));
        capes.add(new Cape("Translator", "1bf91499701404e21bd46b0191d63239a4ef76ebde88d27e4d430ac211df681e"));
        capes.add(new Cape("Chinese Translator", "2262fb1d24912209490586ecae98aca8500df3eff91f2a07da37ee524e7e3cb6"));
        capes.add(new Cape("Cheapsh0t", "ca29f5dd9e94fb1748203b92e36b66fda80750c87ebc18d6eafdb0e28cc1d05f"));
        capes.add(new Cape("Millionth Customer", "70efffaf86fe5bc089608d3cb297d3e276b9eb7a8f9f2fe6659c23a2d8b18edf"));
        capes.add(new Cape("dB", "bcfbe84c6542a4a5c213c1cacf8979b5e913dcb4ad783a8b80e3c4a7d5c8bdac"));
        capes.add(new Cape("Snowman", "23ec737f18bfe4b547c95935fc297dd767bb84ee55bfd855144d279ac9bfd9fe"));
        capes.add(new Cape("Spade", "2e002d5e1758e79ba51d08d92a0f3a95119f2f435ae7704916507b6c565a7da8"));
        capes.add(new Cape("Prismarine", "d8f8d13a1adf9636a16c31d47f3ecc9bb8d8533108aa5ad2a01b13b1a0c55eac"));
        capes.add(new Cape("Turtle", "5048ea61566353397247d2b7d946034de926b997d5e66c86483dfb1e031aee95"));
        capes.add(new Cape("Birthday", "2056f2eebd759cce93460907186ef44e9192954ae12b227d817eb4b55627a7fc"));
        capes.add(new Cape("Valentine", "e578ef995fabcf0a94768f9651ac3aaba30c59ef85d2438e9b3e0cc1d810652b"));
        capes.add(new Cape("Oxeye", "7706b5f5fc90329691e59277dcc66ba20572219fa8e5da472afd5235fad12cc8"));
        capes.add(new Cape("Blueprint", "fdcf48f01ec480d1d7cbec27f7ddce48c9da2be6724641109444dae58d4cd013"));
        capes.add(new Cape("Bacon", "fd14214cd8073059e93d9c626260f5df85e5a959181537119df56cadaf5002cc"));
        CAPES = Collections.unmodifiableList(capes);
    }

    private CapeCatalog() {
    }

    public static List<Cape> all() {
        return CAPES;
    }

    /** Option values for a mode setting, in catalog order. */
    public static String[] names() {
        String[] names = new String[CAPES.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = CAPES.get(i).name();
        }
        return names;
    }

    /** Null if no cape has that name. */
    public static Cape byName(String name) {
        for (Cape cape : CAPES) {
            if (cape.name().equals(name)) {
                return cape;
            }
        }
        return null;
    }

    public static final class Cape {
        private final String name;
        private final String label;
        private final String hash;

        Cape(String name, String hash) {
            this(name, name, hash);
        }

        Cape(String name, String label, String hash) {
            this.name = name;
            this.label = label;
            this.hash = hash;
        }

        /** Stable id, stored in the config. */
        public String name() {
            return name;
        }

        /** The cape's official spelling, for display. */
        public String label() {
            return label;
        }

        /** The texture's id on Mojang's texture server: a SHA-256 in hex without leading zeros (Cobalt has 63 digits). */
        public String hash() {
            return hash;
        }

        public String url() {
            return "https://textures.minecraft.net/texture/" + hash;
        }
    }
}
