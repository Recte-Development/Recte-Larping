package cc.recte.platform;

public interface Sounds {
    /**
     * Plays a sound event defined in {@code assets/recte/sounds.json}, by its name there (for example "hit.glass"),
     * not positioned in the world. Volume and pitch are vanilla's 0..1 and 0.5..2.
     */
    void play(String event, float volume, float pitch);
}
