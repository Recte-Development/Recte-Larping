package cc.recte.module.impl.cosmetic;

/**
 * How untextured cosmetic geometry meets the scene. Every mode tests depth and draws both faces, unlit and full
 * bright; only solid geometry writes depth.
 */
public enum CosmeticBlend {
    SOLID,
    /** Blended over what is behind it by its alpha. */
    TRANSLUCENT,
    /** Adds its color weighted by its alpha, for light. */
    ADDITIVE
}
