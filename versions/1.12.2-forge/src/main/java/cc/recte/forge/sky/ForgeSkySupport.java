package cc.recte.forge.sky;

import cc.recte.module.impl.sky.SkySupport;
import net.minecraft.client.renderer.OpenGlHelper;

import java.lang.reflect.Field;

/** Shader skies need GLSL 1.20 support, and stay out of the way of an OptiFine shader pack. */
public final class ForgeSkySupport implements SkySupport {
    private static boolean shaderPackChecked;
    private static Field shaderPackLoaded;

    @Override
    public String unavailableReason() {
        if (!OpenGlHelper.shadersSupported) {
            return "Shaders are unavailable on this graphics card";
        }
        return shaderPackLoaded() ? "Off while an OptiFine shader pack is active" : null;
    }

    private static boolean shaderPackLoaded() {
        if (!shaderPackChecked) {
            shaderPackChecked = true;
            try {
                shaderPackLoaded = Class.forName("net.optifine.shaders.Shaders").getField("shaderPackLoaded");
            } catch (ReflectiveOperationException e) {
                shaderPackLoaded = null;
            }
        }
        try {
            return shaderPackLoaded != null && shaderPackLoaded.getBoolean(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("OptiFine's shaderPackLoaded flag is not readable", e);
        }
    }
}
