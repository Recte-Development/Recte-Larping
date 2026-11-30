package cc.recte.forge;

import cc.recte.Recte;
import cc.recte.font.AtlasFonts;
import cc.recte.forge.platform.SplashRenderer;
import cc.recte.platform.Fonts;
import cc.recte.platform.Texture;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.ProgressManager;
import org.lwjgl.opengl.Display;

import java.util.Iterator;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/**
 * Draws {@link Recte#renderLoadingScreen} while the game starts: the window's first frame on the client thread,
 * then every frame of Forge's splash thread, or one frame in place of vanilla's splash when Forge's is disabled.
 * Each of them runs with the window's own GL context current, one after the other, so the textures made for the
 * first frame serve them all until {@link #release}.
 */
public final class LoadingScreen {
    private static final Fonts FONTS = new AtlasFonts();
    /** A running step fills 63% of its share in this time. */
    private static final double STEP_EASING_NANOS = 3e9;
    private static final long COMPLETE_WAIT_NANOS = TimeUnit.MILLISECONDS.toNanos(250);
    // Set by the client thread, read by the splash thread, and the other way around.
    private static volatile boolean complete;
    private static volatile boolean completeShown;
    private static SplashRenderer renderer;
    private static Texture logo;
    private static float progress;
    private static boolean barsSeen;
    private static int step;
    private static long stepStart;

    private LoadingScreen() {
    }

    /** Draws a frame and puts it on screen. */
    public static void show() {
        draw();
        Display.update();
    }

    /** Draws a frame into the back buffer, restoring the GL state it changes. */
    public static void draw() {
        boolean finishing = complete;
        progress = finishing ? 1 : Math.max(progress, loadingProgress());
        int displayWidth = Display.getWidth();
        int displayHeight = Display.getHeight();
        int scaleFactor = scaleFactor(displayWidth, displayHeight);
        if (renderer == null) {
            renderer = new SplashRenderer();
        }
        renderer.beginFrame(displayWidth, displayHeight, scaleFactor);
        if (logo == null) {
            logo = renderer.loadTexture("textures/logo.png");
        }
        Recte.renderLoadingScreen(renderer, FONTS, logo, (displayWidth + scaleFactor - 1) / scaleFactor,
                (displayHeight + scaleFactor - 1) / scaleFactor, progress);
        renderer.endFrame();
        if (finishing) {
            completeShown = true;
        }
    }

    /**
     * Marks loading done just before Forge stops its splash thread, and waits on the client thread until that
     * thread has drawn a frame at full progress, or a quarter second if it does not get to.
     */
    public static void complete() {
        complete = true;
        long start = System.nanoTime();
        while (!completeShown && System.nanoTime() - start < COMPLETE_WAIT_NANOS) {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1));
        }
    }

    /** Deletes the textures once loading is over, with the window's context current. */
    public static void release() {
        if (renderer != null) {
            renderer.release();
            renderer = null;
            logo = null;
        }
    }

    /**
     * The share of the steps of FML's outermost bar that are done, and 1 once all bars are gone. Forge runs several
     * bars in a row inside one step, each counting from zero again, so they cannot tell how far the step is; the
     * step's share fills over time instead, approaching its end without reaching it.
     */
    private static float loadingProgress() {
        Iterator<ProgressManager.ProgressBar> bars = ProgressManager.barIterator();
        if (!bars.hasNext()) {
            return barsSeen ? 1 : 0;
        }
        barsSeen = true;
        ProgressManager.ProgressBar outermost = bars.next();
        long now = System.nanoTime();
        if (outermost.getStep() != step) {
            step = outermost.getStep();
            stepStart = now;
        }
        float stepDone = 1 - (float) Math.exp((stepStart - now) / STEP_EASING_NANOS);
        return (Math.max(step - 1, 0) + stepDone) / Math.max(outermost.getSteps(), 1);
    }

    /**
     * ScaledResolution's rule, so the loading screen matches the menus, without its adjustment for Unicode fonts:
     * the language is not loaded yet when the first frame is drawn.
     */
    private static int scaleFactor(int displayWidth, int displayHeight) {
        int limit = Minecraft.getMinecraft().gameSettings.guiScale;
        if (limit == 0) {
            limit = Integer.MAX_VALUE;
        }
        int scaleFactor = 1;
        while (scaleFactor < limit && displayWidth / (scaleFactor + 1) >= 320
                && displayHeight / (scaleFactor + 1) >= 240) {
            scaleFactor++;
        }
        return scaleFactor;
    }
}
