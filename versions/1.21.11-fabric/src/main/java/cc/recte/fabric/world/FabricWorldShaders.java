package cc.recte.fabric.world;

import cc.recte.Recte;
import cc.recte.module.impl.world.WorldShaders;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;

import java.lang.reflect.Method;

/** The core profile always runs the passes; an Iris shader pack in use pauses them. */
public final class FabricWorldShaders implements WorldShaders {
    private Object irisApi;
    private Method shaderPackInUse;
    private boolean warned;

    @Override
    public boolean supported() {
        return true;
    }

    @Override
    public boolean shaderPackActive() {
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
                LogManager.getLogger(Recte.NAME).warn(
                        "Iris is loaded without its shader pack API; the world shader passes stay off", e);
            }
            return true;
        }
    }
}
