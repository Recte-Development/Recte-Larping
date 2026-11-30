package cc.recte.module.impl.cosmetic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/** The shipped pet meshes, loaded on first use; one that fails to load stays missing until restart. */
public final class PetMeshes {
    private static final Logger LOGGER = LogManager.getLogger(PetMeshes.class);
    private static PetMesh coin;
    private static boolean coinFailed;
    private static PetMesh sahur;
    private static boolean sahurFailed;

    private PetMeshes() {
    }

    /** The crypto coin, or null if it failed to load. */
    public static synchronized PetMesh coin() {
        if (coin == null && !coinFailed) {
            try {
                coin = PetMesh.load(PetMesh.COIN_RESOURCE, PetMesh.COIN, PetMesh.COIN_MAX_VERTICES);
            } catch (IOException e) {
                coinFailed = true;
                LOGGER.error("Crypto coin mesh unavailable; coins hidden until restart", e);
            }
        }
        return coin;
    }

    /** Tung Tung Tung Sahur, 0.6 blocks tall and centered on its origin, facing +Z; null if it failed to load. */
    public static synchronized PetMesh sahur() {
        if (sahur == null && !sahurFailed) {
            try {
                sahur = PetMesh.load(PetMesh.SAHUR_RESOURCE, PetMesh.SAHUR, PetMesh.SAHUR_MAX_VERTICES);
                if (sahur.height() < 0.001f) {
                    throw new IOException("Tung Tung Tung Sahur mesh is flat: height " + sahur.height());
                }
            } catch (IOException e) {
                sahur = null;
                sahurFailed = true;
                LOGGER.error("Tung Tung Tung Sahur mesh unavailable; hidden until restart", e);
            }
        }
        return sahur;
    }
}
