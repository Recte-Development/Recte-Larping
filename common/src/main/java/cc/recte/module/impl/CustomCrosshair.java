package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.overlay.Accent;
import cc.recte.module.impl.overlay.CrosshairEditorScreen;
import cc.recte.module.impl.overlay.CrosshairImage;
import cc.recte.module.impl.overlay.CrosshairMask;
import cc.recte.module.impl.overlay.CrosshairRotation;
import cc.recte.module.impl.overlay.CrosshairShape;
import cc.recte.module.impl.overlay.CrosshairStyle;
import cc.recte.module.impl.overlay.DrawingGrid;
import cc.recte.module.impl.overlay.VanillaCrosshair;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.platform.Textures;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.TextSetting;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Draws a vector shape, a drawing or an imported picture in place of vanilla's crosshair. */
public final class CustomCrosshair extends Module {
    public static final String NAME = "CustomCrosshair";
    private static final Logger LOGGER = LogManager.getLogger(CustomCrosshair.class);

    private final ActionSetting editDrawing = add(new ActionSetting("Edit drawing",
            "Draw the crosshair cell by cell", this::openEditor));
    private final ActionSetting clearDrawing = add(new ActionSetting("Clear drawing",
            "Erase every cell of the drawing", this::clearDrawing));
    private final ModeSetting style = add(new ModeSetting("Style", "Crosshair geometry",
            CrosshairStyle.STAR_OF_DAVID.label(), CrosshairStyle.labels())
            .aliasOption("6-7", CrosshairStyle.SIXTY_SEVEN.label())
            .aliasOption("Custom Image", CrosshairStyle.IMAGE.label()));
    private final TextSetting drawing = add(new TextSetting("Drawing", "Cells of the drawn crosshair",
            DrawingGrid.DEFAULT_CROSSHAIR.toHex(), DrawingGrid.HEX_LENGTH));
    private final NumberSetting size = add(new NumberSetting("Size", "Shape radius; half the image width", 7, 2, 24, 1));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", "Line width", 1, 1, 5, 1));
    private final BooleanSetting themeColor = add(new BooleanSetting("Theme Color",
            "Follow the interface accent color", true));
    private final ColorSetting color = add(new ColorSetting("Color", "Crosshair color and opacity", 0xFF009BFF));
    private final BooleanSetting outline = add(new BooleanSetting("Outline",
            "Thin dark contour for bright and dark scenery", false));
    private final BooleanSetting spin = add(new BooleanSetting("Spin", "Continuously rotate the crosshair", true));
    private final NumberSetting spinSpeed = add(new NumberSetting("Spin Speed", "Degrees per second",
            180, 30, 720, 15));
    private final BooleanSetting clickSpin = add(new BooleanSetting("Click Spin",
            "Turn a quarter on each left click", false));
    private final NumberSetting clickSpinTime = add(new NumberSetting("Click Spin Time",
            "Milliseconds per quarter turn", 350, 100, 1000, 25));
    private final CrosshairRotation rotation = new CrosshairRotation();
    private final CrosshairMask liveMask = new CrosshairMask();
    private final CrosshairMask previewMask = new CrosshairMask();
    private final CrosshairImage.Slot liveImage = new CrosshairImage.Slot();
    private final CrosshairImage.Slot previewImage = new CrosshairImage.Slot();
    /** Read from the config folder on first use. */
    private CrosshairImage image;
    /** Where the masks and pictures were uploaded; null until the first draw. */
    private Textures textures;
    private String parsedDrawingHex;
    private DrawingGrid parsedDrawing = DrawingGrid.DEFAULT_CROSSHAIR;
    private int seenCrosshairReports;

    public CustomCrosshair() {
        super(NAME, "Change how your crosshair looks", Category.VISUALS);
        editDrawing.visibleWhen(this::isDrawing);
        clearDrawing.visibleWhen(this::isDrawing);
        drawing.visibleWhen(() -> false);
        thickness.visibleWhen(() -> style().hasLineWidth());
        color.visibleWhen(() -> !themeColor.isOn());
        outline.visibleWhen(() -> style() != CrosshairStyle.IMAGE);
        spinSpeed.visibleWhen(spin::isOn);
        clickSpinTime.visibleWhen(clickSpin::isOn);
        clickSpin.onChange(rotation::resetTurn);
        style.onChange(() -> {
            if (image != null && style() == CrosshairStyle.IMAGE) {
                image.reload();
            }
        });
    }

    private CrosshairStyle style() {
        return CrosshairStyle.byLabel(style.get());
    }

    private boolean isDrawing() {
        return style() == CrosshairStyle.DRAW_YOUR_OWN;
    }

    @Override
    protected void onEnable() {
        rotation.reset();
    }

    @Override
    protected void onDisable() {
        rotation.reset();
        if (textures != null) {
            liveMask.release(textures);
            previewMask.release(textures);
            liveImage.release(textures);
            previewImage.release(textures);
        }
        image = null;
    }

    @Override
    public String status() {
        if (style() != CrosshairStyle.IMAGE || image().picture() != null) {
            return "";
        }
        return image().problem();
    }

    @Override
    public void onMouseButton(int button, boolean pressed) {
        if (pressed && button == 0 && clickSpin.isOn()) {
            rotation.queueTurn(System.nanoTime(), clickSpinTime.get() / 1000);
        }
    }

    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        int reports = VanillaCrosshair.reports();
        boolean crosshairShown = reports != seenCrosshairReports;
        seenCrosshairReports = reports;
        if (crosshairShown) {
            draw(renderer, VanillaCrosshair.centerX(), VanillaCrosshair.centerY(), 1f, false);
        }
    }

    /** The crosshair centered on a GUI point at a scale, as the drawing editor shows it beside the grid. */
    public void drawPreview(Renderer renderer, float centerX, float centerY, float scale) {
        draw(renderer, centerX, centerY, scale, true);
    }

    /** GUI pixels from the center to past the crosshair's edge at the current settings. */
    public int extent() {
        CrosshairImage.Picture picture = style() == CrosshairStyle.IMAGE ? image().picture() : null;
        if (picture != null) {
            return CrosshairImage.radius(picture, size.intValue(), spin.isOn() || clickSpin.isOn());
        }
        return CrosshairShape.extent(shapeStyle(), size.intValue(), thickness.intValue(), outline.isOn());
    }

    /** The color the crosshair is drawn in, fully opaque. */
    public int opaqueColor() {
        return rawColor() | 0xFF000000;
    }

    public DrawingGrid drawing() {
        String hex = drawing.get();
        if (!hex.equals(parsedDrawingHex)) {
            parsedDrawingHex = hex;
            try {
                parsedDrawing = DrawingGrid.fromHex(hex);
            } catch (IllegalArgumentException e) {
                parsedDrawing = DrawingGrid.DEFAULT_CROSSHAIR;
                LOGGER.warn("Saved crosshair drawing is unreadable ({}); showing the default until it is edited",
                        e.getMessage());
            }
        }
        return parsedDrawing;
    }

    public void setCell(int column, int row, boolean set) {
        DrawingGrid current = drawing();
        DrawingGrid changed = current.withCell(column, row, set);
        if (changed != current) {
            drawing.set(changed.toHex());
        }
    }

    public void clearDrawing() {
        drawing.set(DrawingGrid.EMPTY.toHex());
    }

    private void openEditor() {
        Recte.platform().screens().open(new CrosshairEditorScreen(this));
    }

    private CrosshairImage image() {
        if (image == null) {
            image = new CrosshairImage(Recte.platform().configDir());
        }
        return image;
    }

    private int rawColor() {
        return themeColor.isOn() ? Accent.PRIMARY : color.argb();
    }

    /** The outline style drawn; the image style falls back to Star of David while its picture is missing. */
    private CrosshairStyle shapeStyle() {
        CrosshairStyle current = style();
        return current == CrosshairStyle.IMAGE ? CrosshairStyle.STAR_OF_DAVID : current;
    }

    private void draw(Renderer renderer, float centerX, float centerY, float scale, boolean preview) {
        Platform platform = Recte.platform();
        textures = platform.textures();
        float guiScale = platform.guiScale();
        long now = System.nanoTime();
        double angle = rotation.spin(spin.isOn(), spinSpeed.get(), now)
                + rotation.turnAngle(clickSpin.isOn(), clickSpinTime.get() / 1000, now);
        int argb = rawColor();
        CrosshairImage.Picture picture = style() == CrosshairStyle.IMAGE ? image().picture() : null;
        // Unscaled, the mask gets the absolute center, so it can snap to the screen's pixel grid.
        boolean scaled = scale != 1f;
        float x = centerX;
        float y = centerY;
        if (scaled) {
            renderer.pushTransform();
            renderer.translate(centerX, centerY);
            renderer.scale(scale, scale);
            x = 0f;
            y = 0f;
        }
        if (picture != null) {
            (preview ? previewImage : liveImage).draw(renderer, textures, picture, x, y, size.intValue(),
                    scale * guiScale, angle, argb);
        } else {
            CrosshairShape.Geometry geometry = new CrosshairShape.Geometry(shapeStyle(), size.intValue(),
                    thickness.intValue(), outline.isOn(), CrosshairShape.clampScale(scale * guiScale), drawing());
            (preview ? previewMask : liveMask).draw(renderer, textures, geometry, x, y, angle, argb, guiScale);
        }
        if (scaled) {
            renderer.popTransform();
        }
    }
}
