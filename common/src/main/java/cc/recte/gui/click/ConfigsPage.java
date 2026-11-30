package cc.recte.gui.click;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.profile.Profiles;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.widget.Button;
import cc.recte.gui.widget.ScrollContainer;
import cc.recte.gui.widget.TextField;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The reference's "My Configs" page: a card per profile with Load, Update or Delete on it, a details dialog with
 * the other actions, and Save as new config and Reset modules above the grid. Every change goes through a dialog
 * over the page, and its outcome shows in the help line until the next action.
 */
final class ConfigsPage implements Page {
    private static final Logger LOGGER = LogManager.getLogger(ConfigsPage.class);
    private static final float CARD_HEIGHT = 48f;
    private static final float CARD_PITCH = 56f;
    private static final float GAP = 8f;
    private static final float TOOLBAR_HEIGHT = 24f;
    private static final int NAME_LENGTH = 32;

    private final Profiles profiles;
    private final Input input;
    private final Fonts fonts;
    private final TextField search;
    private final ScrollContainer list = new ScrollContainer(Theme.SCROLL_STEP);
    private final List<Button> toolbar = new ArrayList<Button>();
    private final List<Card> cards = new ArrayList<Card>();
    private List<String> names = Collections.emptyList();
    private Dialog dialog;
    private String status = "";
    private boolean statusIsError;

    ConfigsPage(Profiles profiles, Input input, Fonts fonts) {
        this.profiles = profiles;
        this.input = input;
        this.fonts = fonts;
        search = new TextField(input, fonts, "Search configs...", true, 80);
        search.setOnChange(query -> showCards());
        toolbar.add(new Button("Save as new config", "Saves your current settings as a new config",
                Button.Kind.ACCENT, this::askSaveAsNew));
        toolbar.add(new Button("Reset modules",
                "Puts every module back to its default settings and keybind, and turns it off", this::askReset));
    }

    @Override
    public void enter() {
        refresh();
    }

    /** Reads the folder again, as the page does whenever it opens or changes it. */
    private void refresh() {
        try {
            names = profiles.names();
        } catch (IOException e) {
            names = Collections.emptyList();
            report("Could not read the profiles folder: " + e.getMessage(), true);
            LOGGER.warn("Could not list the config profiles", e);
        }
        showCards();
    }

    private void showCards() {
        String query = search.text().trim().toLowerCase(Locale.ROOT);
        cards.clear();
        for (String name : names) {
            if (name.toLowerCase(Locale.ROOT).contains(query)) {
                cards.add(new Card(name));
            }
        }
    }

    private void report(String message, boolean error) {
        status = message;
        statusIsError = error;
    }

    @Override
    public void render(Canvas canvas, float left, float top, float right, float bottom, float mouseX, float mouseY) {
        float width = right - left;
        float hoverX = dialog != null ? -1f : mouseX;
        float hoverY = dialog != null ? -1f : mouseY;
        canvas.text(FontRole.UI_TITLE, "Configs", left, top + 3f, Theme.TEXT);
        float searchX = left + Math.min(68f, width - 60f);
        search.setBounds(searchX, top, Math.max(40f, Math.min(180f, right - searchX)), 20f);
        search.render(canvas, hoverX, hoverY);

        float toolX = left;
        for (Button pill : toolbar) {
            float pillWidth = canvas.width(FontRole.UI_MEDIUM, pill.label()) + 16f;
            pill.setBounds(toolX, top + 27f, pillWidth, TOOLBAR_HEIGHT);
            pill.render(canvas, hoverX, hoverY);
            toolX += pillWidth + 6f;
        }

        float gridTop = top + 27f + TOOLBAR_HEIGHT + GAP;
        int columns = Math.max(1, Math.min(3, (int) ((width + GAP) / 200f)));
        float cardWidth = (width - GAP * (columns - 1)) / columns;
        int rows = (cards.size() + columns - 1) / columns;
        list.setBounds(left - 4f, gridTop - 4f, width + 8f, bottom - gridTop + 4f);
        list.setContentHeight(rows * CARD_PITCH + 8f);
        float offset = list.offset();
        list.beginClip(canvas);
        boolean inList = list.contains(hoverX, hoverY);
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            card.setBounds(left + i % columns * (cardWidth + GAP), gridTop + i / columns * CARD_PITCH - offset,
                    cardWidth, CARD_HEIGHT);
            card.render(canvas, inList ? hoverX : -1f, inList ? hoverY : -1f);
        }
        if (cards.isEmpty()) {
            canvas.text(FontRole.UI_MEDIUM, "No configs found", left + 8f, gridTop + 8f, Theme.TEXT_SECONDARY);
        }
        list.endClip(canvas, right - 3f);

        if (dialog != null) {
            dialog.render(canvas, left, top, right, bottom, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (dialog != null) {
            Dialog current = dialog;
            current.mouseClicked(mouseX, mouseY, button);
            if (current.isClosed() && dialog == current) {
                dialog = null;
            }
            return true;
        }
        if (search.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        for (Button pill : toolbar) {
            if (pill.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }
        if (list.contains(mouseX, mouseY)) {
            for (Card card : cards) {
                if (card.mouseClicked(mouseX, mouseY, button)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        search.mouseReleased(mouseX, mouseY, button);
        if (dialog != null && dialog.field != null) {
            dialog.field.mouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        return dialog == null && list.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean keyPressed(int key) {
        if (dialog != null) {
            if (key == Keys.ESCAPE) {
                dialog = null;
            } else if (dialog.field != null && (key == Keys.ENTER || key == Keys.KP_ENTER)) {
                dialog.confirm();
            } else if (dialog.field != null) {
                dialog.field.keyPressed(key);
            }
            return true;
        }
        if (search.isFocused()) {
            if (key == Keys.ESCAPE) {
                search.blur();
            } else {
                search.keyPressed(key);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(char character) {
        if (dialog != null) {
            return dialog.field == null || dialog.field.charTyped(character);
        }
        if (!search.isFocused() && character > ' ' && character != 127) {
            search.focus();
        }
        return search.charTyped(character);
    }

    @Override
    public boolean capturesKeyboard() {
        return dialog != null || search.isFocused();
    }

    @Override
    public String help(float mouseX, float mouseY) {
        if (dialog == null) {
            for (Button pill : toolbar) {
                if (pill.contains(mouseX, mouseY)) {
                    return pill.help();
                }
            }
        }
        return status;
    }

    @Override
    public boolean helpIsError() {
        return statusIsError && !status.isEmpty();
    }

    @Override
    public void leave() {
        dialog = null;
        search.blur();
        report("", false);
    }

    /** Runs a profile action and reports how it went; name problems keep a name dialog open to fix the name. */
    private void attempt(String failure, ProfileAction action) {
        try {
            String done = action.run();
            dialog = null;
            report(done, false);
        } catch (IllegalArgumentException e) {
            if (dialog == null || dialog.field == null) {
                dialog = null;
            }
            report(e.getMessage(), true);
        } catch (IOException e) {
            dialog = null;
            report(failure + ": " + e.getMessage(), true);
            LOGGER.warn(failure, e);
        }
        refresh();
    }

    private interface ProfileAction {
        /** Returns the message to show on success. */
        String run() throws IOException;
    }

    private void askLoad(String name) {
        dialog = Dialog.confirm("Load \"" + name + "\"?", "Your live settings are replaced with this config.", "Load",
                Button.Kind.ACCENT, typed -> attempt("Load failed. Existing profile retained", () -> {
                    profiles.load(name);
                    return "Loaded " + name;
                }));
    }

    private void askUpdate(String name) {
        dialog = Dialog.confirm("Save changes to \"" + name + "\"?",
                "The saved config is replaced with your current settings.", "Save", Button.Kind.ACCENT,
                typed -> attempt("Save failed", () -> {
                    profiles.save(name);
                    return "Saved " + name;
                }));
    }

    private void askSaveAsNew() {
        dialog = Dialog.named(input, fonts, "Save as new config", "Saves your current settings. Nothing is loaded.",
                "", "Save", typed -> attempt("Save failed", () -> {
                    profiles.saveAs(typed);
                    return "Saved " + typed;
                }));
    }

    private void askDuplicate(String name) {
        dialog = Dialog.named(input, fonts, "Duplicate \"" + name + "\"", "Name the copy.",
                cut(name + " copy"), "Save", typed -> attempt("Duplicate failed", () -> {
                    profiles.duplicate(name, typed);
                    return "Saved " + typed;
                }));
    }

    private void askRename(String name) {
        dialog = Dialog.named(input, fonts, "Rename \"" + name + "\"", "", name, "Rename",
                typed -> attempt("Rename failed", () -> {
                    profiles.rename(name, typed);
                    return "Renamed to " + typed;
                }));
    }

    private void askDelete(String name) {
        dialog = Dialog.confirm("Delete \"" + name + "\"?",
                "The saved file is removed from this computer. This cannot be undone.", "Delete", Button.Kind.DANGER,
                typed -> attempt("Delete failed", () -> {
                    profiles.delete(name);
                    return "Deleted " + name;
                }));
    }

    private void askReset() {
        dialog = Dialog.confirm("Reset every module?",
                "Every module goes back to its default settings and keybind, and turns off. Saved configs keep theirs.",
                "Reset", Button.Kind.DANGER, typed -> attempt("Reset failed", () -> {
                    profiles.resetModules();
                    return "Every module is back to its defaults";
                }));
    }

    private void showDetails(String name) {
        boolean active = name.equals(profiles.active());
        Dialog details = Dialog.options(name, active ? "Active config" : "Saved config");
        if (profiles.isSaved(name)) {
            details.option("Load", "Replace your live settings with this config", () -> askLoad(name));
        }
        details.option("Save changes", "Overwrite it with your current settings", () -> askUpdate(name));
        details.option("Duplicate", "Save a copy under a new name", () -> askDuplicate(name));
        details.option("Rename", "Change its name", () -> askRename(name));
        if (!active) {
            details.option("Delete", "Remove it from this computer", () -> askDelete(name));
        }
        dialog = details;
    }

    private static String cut(String name) {
        return name.length() > NAME_LENGTH ? name.substring(0, NAME_LENGTH) : name;
    }

    /** A profile: its name, Active or Saved, and Load and Delete, or Update on the active one. */
    private final class Card {
        final String name;
        final boolean active;
        final List<Button> pills = new ArrayList<Button>();
        final Animation hover = new Animation(0.0);
        float x;
        float y;
        float width;
        float height;

        Card(String name) {
            this.name = name;
            active = name.equals(profiles.active());
            if (active) {
                pills.add(new Button("Update", "", Button.Kind.ACCENT, () -> askUpdate(name)));
            } else {
                pills.add(new Button("Load", "", Button.Kind.ACCENT, () -> askLoad(name)));
                pills.add(new Button("Delete", "", Button.Kind.DANGER, () -> askDelete(name)));
            }
        }

        void setBounds(float cardX, float cardY, float cardWidth, float cardHeight) {
            x = cardX;
            y = cardY;
            width = cardWidth;
            height = cardHeight;
            float pillX = x + width - 6f;
            for (int i = pills.size() - 1; i >= 0; i--) {
                float pillWidth = pills.get(i).label().equals("Delete") ? 36f : 46f;
                pillX -= pillWidth;
                pills.get(i).setBounds(pillX, y + 31f, pillWidth, 14f);
                pillX -= 4f;
            }
        }

        boolean contains(float pointX, float pointY) {
            return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
        }

        void render(Canvas canvas, float mouseX, float mouseY) {
            double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
            canvas.roundedRect(x, y, width, height, 10f, Colors.lerp(Theme.CARD, Theme.CARD_HOVER, hovered));
            canvas.roundedOutline(x, y, width, height, 10f, 1f, Colors.withAlpha(Theme.BORDER, 0.55 + 0.25 * hovered));
            canvas.text(FontRole.UI_MODULE, canvas.ellipsize(FontRole.UI_MODULE, name, width - 20f), x + 10f, y + 6f,
                    Theme.TEXT);
            canvas.text(FontRole.UI_HELP, active ? "Active" : "Saved", x + 10f, y + 19f,
                    active ? Theme.accent() : Theme.TEXT_SECONDARY);
            for (Button pill : pills) {
                pill.render(canvas, mouseX, mouseY);
            }
        }

        boolean mouseClicked(float mouseX, float mouseY, int button) {
            if (button != 0 || !contains(mouseX, mouseY)) {
                return false;
            }
            for (Button pill : pills) {
                if (pill.mouseClicked(mouseX, mouseY, button)) {
                    return true;
                }
            }
            showDetails(name);
            return true;
        }
    }
}
