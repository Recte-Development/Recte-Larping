package cc.recte.fabric.terrain;

import cc.recte.Recte;
import cc.recte.module.impl.terrain.BlockTagger;
import cc.recte.module.impl.terrain.GlslSources;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.module.impl.terrain.TerrainMaterials.Material;
import com.mojang.blaze3d.buffers.GpuBuffer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL31C;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Waving Foliage, Wet Ground and Snow Ground with Sodium 0.8: Sodium's chunk program gets a variant with the
 * materials inserted around its main(), compiled the first time Sodium asks for a program and bound to the material
 * parameters, and the vertices Sodium meshes get foliage and snow tags. Translucent passes, and with them Realistic
 * Water, keep Sodium's own program. Anything unexpected keeps Sodium's output until shaders reload. Sodium's classes
 * are reached by reflection, so this compiles and loads without Sodium.
 */
public final class SodiumTerrain {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final String VERTEX_INSERT = "assets/recte/terrain/sodium_terrain.vsh";
    private static final String FRAGMENT_INSERT = "assets/recte/terrain/sodium_terrain.fsh";
    private static final String CHUNK_SHADER = "blocks/block_layer_opaque";
    private static final Pattern MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void\\s*)?\\)");
    private static final Pattern FOG = Pattern.compile("fragColor\\s*=\\s*_linearFog\\(\\s*color\\s*,");
    private static final List<String> VERTEX_NAMES = List.of("_vert_position", "u_RegionOffset",
            "_get_draw_translation", "_draw_id", "_vert_tex_light_coord", "_vert_color", "u_LightTex", "v_Color",
            "u_ProjectionMatrix", "u_ModelViewMatrix");
    private static final List<String> FRAGMENT_NAMES = List.of("v_Color", "u_FogColor", "u_RenderFog", "fragColor");
    /** Frames Sodium may go without drawing or meshing through the hooks before they count as broken. */
    private static final int PATIENCE = 600;
    /** The uniform buffer binding the variant reads RecteMaterial from. */
    private static final int BINDING = 30;
    /** Marks passes that keep Sodium's program: translucent terrain has no material here. */
    private static final Object OWN_PROGRAM = new Object();
    private static final Map<Object, Map<Object, Object>> VARIANTS = new IdentityHashMap<>();
    private static String vertexInsert;
    private static String fragmentInsert;
    /** True while this class has Sodium compile a variant, so the source hook patches only that compile. */
    private static boolean patching;
    private static boolean variantFailed;
    private static boolean variantLogged;
    private static volatile boolean meshFailed;
    private static volatile boolean drawn;
    private static volatile boolean meshed;
    private static int framesWithoutDraw;
    private static int framesWithoutMesh;
    private static Method createShader;
    private static VertexFields vertexFields;

    private SodiumTerrain() {
    }

    /** Sodium 0.8 without Iris, the version whose chunk shader this patches. */
    static boolean isSupported() {
        return !FabricLoader.getInstance().isModLoaded("iris") && version().startsWith("0.8.");
    }

    static String version() {
        return FabricLoader.getInstance().getModContainer("sodium")
                .map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    /** Once a frame while materials are prepared: notices a Sodium that stopped drawing or meshing through us. */
    static void endFrame() {
        if (!drawn && ++framesWithoutDraw == PATIENCE) {
            LOGGER.warn("Sodium {} drew no terrain through the material hook in {} frames; keeping its output",
                    version(), PATIENCE);
            updateSupport();
        }
        if (tagsMeshes() && !meshed && ++framesWithoutMesh == PATIENCE) {
            LOGGER.warn("Sodium {} built no chunk mesh through the mesh tag hook in {} frames; Waving Foliage and Snow"
                    + " Ground keep its output", version(), PATIENCE);
            updateSupport();
        }
    }

    /**
     * ShaderChunkRenderer.compileProgram: the material variant for these options, or null to let Sodium use its
     * own program.
     */
    public static Object program(Object renderer, Object options) {
        drawn = true;
        GpuBuffer uniforms = TerrainRenderer.uniforms();
        if (variantFailed || uniforms == null || !TerrainMaterials.active(Material.WET)
                && !TerrainMaterials.active(Material.SNOW) && !TerrainMaterials.active(Material.FOLIAGE)) {
            return null;
        }
        try {
            Map<Object, Object> programs = VARIANTS.computeIfAbsent(renderer, key -> new HashMap<>());
            Object program = programs.get(options);
            if (program == OWN_PROGRAM) {
                return null;
            }
            if (program == null) {
                if (isTranslucent(options)) {
                    programs.put(options, OWN_PROGRAM);
                    return null;
                }
                program = compileVariant(renderer, options);
                programs.put(options, program);
                // Sodium rebuilds its renderer, and with it these variants, whenever chunks reload.
                if (!variantLogged) {
                    variantLogged = true;
                    LOGGER.info("Terrain materials draw Sodium {} chunk passes through their variant program",
                            version());
                }
            }
            GL31C.glBindBufferBase(GL31C.GL_UNIFORM_BUFFER, BINDING, TerrainRenderer.uniformsHandle());
            return program;
        } catch (ReflectiveOperationException | IOException | RuntimeException e) {
            variantFailed = true;
            LOGGER.error("Sodium's chunk program variant failed; the terrain materials keep Sodium's output until"
                    + " shaders reload", e);
            updateSupport();
            return null;
        }
    }

    /** ShaderLoader.getShaderSource: patches Sodium's chunk shaders while a variant compiles. */
    public static String patchSource(Identifier id, String source) {
        if (!patching || source == null || !id.getNamespace().equals("sodium")) {
            return source;
        }
        if (id.getPath().equals(CHUNK_SHADER + ".vsh")) {
            return patch(source, vertexInsert, true);
        }
        return id.getPath().equals(CHUNK_SHADER + ".fsh") ? patch(source, fragmentInsert, false) : source;
    }

    /** ShaderChunkRenderer.delete: the renderer's variants go with it. */
    public static void forget(Object renderer) {
        Map<Object, Object> programs = VARIANTS.remove(renderer);
        if (programs != null) {
            deleteAll(programs);
        }
    }

    /** After shaders reload: variants and their sources are rebuilt on demand and failures may recover. */
    static void reset() {
        for (Map<Object, Object> programs : VARIANTS.values()) {
            deleteAll(programs);
        }
        VARIANTS.clear();
        vertexInsert = null;
        fragmentInsert = null;
        variantFailed = false;
        meshFailed = false;
        if (FabricLoader.getInstance().isModLoaded("sodium")) {
            updateSupport();
        }
    }

    /** Whether meshes Sodium builds carry foliage or snow tags. */
    public static boolean tagsMeshes() {
        return TerrainMaterials.tagsSnow() || TerrainMaterials.tagsFoliage();
    }

    /**
     * Sodium's BlockRenderer is about to buffer a quad of the block it renders: writes the block's foliage or snow
     * tags into the quad's vertices.
     */
    public static void tagQuad(Object blockRenderer) {
        if (meshFailed || !tagsMeshes()) {
            return;
        }
        BlockTagger tagger = ChunkTagging.tagger();
        if (!tagger.isSet()) {
            return;
        }
        try {
            if (vertexFields == null) {
                vertexFields = new VertexFields(blockRenderer.getClass());
            }
            for (Object vertex : (Object[]) vertexFields.vertices.get(blockRenderer)) {
                vertexFields.color.setInt(vertex, tagger.tag(vertexFields.color.getInt(vertex),
                        vertexFields.x.getFloat(vertex), vertexFields.y.getFloat(vertex), vertexFields.z.getFloat(vertex)));
            }
            if (!meshed) {
                meshed = true;
                LOGGER.info("Waving Foliage and Snow Ground tag Sodium {} chunk meshes; drift relief follows block"
                        + " corners", version());
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            meshFailed = true;
            LOGGER.error("Sodium's chunk meshes could not be tagged; Waving Foliage and Snow Ground keep Sodium's"
                    + " output until shaders reload", e);
            updateSupport();
        }
    }

    /** Tells the modules what Sodium's variant can draw now; Realistic Water always keeps Sodium's output. */
    static void updateSupport() {
        boolean variant = isSupported() && !variantFailed && (drawn || framesWithoutDraw < PATIENCE);
        boolean meshes = variant && !meshFailed && (meshed || framesWithoutMesh < PATIENCE);
        if (meshes) {
            TerrainMaterials.setSupported(Material.FOLIAGE, Material.WET, Material.SNOW);
        } else if (variant) {
            TerrainMaterials.setSupported(Material.WET);
        } else {
            TerrainMaterials.setSupported();
        }
    }

    private static Object compileVariant(Object renderer, Object options) throws ReflectiveOperationException,
            IOException {
        if (vertexInsert == null) {
            vertexInsert = GlslSources.load(VERTEX_INSERT, Collections.emptyList(), GlslSources.classpath());
            fragmentInsert = GlslSources.load(FRAGMENT_INSERT, Collections.emptyList(), GlslSources.classpath());
        }
        if (createShader == null) {
            createShader = findMethod(renderer.getClass(), "createShader", 2);
        }
        Object program;
        patching = true;
        try {
            program = createShader.invoke(renderer, CHUNK_SHADER, options);
        } catch (InvocationTargetException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : new IllegalStateException(e.getCause());
        } finally {
            patching = false;
        }
        Object block = program.getClass().getMethod("bindUniformBlockOptional", String.class, int.class)
                .invoke(program, "RecteMaterial", BINDING);
        if (block == null) {
            delete(program);
            throw new IllegalStateException("Sodium's chunk program variant lost its RecteMaterial block");
        }
        return program;
    }

    /** Inserts the material code ahead of the shader's main(), which it renames, and routes fog through it. */
    static String patch(String source, String insert, boolean vertex) {
        String stage = vertex ? "vertex" : "fragment";
        for (String name : vertex ? VERTEX_NAMES : FRAGMENT_NAMES) {
            if (!source.contains(name)) {
                throw new IllegalStateException("Sodium's " + stage + " chunk shader no longer provides " + name);
            }
        }
        Matcher main = MAIN.matcher(source);
        if (!main.find()) {
            throw new IllegalStateException("Sodium's " + stage + " chunk shader has no main()");
        }
        int start = main.start();
        int end = main.end();
        if (main.find()) {
            throw new IllegalStateException("Sodium's " + stage + " chunk shader has more than one main()");
        }
        String renamed = source.substring(0, start) + insert + "\nvoid recte_sodium_main()" + source.substring(end);
        if (vertex) {
            return renamed;
        }
        Matcher fog = FOG.matcher(renamed);
        if (!fog.find()) {
            throw new IllegalStateException("Sodium's fragment chunk shader no longer fogs color through _linearFog");
        }
        int fogStart = fog.start();
        int fogEnd = fog.end();
        if (fog.find()) {
            throw new IllegalStateException("Sodium's fragment chunk shader fogs color more than once");
        }
        return renamed.substring(0, fogStart) + "fragColor = _linearFog(recte_terrain(color)," + renamed.substring(fogEnd);
    }

    private static boolean isTranslucent(Object options) throws ReflectiveOperationException {
        Object pass = options.getClass().getMethod("pass").invoke(options);
        return (Boolean) pass.getClass().getMethod("isTranslucent").invoke(pass);
    }

    private static void deleteAll(Map<Object, Object> programs) {
        for (Object program : programs.values()) {
            if (program != OWN_PROGRAM) {
                try {
                    delete(program);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    LOGGER.warn("Deleting a Sodium chunk program variant failed: {}", e.toString());
                }
            }
        }
        programs.clear();
    }

    private static void delete(Object program) throws ReflectiveOperationException {
        program.getClass().getMethod("delete").invoke(program);
    }

    private static Method findMethod(Class<?> type, String name, int parameters) throws NoSuchMethodException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == parameters) {
                    method.setAccessible(true);
                    return method;
                }
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }

    /** Sodium's BlockRenderer.vertices and the ChunkVertexEncoder.Vertex fields the snow tags need. */
    private static final class VertexFields {
        final Field vertices;
        final Field x;
        final Field y;
        final Field z;
        final Field color;

        VertexFields(Class<?> blockRenderer) throws ReflectiveOperationException {
            vertices = blockRenderer.getDeclaredField("vertices");
            vertices.setAccessible(true);
            Class<?> vertex = vertices.getType().getComponentType();
            if (vertex == null) {
                throw new NoSuchFieldException(blockRenderer.getName() + ".vertices is no longer an array");
            }
            x = vertex.getField("x");
            y = vertex.getField("y");
            z = vertex.getField("z");
            color = vertex.getField("color");
        }
    }
}
