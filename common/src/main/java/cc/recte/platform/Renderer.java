package cc.recte.platform;

/**
 * Immediate 2D drawing in GUI-scaled pixels, origin top left. An instance is only valid during the call it was
 * passed to (a screen or HUD frame). Colors are ARGB; a call with alpha 0 draws nothing.
 */
public interface Renderer {
    void rect(float x, float y, float width, float height, int argb);

    /** Top color fades into bottom color. */
    void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb);

    /** Left color fades into right color. */
    void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb);

    /** Radius is clamped to half the shorter side. Edges are anti-aliased where the version allows it. */
    void roundedRect(float x, float y, float width, float height, float radius, int argb);

    /** Outline drawn inside the bounds. */
    void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int argb);

    void circle(float centerX, float centerY, float radius, int argb);

    /** Whole texture stretched over the rectangle, multiplied by the tint (0xFFFFFFFF draws it unchanged). */
    void texture(Texture texture, float x, float y, float width, float height, int tintArgb);

    /** Texture region given in normalized UVs (0..1). */
    void texture(Texture texture, float x, float y, float width, float height,
                 float u0, float v0, float u1, float v1, int tintArgb);

    /** Draws a single line of text with its top-left corner at (x, y). */
    void text(FontRole font, String text, float x, float y, int argb, boolean shadow);

    /** Restricts drawing to the rectangle, intersected with any enclosing clip. Pairs with {@link #popClip}. */
    void pushClip(float x, float y, float width, float height);

    void popClip();

    /** Saves the current translation and scale. Pairs with {@link #popTransform}. Clips are not transformed. */
    void pushTransform();

    void translate(float x, float y);

    void scale(float x, float y);

    /**
     * Rotates later drawing clockwise on screen (y points down) around the current origin, until the enclosing
     * {@link #popTransform}. Clips stay axis-aligned in GUI pixels.
     */
    void rotate(float radians);

    /** Draws an item's icon, with its count and durability bar as vanilla's hotbar shows them, in a size square. */
    default void item(ItemView item, float x, float y, float size) {
        throw new UnsupportedOperationException(getClass().getName() + " cannot draw items yet");
    }

    /**
     * Draws the local player standing in the box, its feet near the bottom, turned yaw degrees from facing the viewer,
     * as the inventory screen draws it, cosmetics included. Draws nothing while no world is loaded.
     */
    default void player(float x, float y, float width, float height, float yaw) {
        throw new UnsupportedOperationException(getClass().getName() + " cannot draw the player yet");
    }

    /** Draws a status effect's icon in a size square. */
    default void effectIcon(EffectView effect, float x, float y, float size) {
        throw new UnsupportedOperationException(getClass().getName() + " cannot draw effect icons yet");
    }

    /**
     * Replaces the rounded rectangle with a blur of what was already drawn there this frame, as frosted glass behind
     * a panel; a rectangle covering the screen with no corner radius blurs the world behind a menu. Like
     * {@link #rect}, it follows the current transform and clip. The blur radius is in GUI-scaled pixels and spans three
     * standard deviations of the Gaussian (sigma = blurRadius / 3).
     */
    default void blurBehind(float x, float y, float width, float height, float cornerRadius, float blurRadius) {
        throw new UnsupportedOperationException(getClass().getName() + " cannot blur yet");
    }

    void popTransform();
}
