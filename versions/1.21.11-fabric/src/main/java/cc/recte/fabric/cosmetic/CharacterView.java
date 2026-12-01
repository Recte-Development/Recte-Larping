package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.PlayerModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The local player's body while Player Model shows a character in its place: the body goes invisible with its
 * armor and parrots (an elytra stays), the character is drawn at its feet in the world pass, and held items move to
 * the character's hands.
 */
public final class CharacterView {
    private static final RenderType SAHUR = CosmeticRenderTypes.textured("character_sahur",
            Identifier.fromNamespaceAndPath(Recte.MOD_ID, "cosmetics/pets/sahur/albedo.png"));
    private static AvatarRenderState owned;

    private CharacterView() {
    }

    /** After vanilla filled the local player's render state: hides the body and poses the character. */
    public static void replace(Avatar avatar, AvatarRenderState state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (avatar != minecraft.player) {
            return;
        }
        owned = null;
        PlayerModel model = Recte.modules().get(PlayerModel.class);
        if (!model.shows(minecraft.options.getCameraType().isFirstPerson())) {
            return;
        }
        state.isInvisible = true;
        state.isInvisibleToPlayer = true;
        state.headEquipment = ItemStack.EMPTY;
        state.legsEquipment = ItemStack.EMPTY;
        state.feetEquipment = ItemStack.EMPTY;
        if (!state.chestEquipment.has(DataComponents.GLIDER)) {
            state.chestEquipment = ItemStack.EMPTY;
        }
        state.parrotOnLeftShoulder = null;
        state.parrotOnRightShoulder = null;
        model.pose(state.walkAnimationPos, state.walkAnimationSpeed, state.isCrouching);
        owned = state;
    }

    public static boolean owns(EntityRenderState state) {
        return owned != null && owned == state && Recte.modules().get(PlayerModel.class).isPosed();
    }

    /**
     * Puts the item's grip on the character's hand. The layer frame is the vanilla body's, which has the
     * character's yaw; the second translate undoes the one vanilla makes after this call.
     */
    public static void toHand(AvatarRenderState state, HumanoidArm arm, PoseStack poseStack) {
        PlayerModel model = Recte.modules().get(PlayerModel.class);
        boolean right = arm == HumanoidArm.RIGHT;
        float[] hand = model.hand(right);
        float k = state.scale * 0.9375f;
        float crouch = model.isCrouching() ? state.scale * 0.125f : 0;
        poseStack.translate(hand[0] / k, 1.501f - (hand[1] + crouch) / k, -hand[2] / k);
        poseStack.translate((right ? 1 : -1) / 16f, -0.625f, 0.125f);
    }

    /** The character for this frame, relative to the camera, if it took the player's place. */
    static void draw(MultiBufferSource buffers, Vec3 camera) {
        AvatarRenderState state = owned;
        PlayerModel model = Recte.modules().get(PlayerModel.class);
        if (state == null || !model.isPosed()) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(SAHUR);
        model.emit((x, y, z, u, v, argb) -> buffer.addVertex(x, y, z).setUv(u, v).setColor(argb),
                state.x - camera.x, state.y - camera.y, state.z - camera.z, state.bodyRot);
        String timing = model.takeTiming();
        Minecraft minecraft = Minecraft.getInstance();
        if (timing != null && minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.literal(timing), true);
        }
    }
}
