package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.CryptoPets;
import cc.recte.module.impl.cosmetic.CoinRing;
import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.CryptoCoin;
import cc.recte.module.impl.cosmetic.PetMeshes;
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
    private static final ResourceLocation EFFECTS_ATLAS = new ResourceLocation(Recte.MOD_ID, Mesh.ATLAS);
    /** Stands in for the reference's bloom pass, which Recte does not have. */
    private static final float GLOW_SPREAD = 1.5f;
    private static final float GLOW_OPACITY = 0.55f;

    static {
        for (CryptoCoin coin : CryptoCoin.values()) {
            COINS[coin.ordinal()] = new ResourceLocation(Recte.MOD_ID, coin.texture());
        }
    }

    private CosmeticWorldPass() {
    }

    public static void render(float partialTicks) {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.thePlayer;
        WorldClient world = minecraft.theWorld;
        if (player == null || world == null) {
            return;
        }
        CryptoPets coins = Recte.modules().get(CryptoPets.class);
        if (!coins.isEnabled()) {
            return;
        }
        Vec3 eye = player.getPositionEyes(partialTicks);
        CoinRing.Blocks blocks = (fromX, fromY, fromZ, toX, toY, toZ, liquids, hit) -> {
            MovingObjectPosition result = world.rayTraceBlocks(new Vec3(fromX, fromY, fromZ), new Vec3(toX, toY, toZ),
                    liquids, true, false);
            if (result == null || result.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
                return false;
            }
            hit[0] = result.hitVec.xCoord;
            hit[1] = result.hitVec.yCoord;
            hit[2] = result.hitVec.zCoord;
            return true;
        };
        boolean firstPerson = minecraft.gameSettings.thirdPersonView == 0;
        if (!coins.update(partialTicks, world, eye.xCoord, eye.yCoord, eye.zCoord, player.isSwingInProgress,
                player.swingProgressInt, firstPerson, blocks)) {
            return;
        }
        RenderManager renderManager = minecraft.getRenderManager();
        double cameraX = renderManager.viewerPosX;
        double cameraY = renderManager.viewerPosY;
        double cameraZ = renderManager.viewerPosZ;
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        GlStateManager.disableFog();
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
            float[] right = new float[3];
            float[] up = new float[3];
            GlQuads.cameraAxes(right, up);
            GlQuads.drawSprites(EFFECTS_ATLAS, CosmeticBlend.TRANSLUCENT, sink -> ring.emitSparks(sink,
                    cameraX, cameraY, cameraZ, right, up, coins.coinSize(), 1, 1));
            GlQuads.drawSprites(EFFECTS_ATLAS, CosmeticBlend.ADDITIVE, sink -> ring.emitSparks(sink,
                    cameraX, cameraY, cameraZ, right, up, coins.coinSize(), GLOW_SPREAD, GLOW_OPACITY));
        }
        GlStateManager.enableCull();
        if (fog) {
            GlStateManager.enableFog();
        }
    }
}
