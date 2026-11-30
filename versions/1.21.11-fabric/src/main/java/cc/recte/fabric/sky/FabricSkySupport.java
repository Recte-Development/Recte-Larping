package cc.recte.fabric.sky;

import cc.recte.Recte;
import cc.recte.module.impl.sky.SkySupport;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;

import java.lang.reflect.Method;

/** Iris shader packs replace the sky pipeline, so the sky module stays out of their way. */
public final class FabricSkySupport implements SkySupport {
    private static Object irisApi;
    private static Method shaderPackInUse;
    private static boolean warned;

    @Override
    public String unavailableReason() {
        return shaderPackInUse() ? "Off while an Iris shader pack is in use" : null;
    }

    private static boolean shaderPackInUse() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return false;
        }
        try {
            if (shaderPackInUse == null) {
                irisApi = Class.forName("net.irisshaders.iris.api.v0.IrisApi").getMethod("getInstance").invoke(null);
                shaderPackInUse = irisApi.getClass().getMethod("isShaderPackInUse");
            }
            return (Boolean) shaderPackInUse.invoke(irisApi);
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!warned) {
                warned = true;
                LogManager.getLogger(Recte.NAME).warn("Iris is loaded without its shader pack API; the sky stays vanilla", e);
            }
            return true;
        }
    }
}
