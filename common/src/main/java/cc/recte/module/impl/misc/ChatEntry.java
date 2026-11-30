package cc.recte.module.impl.misc;

/** Custom Chat's record of one chat message: its text before decorations, how many repeats it stands for, and when it arrived. */
public final class ChatEntry {
    private static final long UNKNOWN_TIME = -1;

    private final String text;
    private final int count;
    private final long arrivedMillis;

    public ChatEntry(String text, int count, long arrivedMillis) {
        this.text = text;
        this.count = count;
        this.arrivedMillis = arrivedMillis;
    }

    /** For a message that arrived while Custom Chat was off, so it gets no timestamp. */
    public static ChatEntry withoutTime(String text) {
        return new ChatEntry(text, 1, UNKNOWN_TIME);
    }

    public String text() {
        return text;
    }

    public int count() {
        return count;
    }

    public boolean hasArrivalTime() {
        return arrivedMillis != UNKNOWN_TIME;
    }

    /** Wall clock time in epoch milliseconds. */
    public long arrivedMillis() {
        return arrivedMillis;
    }
}
