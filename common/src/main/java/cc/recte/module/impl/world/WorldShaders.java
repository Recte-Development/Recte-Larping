package cc.recte.module.impl.world;

/**
 * What this version lets the world modules' shader passes do: Fog, Motion Blur and Block Overlay's bloom. Each
 * version lists its implementation in {@code META-INF/services}; find it with {@link cc.recte.platform.Services}.
 */
public interface WorldShaders {
    /** False where the GL context cannot run GLSL programs; the passes then stay off. */
    boolean supported();

    /** True while an Iris or OptiFine shader pack replaces the world pipeline. */
    boolean shaderPackActive();
}
