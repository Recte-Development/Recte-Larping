package cc.recte.platform;

/** Text metrics in GUI-scaled pixels, matching what {@link Renderer#text} draws. */
public interface Fonts {
    float width(FontRole font, String text);

    /** Height of one line, the distance from a line's top to the next line's top. */
    float lineHeight(FontRole font);
}
