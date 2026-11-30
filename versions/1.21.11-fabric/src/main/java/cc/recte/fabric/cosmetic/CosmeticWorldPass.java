package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.CryptoPets;
import cc.recte.module.impl.cosmetic.CoinRing;
import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.CryptoCoin;
import cc.recte.module.impl.cosmetic.PetMeshes;
import cc.recte.module.impl.effect.Mesh;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Cosmetics that live in the world rather than on a model, drawn at the end of the main world pass: depth tested
 * against the scene, before particles and the hand. Vertices are relative to the camera.
 */
public final class CosmeticWorldPass {
    private static final RenderType[] COINS = new RenderType[CryptoCoin.values().length];
    private static final Identifier EFFECTS_ATLAS = Identifier.fromNamespaceAndPath(Recte.MOD_ID, Mesh.ATLAS);
    private static final RenderType SPARKS = CosmeticRenderTypes.sprites("sparks", EFFECTS_ATLAS,
            CosmeticBlend.TRANSLUCENT);
    private static final RenderType SPARK_GLOW = CosmeticRenderTypes.sprites("spark_glow", EFFECTS_ATLAS,
            CosmeticBlend.ADDITIVE);
    /** Stands in for the reference's bloom pass, which Recte does not have. */
    private static final float GLOW_SPREAD = 1.5f;
    private static final float GLOW_OPACITY = 0.55f;

    static {
        for (CryptoCoin coin : CryptoCoin.values()) {
            COINS[coin.ordinal()] = CosmeticRenderTypes.textured("coin_" + coin.name().toLowerCase(java.util.Locale.ROOT),
                    Identifier.fromNamespaceAndPath(Recte.MOD_ID, coin.texture()));
        }
    }

    private CosmeticWorldPass() {
    }

    /** Once, when the client starts. */
    public static void register() {
        WorldRenderEvents.END_MAIN.register(CosmeticWorldPass::render);
    }

    private static void render(WorldRenderContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return;
        }
        CryptoPets coins = Recte.modules().get(CryptoPets.class);
        if (!coins.isEnabled()) {
            return;
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = player.getEyePosition(partialTick);
        CoinRing.Blocks blocks = (fromX, fromY, fromZ, toX, toY, toZ, liquids, hit) -> {
            BlockHitResult result = level.clip(new ClipContext(new Vec3(fromX, fromY, fromZ), new Vec3(toX, toY, toZ),
                    ClipContext.Block.COLLIDER, liquids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, player));
            if (result.getType() != HitResult.Type.BLOCK) {
                return false;
            }
            hit[0] = result.getLocation().x;
            hit[1] = result.getLocation().y;
            hit[2] = result.getLocation().z;
            return true;
        };
        boolean firstPerson = minecraft.options.getCameraType().isFirstPerson();
        if (!coins.update(partialTick, level, eye.x, eye.y, eye.z, player.swinging, player.swingTime, firstPerson,
                blocks)) {
            return;
        }
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 position = camera.position();
        MultiBufferSource buffers = context.consumers();
        CoinRing ring = coins.ring();
        for (CryptoCoin kind : CryptoCoin.values()) {
            if (ring.shows(kind)) {
                VertexConsumer buffer = buffers.getBuffer(COINS[kind.ordinal()]);
                ring.emitCoins(kind, PetMeshes.coin(), (x, y, z, u, v, argb) -> buffer.addVertex(x, y, z)
                        .setUv(u, v).setColor(argb), position.x, position.y, position.z);
            }
        }
        VertexConsumer shadows = buffers.getBuffer(CosmeticRenderTypes.of(CosmeticBlend.TRANSLUCENT));
        ring.emitShadows((x, y, z, u, v, argb) -> shadows.addVertex(x, y, z).setColor(argb),
                position.x, position.y, position.z);
        if (ring.hasSparks()) {
            Vector3fc left = camera.leftVector();
            Vector3fc up = camera.upVector();
            float[] rightAxis = {-left.x(), -left.y(), -left.z()};
            float[] upAxis = {up.x(), up.y(), up.z()};
            VertexConsumer sparks = buffers.getBuffer(SPARKS);
            ring.emitSparks((x, y, z, u, v, argb) -> sparks.addVertex(x, y, z).setUv(u, v).setColor(argb),
                    position.x, position.y, position.z, rightAxis, upAxis, coins.coinSize(), 1, 1);
            VertexConsumer glow = buffers.getBuffer(SPARK_GLOW);
            ring.emitSparks((x, y, z, u, v, argb) -> glow.addVertex(x, y, z).setUv(u, v).setColor(argb),
                    position.x, position.y, position.z, rightAxis, upAxis, coins.coinSize(), GLOW_SPREAD,
                    GLOW_OPACITY);
        }
    }
}
