package cc.recte.fabric.chams;

import cc.recte.module.impl.EchoHand;
import cc.recte.module.impl.HandChams;
import cc.recte.module.impl.chams.ScreenShader;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.util.function.Consumer;

/**
 * Hand Chams and EchoHand around the first-person hand pass. {@link #begin} copies the frame before the hands are
 * drawn; {@link #end} finds the hands from what changed and from the depth buffer, which is cleared right before
 * the pass, then draws Hand Chams and after it EchoHand over the frame, as the reference client orders them.
 */
public final class HandPass {
    private static final String SHADER_FAILED = "Its shaders did not build on this graphics driver; see the log";
    private static final RenderPipeline MASK = ScreenPipelines.create(ScreenShader.HAND_MASK, null, "");
    private static final RenderPipeline EDGE = ScreenPipelines.create(ScreenShader.EDGE, null, "");
    private static final RenderPipeline BLUR = ScreenPipelines.create(ScreenShader.BLUR, null, "");
    private static final RenderPipeline COMPOSITE = ScreenPipelines.create(ScreenShader.COMPOSITE,
            BlendFunction.TRANSLUCENT, "");
    private static final RenderPipeline ECHO_HISTORY = ScreenPipelines.create(ScreenShader.ECHO, null, "_history");
    private static final RenderPipeline ECHO_COMPOSITE = ScreenPipelines.create(ScreenShader.ECHO,
            BlendFunction.LIGHTNING, "_composite");
    private static final RenderPipeline FLAME_HISTORY = ScreenPipelines.create(ScreenShader.ECHO_FLAME, null,
            "_history");
    private static final RenderPipeline FLAME_COMPOSITE = ScreenPipelines.create(ScreenShader.ECHO_FLAME,
            BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, "_composite");

    private static final float[] PARAMETERS = new float[24];
    private static int width;
    private static int height;
    /** Copies of the frame before and after the hand pass. */
    private static Target before;
    private static Target after;
    private static Target mask;
    private static Target edge;
    private static Target ping;
    private static Target pong;
    private static Target history;
    private static Target next;
    private static GpuBuffer chamsParameters;
    private static GpuBuffer echoParameters;
    private static boolean chamsCaptured;
    private static boolean echoCaptured;

    private HandPass() {
    }

    /** Right before the hands are drawn. */
    public static void begin() {
        chamsCaptured = false;
        echoCaptured = false;
        Minecraft mc = Minecraft.getInstance();
        HandChams chams = HandChams.enabled();
        EchoHand echo = EchoHand.enabled();
        LocalPlayer player = mc.player;
        boolean drawChams = chams != null && ready(chams::unavailable, MASK, EDGE, BLUR, COMPOSITE);
        boolean holdsItem = !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty();
        boolean drawEcho = echo != null && echo.draws(holdsItem) && (echo.isFlame()
                ? ready(echo::unavailable, FLAME_HISTORY, FLAME_COMPOSITE)
                : ready(echo::unavailable, ECHO_HISTORY, ECHO_COMPOSITE));
        RenderTarget main = mc.getMainRenderTarget();
        if (main.width != width || main.height != height) {
            releaseChams();
            releaseEcho();
            releaseCopies();
            width = main.width;
            height = main.height;
        }
        GpuDevice device = RenderSystem.getDevice();
        CommandEncoder encoder = device.createCommandEncoder();
        if (!drawChams) {
            releaseChams();
        } else if (mask == null) {
            mask = new Target(device, "mask", false);
            edge = new Target(device, "edge", false);
            ping = new Target(device, "ping", false);
            pong = new Target(device, "pong", false);
            chamsParameters = ScreenPipelines.parameterBuffer("Recte hand chams parameters",
                    ScreenShader.Parameters.CHAMS);
        }
        if (!drawEcho) {
            releaseEcho();
        } else if (history == null) {
            history = new Target(device, "history", false);
            next = new Target(device, "next history", false);
            echoParameters = ScreenPipelines.parameterBuffer("Recte echo hand parameters",
                    ScreenShader.Parameters.ECHO);
        }
        if (!drawChams && !drawEcho) {
            releaseCopies();
            return;
        }
        if (before == null) {
            before = new Target(device, "before", true);
            after = new Target(device, "after", true);
        }
        encoder.copyTextureToTexture(main.getColorTexture(), before.texture, 0, 0, 0, 0, 0, width, height);
        chamsCaptured = drawChams;
        echoCaptured = drawEcho;
    }

    /** Right after the hands are drawn. */
    public static void end() {
        if (!chamsCaptured && !echoCaptured) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuTextureView depth = main.getDepthTextureView();
        encoder.copyTextureToTexture(main.getColorTexture(), after.texture, 0, 0, 0, 0, 0, width, height);
        if (chamsCaptured) {
            drawChams(HandChams.enabled(), encoder, main.getColorTextureView(), depth);
            // EchoHand traces the hands as drawn, outline included.
            encoder.copyTextureToTexture(main.getColorTexture(), after.texture, 0, 0, 0, 0, 0, width, height);
        }
        if (echoCaptured) {
            drawEcho(EchoHand.enabled(), mc, encoder, main.getColorTextureView(), depth);
        }
        chamsCaptured = false;
        echoCaptured = false;
    }

    /** Reports a pipeline that does not build to the module; true if all of them do. */
    private static boolean ready(Consumer<String> status, RenderPipeline... pipelines) {
        for (RenderPipeline pipeline : pipelines) {
            if (!ScreenPipelines.compiled(pipeline)) {
                status.accept(SHADER_FAILED);
                return false;
            }
        }
        status.accept("");
        return true;
    }

    private static void drawChams(HandChams chams, CommandEncoder encoder, GpuTextureView frame,
                                  GpuTextureView depth) {
        chams.advance(System.nanoTime());
        ScreenPipelines.draw(encoder, "Recte hand chams mask", mask.view, MASK, ScreenShader.HAND_MASK, null,
                before.view, after.view, depth);
        ScreenPipelines.write(encoder, chamsParameters, chams.parameters(PARAMETERS, width, height, 0, 0), 24);
        ScreenPipelines.draw(encoder, "Recte hand chams edge", edge.view, EDGE, ScreenShader.EDGE, chamsParameters,
                mask.view);
        GpuTextureView glow = edge.view;
        if (chams.glows()) {
            ScreenPipelines.write(encoder, chamsParameters, chams.parameters(PARAMETERS, width, height, 1, 0), 24);
            ScreenPipelines.draw(encoder, "Recte hand chams blur", ping.view, BLUR, ScreenShader.BLUR,
                    chamsParameters, edge.view);
            ScreenPipelines.write(encoder, chamsParameters, chams.parameters(PARAMETERS, width, height, 0, 1), 24);
            ScreenPipelines.draw(encoder, "Recte hand chams blur", pong.view, BLUR, ScreenShader.BLUR,
                    chamsParameters, ping.view);
            glow = pong.view;
        }
        ScreenPipelines.write(encoder, chamsParameters, chams.parameters(PARAMETERS, width, height, 0, 0), 24);
        ScreenPipelines.draw(encoder, "Recte hand chams composite", frame, COMPOSITE, ScreenShader.COMPOSITE,
                chamsParameters, edge.view, glow);
    }

    private static void drawEcho(EchoHand echo, Minecraft mc, CommandEncoder encoder, GpuTextureView frame,
                                 GpuTextureView depth) {
        LocalPlayer player = mc.player;
        Camera camera = mc.gameRenderer.getMainCamera();
        if (echo.beginFrame(System.nanoTime(), mc.level, player, player.getX(), player.getY(), player.getZ(),
                camera.yRot(), camera.xRot())) {
            encoder.clearColorTexture(history.texture, 0);
            encoder.clearColorTexture(next.texture, 0);
        }
        ScreenShader shader = echo.shader();
        ScreenPipelines.write(encoder, echoParameters, echo.parameters(PARAMETERS, width, height, false), 24);
        ScreenPipelines.draw(encoder, "Recte echo hand history", next.view,
                echo.isFlame() ? FLAME_HISTORY : ECHO_HISTORY, shader, echoParameters,
                after.view, before.view, history.view, depth);
        Target written = next;
        next = history;
        history = written;
        ScreenPipelines.write(encoder, echoParameters, echo.parameters(PARAMETERS, width, height, true), 24);
        ScreenPipelines.draw(encoder, "Recte echo hand composite", frame,
                echo.isFlame() ? FLAME_COMPOSITE : ECHO_COMPOSITE, shader, echoParameters,
                after.view, before.view, history.view, depth);
    }

    private static void releaseChams() {
        if (mask != null) {
            mask.close();
            edge.close();
            ping.close();
            pong.close();
            chamsParameters.close();
            mask = edge = ping = pong = null;
            chamsParameters = null;
        }
    }

    private static void releaseEcho() {
        if (history != null) {
            history.close();
            next.close();
            echoParameters.close();
            history = next = null;
            echoParameters = null;
        }
    }

    private static void releaseCopies() {
        if (before != null) {
            before.close();
            after.close();
            before = after = null;
        }
    }

    /** A screen-sized RGBA8 texture: a copy target, or a render target for a pass. */
    private static final class Target {
        final GpuTexture texture;
        final GpuTextureView view;

        Target(GpuDevice device, String name, boolean copy) {
            int usage = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST
                    | (copy ? 0 : GpuTexture.USAGE_RENDER_ATTACHMENT);
            texture = device.createTexture(() -> "Recte hand pass " + name, usage, TextureFormat.RGBA8, width, height,
                    1, 1);
            view = device.createTextureView(texture);
        }

        void close() {
            view.close();
            texture.close();
        }
    }
}
