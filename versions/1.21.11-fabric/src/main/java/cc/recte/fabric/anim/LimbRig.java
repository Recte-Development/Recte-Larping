package cc.recte.fabric.anim;

import cc.recte.fabric.mixin.module.anim.ModelPartAccessor;
import cc.recte.module.impl.anim.ModelPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Elbows and knees for a player model. Each arm and leg, and its sleeve or pants, gets a copy cut at the elbow, 4
 * pixels below the shoulder pivot, or at the knee, 6 below the hip, whose lower half turns on a joint. While bent
 * the copies draw in place of the vanilla cubes; they keep the vanilla texture layout, so skins map as before.
 */
public final class LimbRig {
    private static final float ELBOW = 4f;
    private static final float KNEE = 6f;

    private final ModelPart[] limbs;
    private final ModelPart[] overlays;
    private final ModelPart[] uppers = new ModelPart[ModelPose.LIMBS];
    private final ModelPart[] joints = new ModelPart[ModelPose.LIMBS];
    private final ModelPart[] upperOverlays = new ModelPart[ModelPose.LIMBS];
    private final ModelPart[] lowerOverlays = new ModelPart[ModelPose.LIMBS];
    private final boolean[] limbsSkipped = new boolean[ModelPose.LIMBS];
    private final boolean[] overlaysSkipped = new boolean[ModelPose.LIMBS];
    private boolean bent;

    public LimbRig(PlayerModel model) {
        limbs = new ModelPart[] {model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
        overlays = new ModelPart[] {model.rightSleeve, model.leftSleeve, model.rightPants, model.leftPants};
        for (int limb = 0; limb < ModelPose.LIMBS; limb++) {
            Box box = Box.of(limbs[limb]);
            if (box == null) {
                continue;
            }
            float joint = limb < 2 ? ELBOW : KNEE;
            Map<String, ModelPart> upperChildren = new LinkedHashMap<>();
            Map<String, ModelPart> jointChildren = new LinkedHashMap<>();
            Box overlay = overlays[limb].getInitialPose().equals(PartPose.ZERO) ? Box.of(overlays[limb]) : null;
            if (overlay != null) {
                upperOverlays[limb] = new ModelPart(List.of(overlay.upper(joint)), new LinkedHashMap<>());
                lowerOverlays[limb] = new ModelPart(overlay.lower(joint), new LinkedHashMap<>());
                jointChildren.put("overlay", lowerOverlays[limb]);
            }
            joints[limb] = new ModelPart(box.lower(joint), jointChildren);
            joints[limb].setInitialPose(PartPose.offset(0f, joint, 0f));
            joints[limb].resetPose();
            upperChildren.put("joint", joints[limb]);
            if (overlay != null) {
                upperChildren.put("overlay", upperOverlays[limb]);
            }
            uppers[limb] = new ModelPart(List.of(box.upper(joint)), upperChildren);
            uppers[limb].visible = false;
            ((ModelPartAccessor) (Object) limbs[limb]).recte$anim$children().put("recte_bend", uppers[limb]);
        }
    }

    /** Draws the cut copies, each lower half turned by its angle, until {@link #straighten}. */
    public void bend(float[] bends) {
        for (int limb = 0; limb < ModelPose.LIMBS; limb++) {
            if (uppers[limb] == null) {
                continue;
            }
            if (!bent) {
                limbsSkipped[limb] = limbs[limb].skipDraw;
            }
            limbs[limb].skipDraw = true;
            uppers[limb].visible = true;
            joints[limb].xRot = bends[limb];
            if (upperOverlays[limb] != null) {
                if (!bent) {
                    overlaysSkipped[limb] = overlays[limb].skipDraw;
                }
                overlays[limb].skipDraw = true;
                upperOverlays[limb].visible = overlays[limb].visible;
                lowerOverlays[limb].visible = overlays[limb].visible;
            }
        }
        bent = true;
    }

    public void straighten() {
        if (!bent) {
            return;
        }
        for (int limb = 0; limb < ModelPose.LIMBS; limb++) {
            if (uppers[limb] != null) {
                limbs[limb].skipDraw = limbsSkipped[limb];
                uppers[limb].visible = false;
            }
            if (upperOverlays[limb] != null) {
                overlays[limb].skipDraw = overlaysSkipped[limb];
            }
        }
        bent = false;
    }

    /** Turns the held item's transform, already at the arm, around the elbow with the forearm. */
    public void followForearm(HumanoidArm arm, PoseStack poseStack) {
        ModelPart joint = joints[arm == HumanoidArm.RIGHT ? 0 : 1];
        if (bent && joint != null) {
            poseStack.translate(0f, ELBOW / 16f, 0f);
            poseStack.mulPose(Axis.XP.rotation(joint.xRot));
            poseStack.translate(0f, -ELBOW / 16f, 0f);
        }
    }

    /** A box-UV cube's parameters, read back from its polygons: vanilla cubes keep no texture offsets. */
    private static final class Box {
        private final int u;
        private final int v;
        private final float x;
        private final float y;
        private final float z;
        private final float width;
        private final float height;
        private final float depth;
        private final float growX;
        private final float growY;
        private final float growZ;
        private final boolean mirror;
        private final float textureWidth;
        private final float textureHeight;

        private Box(int u, int v, ModelPart.Cube cube, float growX, float growY, float growZ, boolean mirror,
                    float textureWidth, float textureHeight) {
            this.u = u;
            this.v = v;
            x = cube.minX;
            y = cube.minY;
            z = cube.minZ;
            width = cube.maxX - cube.minX;
            height = cube.maxY - cube.minY;
            depth = cube.maxZ - cube.minZ;
            this.growX = growX;
            this.growY = growY;
            this.growZ = growZ;
            this.mirror = mirror;
            this.textureWidth = textureWidth;
            this.textureHeight = textureHeight;
        }

        /** Null unless the part is one box with a size. */
        static Box of(ModelPart part) {
            List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) part).recte$anim$cubes();
            if (cubes.size() != 1) {
                return null;
            }
            ModelPart.Cube cube = cubes.get(0);
            if (!(cube.maxX > cube.minX && cube.maxY > cube.minY && cube.maxZ > cube.minZ)) {
                return null;
            }
            float minX = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            float minZ = Float.MAX_VALUE;
            float maxZ = -Float.MAX_VALUE;
            float minU = Float.MAX_VALUE;
            float minV = Float.MAX_VALUE;
            for (ModelPart.Polygon polygon : cube.polygons) {
                for (ModelPart.Vertex vertex : polygon.vertices()) {
                    minX = Math.min(minX, vertex.x());
                    maxX = Math.max(maxX, vertex.x());
                    minY = Math.min(minY, vertex.y());
                    maxY = Math.max(maxY, vertex.y());
                    minZ = Math.min(minZ, vertex.z());
                    maxZ = Math.max(maxZ, vertex.z());
                    minU = Math.min(minU, vertex.u());
                    minV = Math.min(minV, vertex.v());
                }
            }
            float pixelsPerU = 0f;
            float pixelsPerV = 0f;
            Boolean mirror = null;
            for (ModelPart.Polygon polygon : cube.polygons) {
                ModelPart.Vertex[] vertices = polygon.vertices();
                float lowU = Float.MAX_VALUE;
                float highU = -Float.MAX_VALUE;
                float lowV = Float.MAX_VALUE;
                float highV = -Float.MAX_VALUE;
                boolean top = true;
                boolean side = true;
                for (ModelPart.Vertex vertex : vertices) {
                    lowU = Math.min(lowU, vertex.u());
                    highU = Math.max(highU, vertex.u());
                    lowV = Math.min(lowV, vertex.v());
                    highV = Math.max(highV, vertex.v());
                    top &= Math.abs(vertex.y() - minY) < 1e-4f;
                    side &= Math.abs(vertex.x() - vertices[0].x()) < 1e-4f;
                }
                if (top && highU > lowU && highV > lowV) {
                    // The top face spans the box's width and depth of texture pixels.
                    pixelsPerU = (cube.maxX - cube.minX) / (highU - lowU);
                    pixelsPerV = (cube.maxZ - cube.minZ) / (highV - lowV);
                }
                if (side && Math.abs(lowU - minU) < 1e-5f) {
                    // Box UV starts its strip with the -x side; a mirrored box puts that face at +x.
                    mirror = Math.abs(vertices[0].x() - maxX) < 1e-4f;
                }
            }
            if (pixelsPerU <= 0f || pixelsPerV <= 0f || mirror == null) {
                return null;
            }
            float width = cube.maxX - cube.minX;
            float height = cube.maxY - cube.minY;
            float depth = cube.maxZ - cube.minZ;
            return new Box(Math.round(minU * pixelsPerU), Math.round(minV * pixelsPerV), cube,
                    (maxX - minX - width) / 2f, (maxY - minY - height) / 2f, (maxZ - minZ - depth) / 2f, mirror,
                    Math.round(pixelsPerU), Math.round(pixelsPerV));
        }

        ModelPart.Cube upper(float joint) {
            return cube(y, joint - y, 0, EnumSet.allOf(Direction.class));
        }

        /**
         * The rest of the box below a cut a pixel above the joint, so a bend opens no gap, in the joint's space.
         * Its sides read the texture rows below the cut; its end face, a second cube, the box's own.
         */
        List<ModelPart.Cube> lower(float joint) {
            float top = joint - 1f;
            float lowerHeight = y + height - top;
            return List.of(
                    cube(top - joint, lowerHeight, Math.round(top - y), EnumSet.complementOf(EnumSet.of(Direction.UP))),
                    cube(top - joint, lowerHeight, 0, EnumSet.of(Direction.UP)));
        }

        private ModelPart.Cube cube(float top, float cubeHeight, int rowShift, Set<Direction> faces) {
            return new ModelPart.Cube(u, v + rowShift, x, top, z, width, cubeHeight, depth, growX, growY, growZ,
                    mirror, textureWidth, textureHeight, faces);
        }
    }
}
