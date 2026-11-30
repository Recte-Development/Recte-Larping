package cc.recte.module.impl.sky;

/** Whether this game can draw shader skies; each version provides one through {@link cc.recte.platform.Services}. */
public interface SkySupport {
    /** Why shader skies cannot draw at the moment, for the module's status line; null when they can. */
    String unavailableReason();
}
