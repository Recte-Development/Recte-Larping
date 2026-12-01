package cc.recte.gui.click;

import cc.recte.Recte;
import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.widget.GuiSounds;
import cc.recte.platform.FontRole;
import cc.recte.setting.BooleanSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * The Hats page's catalogue, as the reference has it: a preview of the player wearing the chosen hats beside a grid of
 * every hat, where a click puts a hat on or takes it off.
 */
final class HatCatalog {
    static final String HELP = "Click a hat to wear it. You can wear several at once.";
    private static final float PREVIEW_MIN = 104f;
    private static final float PREVIEW_MAX = 156f;
    /** The grid needs this much room beside the preview; narrower pages show the grid alone. */
    private static final float GRID_MIN = 236f;
    private static final float PREVIEW_HEIGHT = 184f;
    /** The reference turns the preview this far from facing the viewer, in degrees. */
    private static final float PREVIEW_YAW = -24f;
    private static final float CHIP_HEIGHT = 22f;
    private static final float CHIP_MIN_WIDTH = 112f;
    private static final float GAP = 4f;

    private final List<BooleanSetting> hats;
    private final List<Animation> worn = new ArrayList<Animation>();
    private final List<Animation> hovered = new ArrayList<Animation>();
    private float x;
    private float top;
    private float width;
    private float gridX;
    private float gridWidth;
    private int columns = 1;
    private float helpHeight;

    HatCatalog(List<BooleanSetting> hats) {
        this.hats = hats;
        for (BooleanSetting hat : hats) {
            worn.add(new Animation(hat.isOn() ? 1.0 : 0.0));
            hovered.add(new Animation(0.0));
        }
    }

    boolean owns(Object setting) {
        return hats.contains(setting);
    }

    private static float previewWidth(float width) {
        float preview = Math.max(PREVIEW_MIN, Math.min(PREVIEW_MAX, Math.round(width * 0.3f)));
        return width - preview - 10f >= GRID_MIN ? preview : 0f;
    }

    /** Lays the catalogue out at the page position and returns its height. */
    float layout(Canvas canvas, float x, float top, float width) {
        this.x = x;
        this.top = top;
        this.width = width;
        helpHeight = canvas.lineHeight(FontRole.UI_BODY) + 8f;
        float preview = previewWidth(width);
        gridX = preview > 0 ? x + preview + 10f : x;
        gridWidth = x + width - gridX;
        columns = Math.max(1, (int) ((gridWidth + GAP) / (CHIP_MIN_WIDTH + GAP)));
        int rows = (hats.size() + columns - 1) / columns;
        float grid = rows * (CHIP_HEIGHT + GAP) - GAP;
        float body = Math.max(grid, preview > 0 ? PREVIEW_HEIGHT : 0f);
        return helpHeight + body;
    }

    private float chipX(int index) {
        float chipWidth = (gridWidth - (columns - 1) * GAP) / columns;
        return gridX + (index % columns) * (chipWidth + GAP);
    }

    private float chipY(int index) {
        return top + helpHeight + (index / columns) * (CHIP_HEIGHT + GAP);
    }

    private float chipWidth() {
        return (gridWidth - (columns - 1) * GAP) / columns;
    }

    void render(Canvas canvas, float mouseX, float mouseY) {
        canvas.text(FontRole.UI_BODY, canvas.ellipsize(FontRole.UI_BODY, HELP, width - 8f), x + 4f, top,
                Theme.TEXT_SECONDARY);
        float preview = previewWidth(width);
        if (preview > 0) {
            float boxTop = top + helpHeight;
            canvas.roundedRect(x, boxTop, preview, PREVIEW_HEIGHT, Theme.RADIUS_CONTROL, Theme.RAISED);
            if (Recte.platform().player() == null) {
                String hint = "Join a world to see your hats";
                canvas.text(FontRole.UI_HELP, canvas.ellipsize(FontRole.UI_HELP, hint, preview - 12f), x + 6f,
                        boxTop + PREVIEW_HEIGHT / 2f, Theme.TEXT_MUTED);
            } else {
                canvas.player(x + 4f, boxTop + 6f, preview - 8f, PREVIEW_HEIGHT - 12f, PREVIEW_YAW);
            }
        }
        float chipWidth = chipWidth();
        for (int i = 0; i < hats.size(); i++) {
            BooleanSetting hat = hats.get(i);
            float chipX = chipX(i);
            float chipY = chipY(i);
            boolean over = mouseX >= chipX && mouseX < chipX + chipWidth && mouseY >= chipY
                    && mouseY < chipY + CHIP_HEIGHT;
            double on = worn.get(i).animateTo(hat.isOn() ? 1.0 : 0.0, Theme.SWITCH_MS);
            double hover = hovered.get(i).animateTo(over ? 1.0 : 0.0, Theme.HOVER_MS);
            int accent = Theme.accentAt(chipX);
            int fill = Colors.lerp(Colors.lerp(Theme.CARD, Theme.CARD_HOVER, hover), Colors.withAlpha(accent, 0.28), on);
            canvas.roundedRect(chipX, chipY, chipWidth, CHIP_HEIGHT, CHIP_HEIGHT / 2f, fill);
            canvas.roundedOutline(chipX, chipY, chipWidth, CHIP_HEIGHT, CHIP_HEIGHT / 2f, 1f,
                    Colors.lerp(Theme.BORDER, accent, on));
            float textY = chipY + (CHIP_HEIGHT - canvas.lineHeight(FontRole.UI_BODY)) / 2f;
            canvas.text(FontRole.UI_BODY, canvas.ellipsize(FontRole.UI_BODY, hat.displayName(), chipWidth - 20f),
                    chipX + 10f, textY, Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, Math.max(on, hover)));
        }
    }

    boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button != 0) {
            return false;
        }
        float chipWidth = chipWidth();
        for (int i = 0; i < hats.size(); i++) {
            float chipX = chipX(i);
            float chipY = chipY(i);
            if (mouseX >= chipX && mouseX < chipX + chipWidth && mouseY >= chipY && mouseY < chipY + CHIP_HEIGHT) {
                BooleanSetting hat = hats.get(i);
                hat.set(!hat.isOn());
                GuiSounds.play(hat.isOn() ? GuiSounds.Sound.ON : GuiSounds.Sound.OFF);
                return true;
            }
        }
        return false;
    }
}
