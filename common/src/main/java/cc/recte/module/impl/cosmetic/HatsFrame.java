package cc.recte.module.impl.cosmetic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The hats one player wears in one frame, in head-part space. Every hat sits on the head on its own; selecting
 * several overlaps them. The Hats module fills it in; after that a version may draw it later in the frame.
 */
public final class HatsFrame {
    private static final float COIN_SCALE = 0.19666666f;
    private static final int[] CROWN_COINS = {CryptoCoin.BITCOIN.ordinal(), CryptoCoin.SOLANA.ordinal(),
            CryptoCoin.LITECOIN.ordinal(), CryptoCoin.ETHEREUM.ordinal()};

    private final float seconds;
    private final float light;
    private ConeSettings cone;
    private float crownSize;
    private boolean crownCoins;
    private float haloSize;
    private float accessoryOpacity = 1;
    private Kippah kippah;
    private Headband headband;
    private final List<Textured> textured = new ArrayList<Textured>();

    /** @param light 0..1, the world light at the wearer's eyes, which dims the crown's polish and the fabrics */
    public HatsFrame(float seconds, float light) {
        this.seconds = seconds;
        this.light = light;
    }

    public HatsFrame cone(ConeSettings settings) {
        cone = settings;
        return this;
    }

    /** @param coins whether crypto coins take the place of its four cardinal gems */
    public HatsFrame crown(float size, boolean coins) {
        crownSize = size;
        crownCoins = coins;
        if (coins) {
            for (int slot = 0; slot < 4; slot++) {
                textured.add(Textured.coin(CryptoCoin.values()[CROWN_COINS[slot]], slot, size));
            }
        }
        return this;
    }

    public HatsFrame halo(float size) {
        haloSize = size;
        return this;
    }

    /** Crown and halo transparency. */
    public HatsFrame accessoryOpacity(float opacity) {
        accessoryOpacity = opacity;
        return this;
    }

    /** @param fabric the cap's color, its alpha the kippah's opacity; star likewise */
    public HatsFrame kippah(float radius, float height, float offset, int fabric, int star, boolean outline) {
        kippah = new Kippah(radius, height, offset, fabric, star, outline);
        return this;
    }

    public HatsFrame headband(Headband band) {
        headband = band;
        return this;
    }

    public HatsFrame textured(Textured part) {
        textured.add(part);
        return this;
    }

    /** Whether anything untextured is drawn with that blend. */
    public boolean has(CosmeticBlend blend) {
        boolean accessory = crownSize > 0 || haloSize > 0;
        boolean opaque = accessoryOpacity >= 0.995f;
        boolean kippahSolid = kippah != null && kippah.isSolid();
        switch (blend) {
            case SOLID:
                return accessory && opaque || kippahSolid || headband != null;
            case TRANSLUCENT:
                return cone != null || haloSize > 0 || accessory && !opaque || kippah != null && !kippahSolid
                        || headband != null && headband.design == HeadbandHat.Design.FLAME;
            case ADDITIVE:
                return cone != null && cone.outline || haloSize > 0;
            default:
                throw new IllegalArgumentException(blend.name());
        }
    }

    /** Emits the untextured hats of one blend. The viewer is in head-part space, for view-dependent shading. */
    public void emit(CosmeticBlend blend, QuadSink sink, float[] viewer) {
        boolean opaque = accessoryOpacity >= 0.995f;
        float lit = 0.28f + 0.72f * light;
        switch (blend) {
            case SOLID:
            case TRANSLUCENT:
                boolean solid = blend == CosmeticBlend.SOLID;
                if (opaque == solid) {
                    if (crownSize > 0) {
                        CrownHat.emit(sink, crownSize, accessoryOpacity, lit, viewer, !crownCoins);
                    }
                    if (haloSize > 0) {
                        HaloHat.torus(sink, haloSize, accessoryOpacity, 1);
                    }
                }
                if (kippah != null && kippah.isSolid() == solid) {
                    KippahHat.emit(sink, kippah.radius, kippah.height, kippah.offset, kippah.fabric, kippah.star,
                            kippah.outline, lit);
                }
                if (solid && headband != null) {
                    HeadbandHat.emitCloth(sink, headband.design, headband.cloth, headband.accent, headband.emblem,
                            headband.shift, headband.tails.points(), lit, seconds);
                }
                if (!solid) {
                    if (cone != null) {
                        ConeHat.surface(sink, cone.radius, cone.height, cone.offset, cone.top, cone.rim);
                    }
                    if (haloSize > 0) {
                        HaloHat.sparkles(sink, haloSize, accessoryOpacity * HaloHat.pulse(seconds), seconds, viewer);
                    }
                    if (headband != null && headband.design == HeadbandHat.Design.FLAME) {
                        HeadbandHat.emitFlames(sink, headband.accent, headband.tip, lit, seconds);
                    }
                }
                break;
            case ADDITIVE:
                if (cone != null && cone.outline) {
                    ConeHat.outline(sink, cone.radius, cone.offset, cone.rim);
                }
                if (haloSize > 0) {
                    HaloHat.band(sink, haloSize, accessoryOpacity * HaloHat.pulse(seconds), 1, seconds, viewer);
                    // In place of a bloom pass, a dim copy of the torus and a wider band.
                    HaloHat.torus(sink, haloSize, accessoryOpacity, HaloHat.GLOW_STRENGTH);
                    HaloHat.band(sink, haloSize, accessoryOpacity * HaloHat.GLOW_STRENGTH, HaloHat.GLOW_SPREAD, seconds,
                            viewer);
                }
                break;
            default:
                throw new IllegalArgumentException(blend.name());
        }
    }

    public boolean wearsHeadband() {
        return headband != null;
    }

    /** The textured hats: mesh hats, the hood, the horns and their glow, the crown's coins. */
    public List<Textured> textured() {
        return Collections.unmodifiableList(textured);
    }

    /** The cone's shape and colors, which carry its opacity. */
    public static final class ConeSettings {
        final float radius;
        final float height;
        final float offset;
        final int top;
        final int rim;
        final boolean outline;

        public ConeSettings(float radius, float height, float offset, int top, int rim, boolean outline) {
            this.radius = radius;
            this.height = height;
            this.offset = offset;
            this.top = top;
            this.rim = rim;
            this.outline = outline;
        }
    }

    private static final class Kippah {
        final float radius;
        final float height;
        final float offset;
        final int fabric;
        final int star;
        final boolean outline;

        Kippah(float radius, float height, float offset, int fabric, int star, boolean outline) {
            this.radius = radius;
            this.height = height;
            this.offset = offset;
            this.fabric = fabric;
            this.star = star;
            this.outline = outline;
        }

        boolean isSolid() {
            return (fabric >>> 24) / 255.0 >= 0.995;
        }
    }

    /** One headband's design and colors, with the wearer's tails as they hang this frame. */
    public static final class Headband {
        final HeadbandHat.Design design;
        final int cloth;
        final int accent;
        final int tip;
        final boolean emblem;
        final boolean shift;
        final HeadbandTails tails;

        private Headband(HeadbandHat.Design design, int cloth, int accent, int tip, boolean emblem, boolean shift,
                HeadbandTails tails) {
            this.design = design;
            this.cloth = cloth;
            this.accent = accent;
            this.tip = tip;
            this.emblem = emblem;
            this.shift = shift;
            this.tails = tails;
        }

        public static Headband karate(int cloth, int emblemColor, boolean emblem, HeadbandTails tails) {
            return new Headband(HeadbandHat.Design.KARATE, cloth, emblemColor, 0, emblem, false, tails);
        }

        public static Headband ninja(int cloth, int plate, HeadbandTails tails) {
            return new Headband(HeadbandHat.Design.NINJA, cloth, plate, 0, false, false, tails);
        }

        public static Headband flame(int cloth, int flame, int tip, HeadbandTails tails) {
            return new Headband(HeadbandHat.Design.FLAME, cloth, flame, tip, false, false, tails);
        }

        public static Headband rainbow(boolean shift, HeadbandTails tails) {
            return new Headband(HeadbandHat.Design.RAINBOW, 0xFFFFFFFF, 0, 0, false, shift, tails);
        }
    }

    /**
     * A textured part, opaque with its lighting baked into vertex colors and back faces culled, or additive for a
     * glow. Its texture ships in the recte namespace, comes from the user's imports, or for horns is the imported
     * horns texture recolored for a style.
     */
    public static final class Textured {
        /** Under the recte namespace when shipped, under the imported folder otherwise. */
        public final String texture;
        public final boolean imported;
        /** The style to recolor the imported horns texture for, with its three colors; null for other parts. */
        public final HornStyle horns;
        public final int hornColor;
        public final int fireColor;
        public final int coreColor;
        public final boolean additive;
        private final HatMesh mesh;
        private final float size;
        private final int tint;
        private final int coinSlot;

        private Textured(String texture, boolean imported, HornStyle horns, int hornColor, int fireColor,
                int coreColor, boolean additive, HatMesh mesh, float size, int tint, int coinSlot) {
            this.texture = texture;
            this.imported = imported;
            this.horns = horns;
            this.hornColor = hornColor;
            this.fireColor = fireColor;
            this.coreColor = coreColor;
            this.additive = additive;
            this.mesh = mesh;
            this.size = size;
            this.tint = tint;
            this.coinSlot = coinSlot;
        }

        public static Textured mesh(MeshHat hat, HatMesh mesh, float size) {
            return new Textured(hat.isShipped() ? MeshHat.SHAKESPEARE_TEXTURE : hat.texturePath(), !hat.isShipped(),
                    null, 0, 0, 0, false, mesh, size, 0xFFFFFFFF, -1);
        }

        /** The Dominus hood, its baked shading scaled by tint; white leaves it unchanged. */
        public static Textured hood(HatMesh mesh, float size, int tint) {
            return new Textured("models/hats/dominus.png", true, null, 0, 0, 0, false, mesh, size, tint, -1);
        }

        public static Textured horns(HatMesh mesh, float size, HornStyle style, int horn, int fire, int core) {
            return new Textured(HornStyle.TEXTURE_PATH, true, style, horn, fire, core, false, mesh, size, 0xFFFFFFFF,
                    -1);
        }

        /** The horns' glowing tips again, additively, standing in for the reference's bloom. */
        public static Textured hornGlow(HatMesh mesh, float size, HornStyle style, int horn, int fire, int core) {
            return new Textured(HornStyle.TEXTURE_PATH, true, style, horn, fire, core, true, mesh, size, 0xFFFFFFFF,
                    -1);
        }

        static Textured coin(CryptoCoin coin, int slot, float size) {
            return new Textured(coin.texture(), false, null, 0, 0, 0, false, null, size, 0xFFFFFFFF, slot);
        }

        /** Every triangle as a quad repeating its last corner, in head-part space. */
        public void emit(QuadSink sink) {
            if (coinSlot >= 0) {
                emitCoin(sink);
            } else if (additive) {
                mesh.emitGlow((x, y, z, u, v, argb) -> sink.vertex(x, y, z, u, v,
                        Argb.scaleAlpha(argb, HaloHat.GLOW_STRENGTH)), size);
            } else {
                mesh.emitTinted(sink, size, tint);
            }
        }

        /**
         * A coin standing in a cardinal bezel of the crown, its face outward and its mark upright: front Bitcoin,
         * left Solana, back Litecoin, right Ethereum.
         */
        private void emitCoin(QuadSink sink) {
            PetMesh coin = PetMeshes.coin();
            if (coin == null) {
                return;
            }
            float angle = (float) Math.toRadians(90 * coinSlot);
            float x = 0.32f * (float) Math.sin(angle);
            float z = -0.32f * (float) Math.cos(angle);
            Affine transform = new Affine()
                    .translate(x * size, -0.5f, z * size)
                    .rotateY((float) Math.PI - angle)
                    .rotateZ((float) Math.PI)
                    .scale(COIN_SCALE * size);
            coin.emit(sink, transform);
        }
    }
}
