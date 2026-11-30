package cc.recte.platform;

public interface Sounds {
    /**
     * Plays a sound event defined in {@code assets/recte/sounds.json}, by its name there (for example "hit.glass"),
     * not positioned in the world. Volume and pitch are vanilla's 0..1 and 0.5..2. On 1.8.9 the event's
     * "category" in sounds.json picks the volume slider instead of the channel, so give each event the category
     * that matches how it is played ("master" for the GUI, "player" for hits).
     */
    void play(String event, Channel channel, float volume, float pitch);

    /** The volume slider a sound follows. */
    enum Channel {
        /** Menus and the click GUI: the Interface slider on 1.21.11, Master on older versions. */
        UI,
        /** Feedback on the player's own actions, such as hit sounds. */
        PLAYERS
    }
}
