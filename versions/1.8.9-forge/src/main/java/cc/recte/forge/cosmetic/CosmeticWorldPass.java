package cc.recte.forge.cosmetic;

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
import cc.recte.module.impl.effect.Mesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Cosmetics that live in the world rather than on a model, drawn where Forge posts its last world render event:
 * after the world and translucent blocks, before the hand. Vertices are relative to the camera.
 */
public final class CosmeticWorldPass {
    private static final ResourceLocation[] COINS = new ResourceLocation[CryptoCoin.values().length];
    private static final ResourceLocation SAHUR = new ResourceLocation(Recte.MOD_ID, "cosmetics/pets/sahur/albedo.png");
    private static final ResourceLocation EFFECTS_ATLAS = new ResourceLocation(Recte.MOD_ID, Mesh.ATLAS);
    /** Stand in for the reference's bloom pass, which Recte does not have. */
    private static final float GLOW_SPREAD = 1.5f;
    private static final float GLOW_OPACITY = 0.55f;

    static {
        for (CryptoCoin coin : CryptoCoin.values()) {
            COINS[coin.ordinal()] = new ResourceLocation(Recte.MOD_ID, coin.texture());
        }
    }

    /** The camera transform of the world pass in progress, column-major; null before the first one. */
    private static float[] view;

    private CosmeticWorldPass() {
    }

    /** Once the camera is set up for a world pass, before anything is drawn in it. */
    public static void captureView(float partialTicks) {
        view = GlQuads.modelView();
        CharacterView.pose(partialTicks);
    }

    static float[] view() {
        return view;
    }

    public static void render(float partialTicks) {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.thePlayer;
        WorldClient world = minecraft.theWorld;
        if (player == null || world == null) {
            return;
        }
        RenderManager renderManager = minecraft.getRenderManager();
        double cameraX = renderManager.viewerPosX;
        double cameraY = renderManager.viewerPosY;
        double cameraZ = renderManager.viewerPosZ;
        CharacterView.draw(cameraX, cameraY, cameraZ, partialTicks);
        CryptoPets coins = Recte.modules().get(CryptoPets.class);
        Pets pets = Recte.modules().get(Pets.class);
        if (!coins.isEnabled() && !pets.isEnabled()) {
            return;
        }
        Vec3 eye = player.getPositionEyes(partialTicks);
        BlockClip blocks = (fromX, fromY, fromZ, toX, toY, toZ, liquids, hit) -> {
            MovingObjectPosition result = world.rayTraceBlocks(new Vec3(fromX, fromY, fromZ),
                    new Vec3(toX, toY, toZ), liquids, true, false);
            if (result == null || result.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
                return false;
            }
            hit[0] = result.hitVec.xCoord;
            hit[1] = result.hitVec.yCoord;
            hit[2] = result.hitVec.zCoord;
            return true;
        };
        boolean firstPerson = minecraft.gameSettings.thirdPersonView == 0;
        float[] right = new float[3];
        float[] up = new float[3];
        GlQuads.cameraAxes(right, up);
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        GlStateManager.disableFog();

        if (coins.isEnabled() && coins.update(partialTicks, world, eye.xCoord, eye.yCoord, eye.zCoord,
                player.isSwingInProgress, player.swingProgressInt, firstPerson, blocks)) {
            CoinRing ring = coins.ring();
            for (CryptoCoin kind : CryptoCoin.values()) {
                if (ring.shows(kind)) {
                    GlQuads.drawTextured(COINS[kind.ordinal()],
                            sink -> ring.emitCoins(kind, PetMeshes.coin(), sink, cameraX, cameraY, cameraZ));
                }
            }
            GlStateManager.disableCull();
            GlQuads.draw(CosmeticBlend.TRANSLUCENT, sink -> ring.emitShadows(sink, cameraX, cameraY, cameraZ));
            if (ring.hasSparks()) {
                GlQuads.drawSprites(EFFECTS_ATLAS, CosmeticBlend.TRANSLUCENT, sink -> ring.emitSparks(sink,
                        cameraX, cameraY, cameraZ, right, up, coins.coinSize(), 1, 1));
                GlQuads.drawSprites(EFFECTS_ATLAS, CosmeticBlend.ADDITIVE, sink -> ring.emitSparks(sink,
                        cameraX, cameraY, cameraZ, right, up, coins.coinSize(), GLOW_SPREAD, GLOW_OPACITY));
            }
        }

        if (pets.isEnabled()) {
            PetCompanion.Scene scene = new PetCompanion.Scene();
            scene.level = world;
            scene.player = player;
            scene.eyeX = eye.xCoord;
            scene.eyeY = eye.yCoord;
            scene.eyeZ = eye.zCoord;
            scene.motionX = player.motionX;
            scene.motionY = player.motionY;
            scene.motionZ = player.motionZ;
            scene.viewYaw = Math.toRadians(player.prevRotationYawHead
                    + (player.rotationYawHead - player.prevRotationYawHead) * partialTicks);
            Vec3 look = player.getLook(partialTicks);
            scene.lookX = look.xCoord;
            scene.lookY = look.yCoord;
            scene.lookZ = look.zCoord;
            MovingObjectPosition target = minecraft.objectMouseOver;
            Vec3 aim = target != null && target.typeOfHit != MovingObjectPosition.MovingObjectType.MISS
                    && target.hitVec != null ? target.hitVec
                    : eye.addVector(look.xCoord * 6, look.yCoord * 6, look.zCoord * 6);
            scene.targetX = aim.xCoord;
            scene.targetY = aim.yCoord;
            scene.targetZ = aim.zCoord;
            scene.usingOrAttacking = minecraft.gameSettings.keyBindUseItem.isKeyDown()
                    || minecraft.gameSettings.keyBindAttack.isKeyDown();
            scene.hurtTime = player.hurtTime;
            scene.swinging = player.isSwingInProgress;
            scene.swingTime = player.swingProgressInt;
            scene.firstPerson = firstPerson;
            scene.blocks = blocks;
            if (pets.update(partialTicks, scene)) {
                drawPet(pets, cameraX, cameraY, cameraZ, right, up);
            }
        }

        GlStateManager.enableCull();
        if (fog) {
            GlStateManager.enableFog();
        }
    }

    private static void drawPet(Pets pets, double cameraX, double cameraY, double cameraZ, float[] right,
            float[] up) {
        PetCompanion pet = pets.companion();
        GlStateManager.disableCull();
        GlQuads.draw(CosmeticBlend.TRANSLUCENT, sink -> pet.emitShadow(sink, cameraX, cameraY, cameraZ));
        float strength = (float) pets.glowStrength();
        boolean sahur = pets.style() == PetStyle.SAHUR;
        if (sahur) {
            GlQuads.drawTextured(SAHUR, sink -> pet.emitSahur(PetMeshes.sahur(), sink, cameraX, cameraY, cameraZ));
        } else {
            GlQuads.draw(CosmeticBlend.TRANSLUCENT, sink -> pet.emitShapes(sink, cameraX, cameraY, cameraZ, false,
                    pets.finish(), pets.body(), pets.glow(), strength));
        }
        if (pet.hasSparks()) {
            GlQuads.drawSprites(EFFECTS_ATLAS, CosmeticBlend.TRANSLUCENT, sink -> pet.emitSparks(sink,
                    cameraX, cameraY, cameraZ, right, up, strength, 1, 1));
        }
        if (strength > 0) {
            if (!sahur) {
                GlQuads.draw(CosmeticBlend.ADDITIVE, sink -> pet.emitShapes(sink, cameraX, cameraY, cameraZ, true,
                        pets.finish(), pets.body(), pets.glow(), strength));
            }
            if (pet.hasSparks()) {
                GlQuads.drawSprites(EFFECTS_ATLAS, CosmeticBlend.ADDITIVE, sink -> pet.emitSparks(sink,
                        cameraX, cameraY, cameraZ, right, up, strength, GLOW_SPREAD, GLOW_OPACITY));
            }
        }
        float[] ndc = new float[2];
        boolean visible = GlQuads.project((float) (pet.labelX() - cameraX), (float) (pet.labelY() - cameraY),
                (float) (pet.labelZ() - cameraZ), ndc);
        pets.label(visible, ndc[0], ndc[1]);
    }
}
