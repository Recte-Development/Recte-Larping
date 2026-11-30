package cc.recte.forge.sky;

import cc.recte.Recte;
import cc.recte.module.impl.Sky;
import cc.recte.module.impl.sky.SkyLayout;
import cc.recte.module.impl.sky.SkyShaders;
import cc.recte.module.impl.sky.SkyStyle;
import cc.recte.module.impl.sky.SkySupport;
import cc.recte.module.impl.sky.SkyTexture;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the Sky module's sky in place of {@code RenderGlobal.renderSky}, with GLSL 1.20 programs. World styles draw
 * the sky cube with the sky's own matrices and can add vanilla's sun and moon; shader styles draw one
 * screen-covering triangle blended over the clear color. Each world render pass decides once whether the sky
 * applies, and the fog and cloud hooks of that pass follow the decision.
 */
public final class SkyPass {
    private static final ResourceLocation SUN = new ResourceLocation("textures/environment/sun.png");
    private static final ResourceLocation MOON_PHASES = new ResourceLocation("textures/environment/moon_phases.png");
    private static final float[] PALETTE = new float[SkyLayout.MAX_FLOATS];
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final Map<SkyStyle, Program> PROGRAMS = new EnumMap<SkyStyle, Program>(SkyStyle.class);
    private static Sky current;
    private static boolean shaderDrawn;

    private SkyPass() {
    }

    /** At the start of each world render pass: advances the sky's clock and decides whether it applies. */
    public static void beginPass(float partialTicks) {
        shaderDrawn = false;
        current = null;
        Sky sky = EnabledModules.get(Sky.class);
        if (sky == null) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        sky.beginFrame(System.nanoTime(), mc.isGamePaused());
        if (sky.canDraw() && Services.get(SkySupport.class).unavailableReason() == null && applies(mc, partialTicks)) {
            current = sky;
        }
    }

    /** An overworld or End sky that no other mod replaces, seen from outside water and lava. */
    private static boolean applies(Minecraft mc, float partialTicks) {
        WorldClient world = mc.world;
        Entity viewer = mc.getRenderViewEntity();
        if (world == null || viewer == null || world.provider.getSkyRenderer() != null) {
            return false;
        }
        if (world.provider.getDimensionType().getId() != 1 && !world.provider.isSurfaceWorld()) {
            return false;
        }
        return !ActiveRenderInfo.getBlockStateAtEntityViewpoint(world, viewer, partialTicks).getMaterial().isLiquid();
    }

    /** The Sky module while its sky applies to this pass, or null. */
    public static Sky current() {
        return current;
    }

    /** How far atmospheric fog reaches this pass, as a multiple of vanilla's. */
    public static float fogScale() {
        return current != null && current.style().isWorld() ? current.fogDistance() : 1;
    }

    public static boolean hidesClouds() {
        return shaderDrawn || current != null && current.style().isWorld() && !current.showsClouds();
    }

    /** Draws the sky in place of vanilla's; false leaves the vanilla sky to draw. */
    public static boolean draw(float partialTicks) {
        Sky sky = current;
        if (sky == null) {
            return false;
        }
        SkyStyle style = sky.style();
        Program program = program(sky, style);
        if (program == null) {
            current = null;
            return false;
        }
        Minecraft mc = Minecraft.getMinecraft();
        float yaw = 0;
        float pitch = 0;
        float fov = 0;
        if (!style.isWorld()) {
            // The camera's forward axis in world space is minus the modelview rotation's third row.
            MATRIX.clear();
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
            float forwardX = -MATRIX.get(2);
            float forwardY = -MATRIX.get(6);
            float forwardZ = -MATRIX.get(10);
            yaw = (float) Math.atan2(-forwardX, forwardZ);
            pitch = (float) Math.asin(Math.max(-1, Math.min(1, -forwardY)));
            MATRIX.clear();
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX);
            fov = (float) Math.toDegrees(2 * Math.atan(1 / MATRIX.get(5)));
        }
        sky.palette(PALETTE, mc.displayWidth, mc.displayHeight, yaw, pitch, fov);
        // The GLSL 1.20 thunderstorm and volcano read their lightning lattice from the noise texture too.
        SkyTexture texture = style.isWorld() ? style.texture() : SkyTexture.NOISE;
        int textureId = texture == null ? 0 : textureId(mc.getTextureManager(), texture);

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        if (style.isWorld()) {
            GL11.glDisable(GL11.GL_BLEND);
        } else {
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        }
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        if (textureId != 0) {
            // Set on every draw: a resource reload uploads the texture again with Minecraft's defaults.
            int wrap = texture.repeats() ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
        }
        GL20.glUseProgram(program.id);
        program.upload(PALETTE);
        float[] vertices = style.isWorld() ? SkyShaders.CUBE : SkyShaders.SCREEN_TRIANGLE;
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i = 0; i < vertices.length; i += 3) {
            GL11.glVertex3f(vertices[i], vertices[i + 1], vertices[i + 2]);
        }
        GL11.glEnd();
        GL20.glUseProgram(0);
        GL11.glPopAttrib();

        if (!style.isWorld()) {
            shaderDrawn = true;
        } else if (mc.world.provider.isSurfaceWorld() && (sky.showsVanillaSun() || sky.showsVanillaMoon())) {
            drawSunAndMoon(mc, partialTicks, sky.showsVanillaSun(), sky.showsVanillaMoon());
        }
        return true;
    }

    /** Vanilla's sun and moon quads, drawn as {@code renderSky} draws them. */
    private static void drawSunAndMoon(Minecraft mc, float partialTicks, boolean sun, boolean moon) {
        WorldClient world = mc.world;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        GlStateManager.enableTexture2D();
        GlStateManager.disableFog();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.depthMask(false);
        GlStateManager.pushMatrix();
        GlStateManager.color(1, 1, 1, 1 - world.getRainStrength(partialTicks));
        GlStateManager.rotate(-90, 0, 1, 0);
        GlStateManager.rotate(world.getCelestialAngle(partialTicks) * 360, 1, 0, 0);
        if (sun) {
            mc.getTextureManager().bindTexture(SUN);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            buffer.pos(-30, 100, -30).tex(0, 0).endVertex();
            buffer.pos(30, 100, -30).tex(1, 0).endVertex();
            buffer.pos(30, 100, 30).tex(1, 1).endVertex();
            buffer.pos(-30, 100, 30).tex(0, 1).endVertex();
            tessellator.draw();
        }
        if (moon) {
            mc.getTextureManager().bindTexture(MOON_PHASES);
            int phase = world.getMoonPhase();
            float left = (phase % 4) / 4f;
            float top = (phase / 4 % 2) / 2f;
            float right = left + 0.25f;
            float bottom = top + 0.5f;
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            buffer.pos(-20, -100, 20).tex(right, bottom).endVertex();
            buffer.pos(20, -100, 20).tex(left, bottom).endVertex();
            buffer.pos(20, -100, -20).tex(left, top).endVertex();
            buffer.pos(-20, -100, -20).tex(right, top).endVertex();
            tessellator.draw();
        }
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableFog();
        GlStateManager.depthMask(true);
    }

    /** The texture's GL name, loading it on first use; 0 if it did not load. */
    private static int textureId(TextureManager textures, SkyTexture texture) {
        ResourceLocation location = new ResourceLocation(Recte.MOD_ID, texture.path());
        ITextureObject loaded = textures.getTexture(location);
        if (loaded == null) {
            loaded = new SimpleTexture(location);
            if (!textures.loadTexture(location, loaded)) {
                return 0;
            }
        }
        return loaded.getGlTextureId();
    }

    private static Program program(Sky sky, SkyStyle style) {
        Program program = PROGRAMS.get(style);
        if (program != null) {
            return program;
        }
        StringBuilder log = new StringBuilder();
        int id;
        try {
            id = link(SkyShaders.vertex(style, SkyShaders.Dialect.LEGACY),
                    SkyShaders.fragment(style, SkyShaders.Dialect.LEGACY), log);
        } catch (IOException e) {
            sky.markFailed(style, e.toString());
            return null;
        }
        if (id == 0) {
            sky.markFailed(style, log.toString());
            return null;
        }
        program = new Program(id, style.layout());
        PROGRAMS.put(style, program);
        return program;
    }

    /** Links the two shaders; 0 with the driver's message in {@code log} if either step fails. */
    private static int link(String vertexSource, String fragmentSource, StringBuilder log) {
        int vertex = compile(GL20.GL_VERTEX_SHADER, vertexSource, log);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, fragmentSource, log);
        int program = 0;
        if (vertex != 0 && fragment != 0) {
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
                log.append(GL20.glGetProgramInfoLog(program, 4096));
                GL20.glDeleteProgram(program);
                program = 0;
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        return program;
    }

    private static int compile(int type, String source, StringBuilder log) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
            return shader;
        }
        log.append(GL20.glGetShaderInfoLog(shader, 4096));
        GL20.glDeleteShader(shader);
        return 0;
    }

    /** A linked program and its palette uniforms' locations; GL ignores the -1 of one the driver optimized away. */
    private static final class Program {
        final int id;
        final int[] fields;

        Program(int id, SkyLayout layout) {
            this.id = id;
            List<String> names = layout.fields();
            fields = new int[names.size()];
            for (int i = 0; i < fields.length; i++) {
                fields[i] = GL20.glGetUniformLocation(id, names.get(i));
            }
            GL20.glUseProgram(id);
            for (SkyTexture texture : SkyTexture.values()) {
                int sampler = GL20.glGetUniformLocation(id, texture.sampler());
                if (sampler != -1) {
                    GL20.glUniform1i(sampler, 0);
                }
            }
            GL20.glUseProgram(0);
        }

        void upload(float[] palette) {
            for (int i = 0; i < fields.length; i++) {
                GL20.glUniform4f(fields[i], palette[i * 4], palette[i * 4 + 1], palette[i * 4 + 2], palette[i * 4 + 3]);
            }
        }
    }
}
