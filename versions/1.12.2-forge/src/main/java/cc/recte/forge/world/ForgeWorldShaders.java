package cc.recte.forge.world;

import cc.recte.module.impl.world.WorldShaders;
import net.minecraft.client.renderer.OpenGlHelper;

import java.lang.reflect.Field;

/** The passes are GLSL 1.20 programs run through GL20; an OptiFine shader pack, when loaded, pauses them. */
public final class ForgeWorldShaders implements WorldShaders {
    private boolean shaderPackChecked;
    private Field shaderPackLoaded;

    @Override
    public boolean supported() {
        return OpenGlHelper.shadersSupported;
    }

    @Override
    public boolean shaderPackActive() {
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
