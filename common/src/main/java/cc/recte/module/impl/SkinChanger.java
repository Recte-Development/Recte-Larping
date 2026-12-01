package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.MojangSkins;
import cc.recte.module.impl.cosmetic.SkinFiles;
import cc.recte.module.impl.cosmetic.SkinTextures;
import cc.recte.platform.Services;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.TextSetting;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Replaces the local player's skin and arm model, on this client only, with a PNG from {@code config/recte/skins},
 * Minecraft's default skin or another player's current skin. It acts only in a world: joining one reads the folder
 * and loads the skin again, leaving it frees the texture. Files and downloads are read on a worker thread and
 * everything else runs on the client thread; versions draw the result through {@link #body} and {@link #slimArms}.
 */
public final class SkinChanger extends Module {
    static final long DEBOUNCE_NANOS = TimeUnit.MILLISECONDS.toNanos(600);
    static final long RETRY_NANOS = TimeUnit.SECONDS.toNanos(30);
    private static final String NONE = "None";
    private static final String DEFAULT = "Default";
    private static final String AUTO = "Auto";
    private static final String SLIM = "Slim";
    private static final Logger LOGGER = LogManager.getLogger(SkinChanger.class);
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Recte-SkinChanger");
        thread.setDaemon(true);
        return thread;
    });

    private final ModeSetting skin = add(new ModeSetting("Skin", "Choose a PNG from the skins folder", NONE, NONE,
            DEFAULT));
    private final ModeSetting model = add(new ModeSetting("Model", "Auto uses the copied player's arm type", AUTO,
            AUTO, "Wide", SLIM));
    private final TextSetting copyPlayer = add(new TextSetting("Copy Player",
            "Minecraft username; leave empty to use the selected skin", "", 128));
    private final Path folder;
    private final Supplier<SkinTextures<?>> textures;
    private final BooleanSupplier inWorld;
    private final MojangSkins mojang;
    private final Executor worker;
    private final LongSupplier clock;
    // Client thread only, like everything below; the worker gets copies of what it needs.
    private String status = "Select a skin or enter a username";
    private boolean active;
    /** Numbers the loads; a load whose number is no longer current drops its result. */
    private long generation;
    private boolean loading;
    private boolean reloadPending;
    private String acceptedCopyPlayer = "";
    private long usernameChangedAt;
    private long retryAfter;
    private String appliedUsername = "";
    private String appliedSkin = "";
    /** Whether the shown texture is a copied skin with slim arms. */
    private boolean slim;

    public SkinChanger() {
        this(Recte.platform().configDir().resolve("skins"), () -> Services.get(SkinTextures.class),
                () -> Recte.platform().screens().isInWorld(), new MojangSkins(), WORKER, System::nanoTime);
    }

    SkinChanger(Path folder, Supplier<SkinTextures<?>> textures, BooleanSupplier inWorld, MojangSkins mojang,
                Executor worker, LongSupplier clock) {
        super("Skin Changer", "Use a custom skin or copy someone's. Only you can see it", Category.COSMETICS);
        this.folder = folder;
        this.textures = textures;
        this.inWorld = inWorld;
        this.mojang = mojang;
        this.worker = worker;
        this.clock = clock;
        // Loads only apply in a world, so the button shows only there.
        add(new ActionSetting("Apply skin", "Loads the selected skin, or copies the player, again now", this::load))
                .visibleWhen(() -> active);
        add(new ActionSetting("Refresh skins", "Reads config/recte/skins again, for PNGs added or removed",
                this::scan));
        add(new ActionSetting("Open skins folder", "Add a 64x64 or 64x32 PNG to the skins folder, then refresh.",
                this::openFolder));
        skin.visibleWhen(() -> isBlank(copyPlayer.get()));
        model.visibleWhen(() -> !skin.is(NONE) || !isBlank(copyPlayer.get()));
        skin.onChange(() -> {
            retryAfter = 0;
            load();
        });
        copyPlayer.onChange(this::copyPlayerChanged);
        // Listed now as well as on joining a world, so a skin saved in the config is an option when the config loads.
        try {
            offer(SkinFiles.list(folder));
        } catch (IOException e) {
            status = "Could not read skins folder";
            LOGGER.error("Could not read the skins folder " + folder, e);
        }
    }

    @Override
    public String status() {
        return status;
    }

    /**
     * Where the local player's skin texture comes from, given whether {@link SkinTextures} shows one. UNCHANGED
     * outside a world, while disabled, and while Skin is None, Copy Player is blank and nothing is shown.
     */
    public Body body(boolean shown) {
        if (!active || !shown && skin.is(NONE) && isBlank(copyPlayer.get())) {
            return Body.UNCHANGED;
        }
        if (shown) {
            return Body.LOADED;
        }
        return skin.is(DEFAULT) ? Body.STEVE : Body.OWN;
    }

    /** Whether the local player has slim arms over that body; ownSlim is what the game chose for them. */
    public boolean slimArms(Body body, boolean ownSlim) {
        if (body != Body.UNCHANGED && !model.is(AUTO)) {
            return model.is(SLIM);
        }
        switch (body) {
            case LOADED:
                return slim;
            case STEVE:
                return false;
            default:
                return ownSlim;
        }
    }

    /** Notices joining and leaving worlds, and starts a load once a username edit settles or a retry is due. */
    @Override
    public void onTick() {
        if (inWorld.getAsBoolean() != active) {
            if (active) {
                deactivate();
            } else {
                activate();
            }
        }
        if (!active || loading) {
            return;
        }
        if (!reloadPending && strip(copyPlayer.get()).equals(appliedUsername) && skin.get().equals(appliedSkin)) {
            return;
        }
        long now = clock.getAsLong();
        if (now - usernameChangedAt >= DEBOUNCE_NANOS && now >= retryAfter) {
            load();
        }
    }

    @Override
    protected void onDisable() {
        if (active) {
            deactivate();
        }
    }

    private void activate() {
        active = true;
        appliedUsername = "";
        retryAfter = 0;
        scan();
        load();
    }

    private void deactivate() {
        active = false;
        generation++;
        textures.get().clear();
        appliedUsername = "";
        appliedSkin = "";
        status = "Original skin restored";
        LOGGER.info("Disabled; local texture released");
    }

    /** Keeps the last text without control characters or unpaired surrogates, and restarts the edit debounce. */
    private void copyPlayerChanged() {
        String text = copyPlayer.get();
        if (text.equals(acceptedCopyPlayer)) {
            return;
        }
        if (!isPlainText(text)) {
            // Runs this listener again with the accepted text, which returns above.
            copyPlayer.set(acceptedCopyPlayer);
            return;
        }
        acceptedCopyPlayer = text;
        generation++;
        reloadPending = true;
        retryAfter = 0;
        usernameChangedAt = clock.getAsLong();
    }

    /** Starts loading the selected file or the copied player, or applies None or Default at once. */
    private void load() {
        if (!active) {
            return;
        }
        if (loading) {
            // The running load's result is dropped; once it ends, the next tick starts this one.
            generation++;
            reloadPending = true;
            return;
        }
        reloadPending = false;
        String name = strip(copyPlayer.get());
        String selected = skin.get();
        if (!name.isEmpty() && !MojangSkins.isUsername(name)) {
            status = "Enter a Minecraft username (1 to 16 characters)";
            return;
        }
        if (name.isEmpty() && (selected.equals(NONE) || selected.equals(DEFAULT))) {
            generation++;
            textures.get().clear();
            appliedUsername = name;
            appliedSkin = selected;
            status = selected.equals(DEFAULT) ? "Default Minecraft skin" : "Original skin";
            return;
        }
        long started = ++generation;
        loading = true;
        status = name.isEmpty() ? "Loading " + selected : "Looking up " + name + "...";
        SkinTextures<?> target = textures.get();
        worker.execute(() -> fetch(target, started, name, selected));
    }

    /** Worker thread: reads or downloads the skin and decodes it for the client thread. */
    private <I> void fetch(SkinTextures<I> target, long started, String name, String selected) {
        try {
            byte[] png;
            boolean copiedSlim;
            if (name.isEmpty()) {
                png = SkinFiles.read(folder, selected);
                copiedSlim = false;
            } else {
                MojangSkins.CopiedSkin copied = mojang.copy(name);
                png = copied.png();
                copiedSlim = copied.isSlim();
            }
            SkinFiles.checkPng(png);
            I image = target.decode(png);
            target.execute(() -> apply(target, image, started, copiedSlim, name, selected));
        } catch (IOException | RuntimeException e) {
            target.execute(() -> fail(started, name.isEmpty() ? selected : name, e));
        } finally {
            target.execute(() -> loading = false);
        }
    }

    private <I> void apply(SkinTextures<I> target, I image, long started, boolean copiedSlim, String name,
                           String selected) {
        if (started != generation || !active) {
            target.discard(image);
            return;
        }
        try {
            target.show(image);
        } catch (RuntimeException e) {
            status = "Texture registration failed";
            retryAfter = clock.getAsLong() + RETRY_NANOS;
            LOGGER.error("GPU registration failed for " + (name.isEmpty() ? selected : name)
                    + "; previous skin retained, retrying in 30 seconds", e);
            return;
        }
        slim = copiedSlim;
        appliedUsername = name;
        appliedSkin = selected;
        status = name.isEmpty() ? selected : "Copied " + name;
        LOGGER.info("Skin applied: {}, model={}", status, model.get());
    }

    private void fail(long started, String what, Exception e) {
        if (started != generation || !active) {
            return;
        }
        status = "Skin failed: " + e.getMessage();
        retryAfter = clock.getAsLong() + RETRY_NANOS;
        LOGGER.error("Could not load " + what + "; original or previous skin retained, retrying in 30 seconds", e);
    }

    /** Lists the folder on the worker and offers its PNGs as Skin options; works while disabled too. */
    private void scan() {
        SkinTextures<?> target = textures.get();
        worker.execute(() -> {
            try {
                Files.createDirectories(folder);
                List<String> names = SkinFiles.list(folder);
                target.execute(() -> offer(names));
            } catch (IOException e) {
                LOGGER.error("Could not read the skins folder " + folder, e);
                target.execute(() -> status = "Could not read skins folder");
            }
        });
    }

    private void offer(List<String> names) {
        List<String> options = new ArrayList<String>(names.size() + 3);
        options.add(NONE);
        options.add(DEFAULT);
        options.addAll(names);
        // setOptions would reset a choice whose file is gone; kept, its next load says what is wrong.
        if (!options.contains(skin.get())) {
            options.add(skin.get());
        }
        skin.setOptions(options);
    }

    private void openFolder() {
        SkinTextures<?> target = textures.get();
        worker.execute(() -> {
            try {
                Files.createDirectories(folder);
                target.execute(() -> Recte.platform().openFolder(folder));
            } catch (IOException e) {
                LOGGER.error("Could not create the skins folder " + folder, e);
                target.execute(() -> status = "Could not open skins folder");
            }
        });
    }

    /** {@code String.strip} from Java 11; the characters it trims are all in the Basic Multilingual Plane. */
    private static String strip(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && Character.isWhitespace(text.charAt(start))) {
            start++;
        }
        while (end > start && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    /** {@code String.isBlank} from Java 11. */
    private static boolean isBlank(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /** No ISO control characters and no unpaired surrogates. */
    private static boolean isPlainText(String text) {
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            if (Character.isISOControl(codePoint) || Character.getType(codePoint) == Character.SURROGATE) {
                return false;
            }
            i += Character.charCount(codePoint);
        }
        return true;
    }

    /** Where the local player's skin texture comes from; see {@link #body}. */
    public enum Body {
        /** The player's own skin and arms, as the game has them. */
        UNCHANGED,
        /** The player's own skin with the arms Model picks, while the selected skin is not loaded. */
        OWN,
        /** Steve, Minecraft's default skin, whatever the player's UUID. */
        STEVE,
        /** The texture {@link SkinTextures} shows. */
        LOADED
    }
}
