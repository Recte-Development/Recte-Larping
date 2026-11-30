package cc.recte.module.impl.cosmetic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/** The shipped pet meshes, loaded on first use; one that fails to load stays missing until restart. */
public final class PetMeshes {
    private static final Logger LOGGER = LogManager.getLogger(PetMeshes.class);
    private static PetMesh coin;
    private static boolean coinFailed;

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
}
