package cc.recte.module.impl.overlay;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** How visible each row of a list is, 0 to 1 by key: wanted rows fade in, the rest fade out and are dropped. */
final class RowFades<K> {
    /** Rows fainter than this are not drawn, and dropped once unwanted. */
    static final float HIDDEN = 0.05f;
    /** Each frame at 60 fps closes this share of the distance to a row's target. */
    private static final double FADE_PER_FRAME = 0.15;

    private final Map<K, Float> alphas = new HashMap<K, Float>();
    private long lastNanos;

    /** Moves every row toward its target at a rate independent of the frame rate; instantly in the editor. */
    void advance(Collection<K> wanted, long nanos, boolean instant) {
        double seconds = lastNanos == 0 ? 1 / 60.0 : (nanos - lastNanos) / 1e9;
        lastNanos = nanos;
        double step = instant ? 1 : 1 - Math.pow(1 - FADE_PER_FRAME, Math.max(0, Math.min(0.25, seconds)) * 60);
        Set<K> keep = new HashSet<K>(wanted);
        for (Iterator<Map.Entry<K, Float>> it = alphas.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<K, Float> row = it.next();
            if (keep.contains(row.getKey())) {
                continue;
            }
            float fading = (float) (row.getValue() * (1 - step));
            if (fading < HIDDEN) {
                it.remove();
            } else {
                row.setValue(fading);
            }
        }
        for (K key : keep) {
            Float current = alphas.get(key);
            float from = current == null ? 0 : current;
            alphas.put(key, (float) (from + (1 - from) * step));
        }
    }

    float alpha(K key) {
        Float alpha = alphas.get(key);
        return alpha == null ? 0 : alpha;
    }

    /** Keys with a row still showing, wanted or fading out. */
    Set<K> keys() {
        return alphas.keySet();
    }

    void reset() {
        alphas.clear();
        lastNanos = 0;
    }
}
