package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.misc.MapArtImage;
import cc.recte.module.impl.misc.MapArtPicture;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shows images from {@code config/recte/mapart/} on maps in place of their own pictures, on this client only. An
 * image named after a map's ID, such as {@code 12.png}, goes on map #12 in every world and on every server. The
 * folder is read every two seconds and images are decoded on a background thread; everything else, including the
 * version hooks, runs on the client thread.
 */
public final class MapArt extends Module {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final Pattern IMAGE_NAME = Pattern.compile("(\\d{1,9})\\.(?:png|jpe?g|bmp|gif)", Pattern.CASE_INSENSITIVE);
    private static final int SCAN_INTERVAL_TICKS = 40;
    private static final long RETRY_NANOS = TimeUnit.SECONDS.toNanos(30);
    private static MapArt instance;

    private final ModeSetting style = add(new ModeSetting("Style",
            "Full Color shows the picture as it is; Map Colors limits it to the colors a real map can show",
            "Full Color", "Full Color", "Map Colors"));
    private final BooleanSetting dither = add(new BooleanSetting("Dither",
            "Mix map colors in a fine pattern to suggest the shades between them", true));
    private final BooleanSetting hideMarkers = add(new BooleanSetting("Hide Markers",
            "Hide player, banner and frame markers on replaced maps", true));

    private final Map<Integer, Slot> slots = new HashMap<Integer, Slot>();
    private final Queue<Result> results = new ConcurrentLinkedQueue<Result>();
    private final AtomicBoolean scanning = new AtomicBoolean();
    private volatile Map<Integer, Source> sources = Collections.emptyMap();
    private ExecutorService worker;
    private int ticksUntilScan;
    private String openProblem;
    // Set by the folder scans on the worker thread.
    private volatile String scanProblem;

    public MapArt() {
        super("Map Art", "Put your own image on any map by its ID: config/recte/mapart/<id>.png. Only you can see it",
                Category.VISUALS);
        add(new ActionSetting("Open map art folder", "Opens config/recte/mapart in your file manager",
                this::openFolder));
        // The reference client calls the module Maparts.
        addSearchAliases("Maparts");
        dither.visibleWhen(() -> style.is("Map Colors"));
        instance = this;
    }

    /** The module while it is enabled, otherwise null, also before {@code Recte.init}. */
    public static MapArt active() {
        MapArt mapArt = instance;
        return mapArt != null && mapArt.isEnabled() ? mapArt : null;
    }

    @Override
    protected void onEnable() {
        ticksUntilScan = 0;
    }

    @Override
    public String status() {
        if (openProblem != null) {
            return openProblem;
        }
        if (scanProblem != null) {
            return scanProblem;
        }
        if (Recte.platform().player() == null) {
            return "Join a world to show maparts";
        }
        int shown = sources.size();
        if (shown == 0) {
            return "No maparts shown here";
        }
        return shown + (shown == 1 ? " mapart shown" : " maparts shown");
    }

    @Override
    protected void onDisable() {
        if (worker != null) {
            worker.shutdownNow();
            worker = null;
        }
        scanning.set(false);
        slots.clear();
        results.clear();
        sources = Collections.emptyMap();
        scanProblem = null;
    }

    @Override
    public void onTick() {
        if (--ticksUntilScan > 0) {
            return;
        }
        ticksUntilScan = SCAN_INTERVAL_TICKS;
        if (scanning.compareAndSet(false, true)) {
            Path folder = folder();
            worker().execute(() -> scan(folder));
        }
    }

    private static Path folder() {
        return Recte.platform().configDir().resolve("mapart");
    }

    private void openFolder() {
        Path folder = folder();
        try {
            Files.createDirectories(folder);
            Recte.platform().openFolder(folder);
            openProblem = null;
        } catch (IOException | RuntimeException e) {
            // RuntimeException too: desktops without a file manager throw unchecked.
            openProblem = "Could not open the map art folder";
            LOGGER.warn("Could not open the map art folder {}", folder, e);
        }
    }

    /**
     * The picture to show on map #mapId, or null to keep the map's own. A new or changed image file starts loading in
     * the background, and the map keeps its previous picture until the new one is ready. palette holds the version's
     * map colors as RGB, for the Map Colors style.
     */
    public MapArtPicture picture(int mapId, int[] palette) {
        collectResults();
        Source source = sources.get(mapId);
        Slot slot = slots.get(mapId);
        if (source == null) {
            if (slot != null) {
                slots.remove(mapId);
            }
            return null;
        }
        if (slot == null) {
            slot = new Slot();
            slots.put(mapId, slot);
        }
        boolean mapColors = style.is("Map Colors");
        boolean dithered = mapColors && dither.isOn();
        if (!Request.matches(slot.shownRequest, source, mapColors, dithered)
                && !Request.matches(slot.loading, source, mapColors, dithered)
                && !(Request.matches(slot.failed, source, mapColors, dithered) && System.nanoTime() < slot.retryAt)) {
            Request request = new Request(mapId, source, mapColors, dithered);
            slot.loading = request;
            int[] colors = mapColors ? palette : null;
            worker().execute(() -> load(request, colors));
        }
        return slot.shown;
    }

    /** Whether to hide the decorations of map #mapId: it shows a picture and Hide Markers is on. */
    public boolean hidesMarkers(int mapId) {
        Slot slot = slots.get(mapId);
        return hideMarkers.isOn() && slot != null && slot.shown != null;
    }

    private ExecutorService worker() {
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "Recte Map Art");
                thread.setDaemon(true);
                return thread;
            });
        }
        return worker;
    }

    private void scan(Path folder) {
        try {
            Files.createDirectories(folder);
            Map<Integer, Source> found = new HashMap<Integer, Source>();
            DirectoryStream<Path> files = Files.newDirectoryStream(folder);
            try {
                for (Path file : files) {
                    String name = file.getFileName().toString();
                    Matcher matcher = IMAGE_NAME.matcher(name);
                    if (!matcher.matches() || !Files.isRegularFile(file)) {
                        continue;
                    }
                    Integer mapId = Integer.valueOf(matcher.group(1));
                    Source other = found.get(mapId);
                    // With two images for one map, such as 3.png and 3.jpg, the first name in order wins.
                    if (other == null || name.compareTo(other.file.getFileName().toString()) < 0) {
                        found.put(mapId, new Source(file, Files.getLastModifiedTime(file).toMillis(), Files.size(file)));
                    }
                }
            } finally {
                files.close();
            }
            sources = found;
            scanProblem = null;
        } catch (IOException e) {
            if (scanProblem == null) {
                LOGGER.warn("Could not read the map art folder {}", folder, e);
            }
            scanProblem = "Could not read the map art folder";
        } finally {
            scanning.set(false);
        }
    }

    private void load(Request request, int[] palette) {
        try {
            results.add(new Result(request, MapArtImage.load(request.source.file, palette, request.dithered), null));
        } catch (NoSuchFileException e) {
            results.add(new Result(request, null, "the file is gone"));
        } catch (IOException e) {
            results.add(new Result(request, null, e.getMessage()));
        } catch (RuntimeException e) {
            // Image decoders throw unchecked exceptions on some damaged files.
            results.add(new Result(request, null, e.toString()));
        } catch (OutOfMemoryError e) {
            results.add(new Result(request, null, "not enough memory to decode it"));
        }
    }

    private void collectResults() {
        for (Result result = results.poll(); result != null; result = results.poll()) {
            Request request = result.request;
            Slot slot = slots.get(request.mapId);
            if (slot == null || slot.loading != request) {
                continue;
            }
            slot.loading = null;
            if (result.pixels != null) {
                slot.shown = new MapArtPicture(result.pixels);
                slot.shownRequest = request;
                slot.failed = null;
            } else {
                // A file that no longer loads stops showing its old picture.
                slot.shown = null;
                slot.shownRequest = null;
                slot.failed = request;
                slot.retryAt = System.nanoTime() + RETRY_NANOS;
                LOGGER.warn("Could not show {} on map #{}, trying again in 30 s: {}", request.source.file,
                        request.mapId, result.problem);
            }
        }
    }

    /** An image file as the last folder scan saw it. */
    private static final class Source {
        final Path file;
        final long modifiedMillis;
        final long size;

        Source(Path file, long modifiedMillis, long size) {
            this.file = file;
            this.modifiedMillis = modifiedMillis;
            this.size = size;
        }

        boolean sameAs(Source other) {
            return file.equals(other.file) && modifiedMillis == other.modifiedMillis && size == other.size;
        }
    }

    /** One decode of a source with the style it was asked for. */
    private static final class Request {
        final int mapId;
        final Source source;
        final boolean mapColors;
        final boolean dithered;

        Request(int mapId, Source source, boolean mapColors, boolean dithered) {
            this.mapId = mapId;
            this.source = source;
            this.mapColors = mapColors;
            this.dithered = dithered;
        }

        static boolean matches(Request request, Source source, boolean mapColors, boolean dithered) {
            return request != null && request.source.sameAs(source) && request.mapColors == mapColors
                    && request.dithered == dithered;
        }
    }

    private static final class Result {
        final Request request;
        final int[] pixels;
        final String problem;

        Result(Request request, int[] pixels, String problem) {
            this.request = request;
            this.pixels = pixels;
            this.problem = problem;
        }
    }

    /** What one map shows and loads. */
    private static final class Slot {
        MapArtPicture shown;
        Request shownRequest;
        Request loading;
        Request failed;
        long retryAt;
    }
}
