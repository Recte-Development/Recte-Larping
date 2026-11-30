package cc.recte.platform;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.ServiceLoader;

/**
 * Per-version capabilities that are not part of {@link Platform}: a module declares an interface in common, and
 * each version jar names its implementation in {@code META-INF/services/<interface name>}. Lookups use the
 * interface's own class loader, which on Forge and Fabric is the one that loaded the mod.
 */
public final class Services {
    private static final Map<Class<?>, Object> FOUND = new HashMap<Class<?>, Object>();

    private Services() {
    }

    /** The single implementation this version provides; throws if it provides none. */
    public static synchronized <T> T get(Class<T> type) {
        Object cached = FOUND.get(type);
        if (cached == null) {
            Iterator<T> found = ServiceLoader.load(type, type.getClassLoader()).iterator();
            if (!found.hasNext()) {
                throw new IllegalStateException("This version has no implementation of " + type.getName());
            }
            cached = found.next();
            FOUND.put(type, cached);
        }
        return type.cast(cached);
    }
}
