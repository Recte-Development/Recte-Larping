package cc.recte.module.impl.sky;

/** The tests' version of {@link SkySupport}: shader skies are available unless a test sets a reason. */
public final class StubSkySupport implements SkySupport {
    public static String reason;

    @Override
    public String unavailableReason() {
        return reason;
    }
}
