package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.CryptoPets;
import cc.recte.module.impl.Pets;
import cc.recte.module.impl.cosmetic.BlockClip;
import cc.recte.module.impl.cosmetic.CoinRing;
import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.CryptoCoin;
import cc.recte.module.impl.cosmetic.PetCompanion;
import cc.recte.module.impl.cosmetic.PetMeshes;
import cc.recte.module.impl.cosmetic.PetStyle;
import cc.recte.module.impl.cosmetic.QuadSink;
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
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.joml.Vector4f;

import java.util.Locale;

/**
 * Cosmetics that live in the world rather than on a model, drawn at the end of the main world pass: depth tested
 * against the scene, before particles and the hand. Vertices are relative to the camera.
 */
public final class CosmeticWorldPass {
    private static final RenderType[] COINS = new RenderType[CryptoCoin.values().length];
    private static final RenderType SAHUR = CosmeticRenderTypes.textured("sahur",
            Identifier.fromNamespaceAndPath(Recte.MOD_ID, "cosmetics/pets/sahur/albedo.png"));
    private static final Identifier EFFECTS_ATLAS = Identifier.fromNamespaceAndPath(Recte.MOD_ID, Mesh.ATLAS);
    private static final RenderType SPARKS = CosmeticRenderTypes.sprites("sparks", EFFECTS_ATLAS,
            CosmeticBlend.TRANSLUCENT);
    private static final RenderType SPARK_GLOW = CosmeticRenderTypes.sprites("spark_glow", EFFECTS_ATLAS,
            CosmeticBlend.ADDITIVE);
    /** Stand in for the reference's bloom pass, which Recte does not have. */
    private static final float GLOW_SPREAD = 1.5f;
    private static final float GLOW_OPACITY = 0.55f;
    /** The level pass's view rotation and projection, for placing the pet's speech bubble on screen. */
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f PROJECTION = new Matrix4f();

    static {
        for (CryptoCoin coin : CryptoCoin.values()) {
            COINS[coin.ordinal()] = CosmeticRenderTypes.textured("coin_" + coin.name().toLowerCase(Locale.ROOT),
                    Identifier.fromNamespaceAndPath(Recte.MOD_ID, coin.texture()));
        }
    }

    private CosmeticWorldPass() {
    }

    /** Once, when the client starts. */
    public static void register() {
        WorldRenderEvents.END_MAIN.register(CosmeticWorldPass::render);
    }

    /** At the start of the level pass, with the matrices it draws with. */
    public static void captureMatrices(Matrix4fc view, Matrix4fc projection) {
        VIEW.set(view);
        PROJECTION.set(projection);
    }

    private static void render(WorldRenderContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return;
        }
        CharacterView.draw(context.consumers(), minecraft.gameRenderer.getMainCamera().position());
        CryptoPets coins = Recte.modules().get(CryptoPets.class);
        Pets pets = Recte.modules().get(Pets.class);
        if (!coins.isEnabled() && !pets.isEnabled()) {
            return;
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = player.getEyePosition(partialTick);
        BlockClip blocks = (fromX, fromY, fromZ, toX, toY, toZ, liquids, hit) -> {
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
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 position = camera.position();
        Vector3fc left = camera.leftVector();
        Vector3fc up = camera.upVector();
        float[] right = {-left.x(), -left.y(), -left.z()};
        float[] upward = {up.x(), up.y(), up.z()};
        MultiBufferSource buffers = context.consumers();

        if (coins.isEnabled() && coins.update(partialTick, level, eye.x, eye.y, eye.z, player.swinging,
                player.swingTime, firstPerson, blocks)) {
            CoinRing ring = coins.ring();
            for (CryptoCoin kind : CryptoCoin.values()) {
                if (ring.shows(kind)) {
                    ring.emitCoins(kind, PetMeshes.coin(), textured(buffers.getBuffer(COINS[kind.ordinal()])),
                            position.x, position.y, position.z);
                }
            }
            ring.emitShadows(colored(buffers.getBuffer(CosmeticRenderTypes.of(CosmeticBlend.TRANSLUCENT))),
                    position.x, position.y, position.z);
            if (ring.hasSparks()) {
                ring.emitSparks(textured(buffers.getBuffer(SPARKS)), position.x, position.y, position.z, right,
                        upward, coins.coinSize(), 1, 1);
                ring.emitSparks(textured(buffers.getBuffer(SPARK_GLOW)), position.x, position.y, position.z, right,
                        upward, coins.coinSize(), GLOW_SPREAD, GLOW_OPACITY);
            }
        }

        if (pets.isEnabled()) {
            PetCompanion.Scene scene = new PetCompanion.Scene();
            scene.level = level;
            scene.player = player;
            scene.eyeX = eye.x;
            scene.eyeY = eye.y;
            scene.eyeZ = eye.z;
            Vec3 motion = player.getDeltaMovement();
            scene.motionX = motion.x;
            scene.motionY = motion.y;
            scene.motionZ = motion.z;
            scene.viewYaw = Math.toRadians(player.getViewYRot(partialTick));
            Vec3 look = player.getViewVector(partialTick);
            scene.lookX = look.x;
            scene.lookY = look.y;
            scene.lookZ = look.z;
            HitResult target = minecraft.hitResult;
            Vec3 aim = target != null && target.getType() != HitResult.Type.MISS ? target.getLocation()
                    : eye.add(look.scale(6));
            scene.targetX = aim.x;
            scene.targetY = aim.y;
            scene.targetZ = aim.z;
            scene.usingOrAttacking = minecraft.options.keyUse.isDown() || minecraft.options.keyAttack.isDown();
            scene.hurtTime = player.hurtTime;
            scene.swinging = player.swinging;
            scene.swingTime = player.swingTime;
            scene.firstPerson = firstPerson;
            scene.blocks = blocks;
            if (pets.update(partialTick, scene)) {
                drawPet(pets, buffers, position, right, upward);
            }
        }
    }

    private static void drawPet(Pets pets, MultiBufferSource buffers, Vec3 camera, float[] right, float[] up) {
        PetCompanion pet = pets.companion();
        pet.emitShadow(colored(buffers.getBuffer(CosmeticRenderTypes.of(CosmeticBlend.TRANSLUCENT))),
                camera.x, camera.y, camera.z);
        double strength = pets.glowStrength();
        boolean sahur = pets.style() == PetStyle.SAHUR;
        if (sahur) {
            pet.emitSahur(PetMeshes.sahur(), textured(buffers.getBuffer(SAHUR)), camera.x, camera.y, camera.z);
        } else {
            pet.emitShapes(colored(buffers.getBuffer(CosmeticRenderTypes.of(CosmeticBlend.TRANSLUCENT))),
                    camera.x, camera.y, camera.z, false, pets.finish(), pets.body(), pets.glow(), strength);
        }
        if (pet.hasSparks()) {
            pet.emitSparks(textured(buffers.getBuffer(SPARKS)), camera.x, camera.y, camera.z, right, up,
                    (float) strength, 1, 1);
        }
        if (strength > 0) {
            if (!sahur) {
                pet.emitShapes(colored(buffers.getBuffer(CosmeticRenderTypes.of(CosmeticBlend.ADDITIVE))),
                        camera.x, camera.y, camera.z, true, pets.finish(), pets.body(), pets.glow(), strength);
            }
            if (pet.hasSparks()) {
                pet.emitSparks(textured(buffers.getBuffer(SPARK_GLOW)), camera.x, camera.y, camera.z, right, up,
                        (float) strength, GLOW_SPREAD, GLOW_OPACITY);
            }
        }
        Vector4f clip = new Vector4f((float) (pet.labelX() - camera.x), (float) (pet.labelY() - camera.y),
                (float) (pet.labelZ() - camera.z), 1).mul(VIEW).mul(PROJECTION);
        boolean visible = clip.w > 1e-4f && Math.abs(clip.x) <= clip.w && Math.abs(clip.y) <= clip.w
                && Math.abs(clip.z) <= clip.w;
        pets.label(visible, clip.x / clip.w, clip.y / clip.w);
    }

    private static QuadSink colored(VertexConsumer buffer) {
        return (x, y, z, u, v, argb) -> buffer.addVertex(x, y, z).setColor(argb);
    }

    private static QuadSink textured(VertexConsumer buffer) {
        return (x, y, z, u, v, argb) -> buffer.addVertex(x, y, z).setUv(u, v).setColor(argb);
    }
}
