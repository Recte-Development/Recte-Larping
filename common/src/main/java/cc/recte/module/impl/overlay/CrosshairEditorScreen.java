package cc.recte.module.impl.overlay;

import cc.recte.Recte;
import cc.recte.gui.UiScreen;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.gui.widget.Button;
import cc.recte.module.impl.CustomCrosshair;
import cc.recte.platform.FontRole;
import cc.recte.platform.Renderer;
import cc.recte.theme.Theme;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The Draw Your Own editor: the 15 by 15 grid beside live previews on a dark and a light backdrop. Left click
 * toggles a cell and drags in that mode, right click erases; Escape returns to the click GUI.
 */
public final class CrosshairEditorScreen extends UiScreen {
    private static final Logger LOGGER = LogManager.getLogger(CrosshairEditorScreen.class);
    private static final float CARD_WIDTH = 330;
    private static final float PADDING = 12;
    private static final float TITLE_HEIGHT = 26;
    private static final float BUTTON_HEIGHT = 20;
    private static final float GAP = 4;
    private static final float PREVIEW_WIDTH = 96;
    private static final int PANEL = 0xFF1B2026;
    private static final int CELL = 0xFF262C33;
    private static final int AXIS_CELL = 0xFF2C333B;
    private static final int CENTER_CELL = 0xFF3A434D;
    private static final int HOVER = 0xC0FFFFFF;
    private static final int HELP = 0xFF9AA1A9;
    private static final int LIGHT_PANEL = 0xFFD5D7DA;
    private static final int DARK_LABEL = 0xFFBBC1C8;
    private static final int LIGHT_LABEL = 0xFF424850;

    private final CustomCrosshair crosshair;
    private final Button clear;
    private final Button done;
    // The last frame's layout, for input between frames: the card in GUI pixels, the grid in card units.
    private float scale = 1f;
    private float cardLeft;
    private float cardTop;
    private float gridLeft;
    private float gridTop;
    private float cellSize;
    private boolean dragging;
    private boolean painting;
    private int lastColumn;
    private int lastRow;

    public CrosshairEditorScreen(CustomCrosshair crosshair) {
        this.crosshair = crosshair;
        clear = new Button("Clear drawing", "Erases every cell", crosshair::clearDrawing);
        done = new Button("Done", "Back to the click GUI", () -> Recte.platform().screens().close());
    }

    /** Cell size in card units for an editor this wide: the grid fills it, between 3 and 10 units a cell. */
    static int cellSize(float editorWidth) {
        return Math.max(3, Math.min(10, (int) ((editorWidth - 2 * GAP - 4) / DrawingGrid.SIZE)));
    }

    @Override
    public void render(Renderer renderer, float mouseX, float mouseY, float partialTicks) {
        Canvas canvas = new Canvas(renderer, Recte.platform().fonts());
        float editorWidth = CARD_WIDTH - 2 * PADDING - PREVIEW_WIDTH - GAP;
        int cell = cellSize(editorWidth);
        float editorHeight = 12 + DrawingGrid.SIZE * cell + 14;
        float cardHeight = TITLE_HEIGHT + editorHeight + GAP + BUTTON_HEIGHT + 2 * PADDING;
        scale = Math.min(1f, Math.min((width - 16) / CARD_WIDTH, (height - 16) / cardHeight));
        cardLeft = (width - CARD_WIDTH * scale) / 2;
        cardTop = (height - cardHeight * scale) / 2;
        float localMouseX = localX(mouseX);
        float localMouseY = localY(mouseY);

        canvas.rect(0, 0, width, height, 0x80000000);
        canvas.pushTransform();
        canvas.translate(cardLeft, cardTop);
        canvas.scale(scale, scale);
        Shapes.panel(canvas, 0, 0, CARD_WIDTH, cardHeight);
        canvas.text(FontRole.UI_TITLE, "Draw Your Own", PADDING, PADDING, Theme.TEXT);

        float editorX = PADDING;
        float editorY = PADDING + TITLE_HEIGHT;
        cellSize = cell;
        gridLeft = editorX + (editorWidth - DrawingGrid.SIZE * cell) / 2;
        gridTop = editorY + 6;
        if (dragging) {
            paintTo(column(localMouseX), row(localMouseY));
        }
        drawGrid(canvas, editorX, editorY, editorWidth, editorHeight, localMouseX, localMouseY);

        float previewX = editorX + editorWidth + GAP;
        float previewHeight = (editorHeight - GAP) / 2;
        drawPreview(canvas, previewX, editorY, PREVIEW_WIDTH, previewHeight, true);
        drawPreview(canvas, previewX, editorY + previewHeight + GAP, PREVIEW_WIDTH, editorHeight - previewHeight - GAP,
                false);

        float buttonY = editorY + editorHeight + GAP + PADDING / 2;
        float buttonWidth = (CARD_WIDTH - 2 * PADDING - GAP) / 2;
        clear.setBounds(PADDING, buttonY, buttonWidth, BUTTON_HEIGHT);
        done.setBounds(PADDING + buttonWidth + GAP, buttonY, buttonWidth, BUTTON_HEIGHT);
        clear.render(canvas, localMouseX, localMouseY);
        done.render(canvas, localMouseX, localMouseY);
        canvas.popTransform();
    }

    private void drawGrid(Canvas canvas, float x, float y, float width, float height, float mouseX, float mouseY) {
        canvas.roundedRect(x, y, width, height, 5, PANEL);
        DrawingGrid drawing = crosshair.drawing();
        int color = crosshair.opaqueColor();
        // Cells of 5 units or more keep a 1-unit gap, so the grid lines stay visible.
        float gap = cellSize >= 5 ? 1 : 0;
        for (int row = 0; row < DrawingGrid.SIZE; row++) {
            for (int column = 0; column < DrawingGrid.SIZE; column++) {
                float cellX = gridLeft + column * cellSize;
                float cellY = gridTop + row * cellSize;
                if (drawing.isSet(column, row)) {
                    canvas.rect(cellX, cellY, cellSize, cellSize, color);
                } else {
                    boolean center = column == DrawingGrid.CENTER && row == DrawingGrid.CENTER;
                    boolean axis = column == DrawingGrid.CENTER || row == DrawingGrid.CENTER;
                    canvas.rect(cellX, cellY, cellSize - gap, cellSize - gap,
                            center ? CENTER_CELL : axis ? AXIS_CELL : CELL);
                }
            }
        }
        int hoveredColumn = column(mouseX);
        int hoveredRow = row(mouseY);
        if (inGrid(hoveredColumn, hoveredRow)) {
            canvas.roundedOutline(gridLeft + hoveredColumn * cellSize - 1, gridTop + hoveredRow * cellSize - 1,
                    cellSize + 1, cellSize + 1, 0, 1, HOVER);
        }
        String help = canvas.ellipsize(FontRole.UI_HELP, "Left click draws, right click erases", width - 12);
        canvas.text(FontRole.UI_HELP, help, x + 6, gridTop + DrawingGrid.SIZE * cellSize + 4, HELP);
    }

    private void drawPreview(Canvas canvas, float x, float y, float width, float height, boolean dark) {
        canvas.roundedRect(x, y, width, height, 5, dark ? PANEL : LIGHT_PANEL);
        canvas.text(FontRole.UI_BODY, dark ? "Dark" : "Light", x + 7, y + 6, dark ? DARK_LABEL : LIGHT_LABEL);
        float room = Math.min((width - 8) / 2, height / 2 - 15);
        float previewScale = Math.min(1f, Math.max(1f, room) / crosshair.extent());
        crosshair.drawPreview(canvas, x + width / 2, y + height / 2 + 7, previewScale);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        float x = localX(mouseX);
        float y = localY(mouseY);
        if (clear.mouseClicked(x, y, button) || done.mouseClicked(x, y, button)) {
            return true;
        }
        int column = column(x);
        int row = row(y);
        if (button > 1 || !inGrid(column, row)) {
            return false;
        }
        painting = button == 0 && !crosshair.drawing().isSet(column, row);
        dragging = true;
        lastColumn = column;
        lastRow = row;
        crosshair.setCell(column, row, painting);
        return true;
    }

    @Override
    public boolean mouseReleased(float mouseX, float mouseY, int button) {
        if (!dragging) {
            return false;
        }
        dragging = false;
        LOGGER.info("Crosshair drawing edited: {} cells filled", crosshair.drawing().cellCount());
        return true;
    }

    /** Paints every cell on the line from the last painted cell, so fast drags leave no gaps. */
    private void paintTo(int column, int row) {
        int columns = column - lastColumn;
        int rows = row - lastRow;
        int steps = Math.max(Math.abs(columns), Math.abs(rows));
        for (int step = 1; step <= steps; step++) {
            int stepColumn = lastColumn + (int) Math.round((double) columns * step / steps);
            int stepRow = lastRow + (int) Math.round((double) rows * step / steps);
            if (inGrid(stepColumn, stepRow)) {
                crosshair.setCell(stepColumn, stepRow, painting);
            }
        }
        lastColumn = column;
        lastRow = row;
    }

    private float localX(float mouseX) {
        return (mouseX - cardLeft) / scale;
    }

    private float localY(float mouseY) {
        return (mouseY - cardTop) / scale;
    }

    private int column(float x) {
        return (int) Math.floor((x - gridLeft) / cellSize);
    }

    private int row(float y) {
        return (int) Math.floor((y - gridTop) / cellSize);
    }

    private static boolean inGrid(int column, int row) {
        return column >= 0 && row >= 0 && column < DrawingGrid.SIZE && row < DrawingGrid.SIZE;
    }
}
