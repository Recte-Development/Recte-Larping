package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.fabric.mixin.module.cosmetic.ModelPartAccessor;
import cc.recte.module.impl.BoobsAndButt;
import cc.recte.module.impl.cosmetic.ButtShape;
import cc.recte.module.impl.cosmetic.ChestShape;
import cc.recte.module.impl.cosmetic.JigglePhysics;
import cc.recte.module.impl.cosmetic.ShapeCube;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Boobs and Butt module's shapes on one tagged player model. They are parts added under the model's body (the
 * jacket breasts under the jacket), so they follow its pose and draw in the model's own pass: its texture, render
 * type, light, hurt tint and outline, or the armor's dye, trims and glint. Built on first use and posed from the
 * render state on every pose; vanilla's pose reset skips added parts, so every changed value is set each time.
 */
public final class BodyShapes {
    private static final Logger LOGGER = LogManager.getLogger(BodyShapes.class);

    /** Which of the player renderer's models it is, and so what it carries. */
    public enum Kind {
        SKIN, CHESTPLATE, LEGGINGS
    }

    private final PlayerModel model;
    private final ModelPart[] carrierParts;
    private final ChestShape.Carrier[] carriers;
    private final ButtShape.Profile[] profiles;
    private final ModelPart[] chestGroups;
    private final List<ModelPart> breasts = new ArrayList<>();
    private ChestShape chest;
    private ModelPart buttGroup;
    /** Right then left cheek of each profile. */
    private ModelPart[] cheeks;
    private boolean failed;

    private BodyShapes(PlayerModel model, Kind kind) {
        this.model = model;
        switch (kind) {
            case SKIN:
                carrierParts = new ModelPart[] {model.body, model.jacket};
                carriers = new ChestShape.Carrier[] {ChestShape.Carrier.SKIN, ChestShape.Carrier.JACKET};
                profiles = new ButtShape.Profile[] {ButtShape.Profile.SKIN, ButtShape.Profile.PANTS};
                break;
            case CHESTPLATE:
                carrierParts = new ModelPart[] {model.body};
                carriers = new ChestShape.Carrier[] {ChestShape.Carrier.CHESTPLATE};
                profiles = new ButtShape.Profile[] {ButtShape.Profile.CHESTPLATE};
                break;
            case LEGGINGS:
                carrierParts = new ModelPart[0];
                carriers = new ChestShape.Carrier[0];
                profiles = new ButtShape.Profile[] {ButtShape.Profile.LEGGINGS};
                break;
            default:
                throw new IllegalArgumentException(kind.name());
        }
        chestGroups = new ModelPart[carrierParts.length];
    }

    /** Tags a model the player renderer uses; anything but a player model is left alone. */
    public static void tag(Object model, Kind kind) {
        if (model instanceof ShapedModel shaped) {
            shaped.recte$cosmetics$tagShapes(kind);
        }
    }

    /**
     * One avatar's sizes and jiggle for its render state, and its cape raised clear of the butt. Render states are
     * new each frame, so a state left alone keeps the shapes hidden.
     */
    public static void extract(Avatar avatar, AvatarRenderState state, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !(avatar instanceof Player)) {
            return;
        }
        BoobsAndButt module = Recte.modules().get(BoobsAndButt.class);
        boolean self = avatar == minecraft.player;
        float boobs = module.boobsSize(self, avatar.isSpectator());
        float butt = module.buttSize(self, avatar.isSpectator());
        if (boobs <= 0f && butt <= 0f) {
            return;
        }
        ShapedAvatar shaped = (ShapedAvatar) state;
        shaped.recte$cosmetics$setSizes(boobs, butt);
        float[] motion = shaped.recte$cosmetics$motion();
        float jiggle = module.jiggleStrength();
        if (jiggle > 0f) {
            JigglePhysics physics = module.physics(avatar);
            physics.update(avatar.tickCount, avatar.getX() - avatar.xo, avatar.getY() - avatar.yo,
                    avatar.getZ() - avatar.zo, avatar.yBodyRot, avatar.walkAnimation.speed(),
                    avatar.walkAnimation.position(), avatar.isCrouching(), avatar.hurtTime);
            physics.sample(partialTick, jiggle, motion);
        }
        if (butt > 0f && state.showCape) {
            // The cape layer hangs the cape 0.85 pixels higher and 1.1 further back over a chest item.
            boolean chestItem = !state.chestEquipment.isEmpty();
            float need = ButtShape.capeClearance(butt, chestItem, !state.legsEquipment.isEmpty(), motion,
                    state.walkAnimationPos, state.walkAnimationSpeed, chestItem ? -0.85f : 0f,
                    chestItem ? 3.1f : 2f);
            // The cape model pitches by 6 + lean / 2 + flap degrees.
            float lean = 2f * (need - 6f - state.capeFlap);
            if (lean > state.capeLean) {
                state.capeLean = Math.min(150f, lean);
            }
        }
    }

    /**
     * Poses a tagged model's shapes for the render state, at the end of its setupAnim, and returns the model's
     * shapes: null until they are first needed.
     */
    public static BodyShapes pose(PlayerModel model, BodyShapes shapes, Kind kind, AvatarRenderState state) {
        ShapedAvatar shaped = (ShapedAvatar) state;
        float boobs = shaped.recte$cosmetics$boobs();
        float butt = shaped.recte$cosmetics$butt();
        if (shapes == null) {
            if (boobs <= 0f && butt <= 0f) {
                return null;
            }
            shapes = new BodyShapes(model, kind);
        }
        if (shapes.failed) {
            return shapes;
        }
        try {
            shapes.update(boobs, butt, shaped.recte$cosmetics$motion());
        } catch (RuntimeException e) {
            // Another mod may have rebuilt the model's parts in a way they cannot be added to.
            shapes.hide();
            shapes.failed = true;
            LOGGER.error("Boobs and butt unavailable on this " + kind.name().toLowerCase(Locale.ROOT)
                    + " model; it stays flat", e);
        }
        return shapes;
    }

    private void update(float boobs, float butt, float[] motion) {
        boolean chestShown = carriers.length > 0 && boobs > 0f;
        if (chestShown && (chest == null || chest.size != boobs)) {
            buildChest(boobs);
        }
        float chestY = ChestShape.offsetY(motion);
        for (ModelPart group : chestGroups) {
            if (group != null) {
                group.visible = chestShown;
                group.y = chestY;
            }
        }
        if (chest != null) {
            float pitch = chest.pitch(motion);
            for (ModelPart breast : breasts) {
                breast.xRot = pitch;
            }
        }
        boolean buttShown = profiles.length > 0 && butt > 0f;
        if (buttShown && buttGroup == null) {
            buildButt();
        }
        if (buttGroup == null) {
            return;
        }
        buttGroup.visible = buttShown;
        if (!buttShown) {
            return;
        }
        buttGroup.y = ButtShape.offsetY(motion);
        buttGroup.z = ButtShape.offsetZ(motion, butt);
        float scale = ButtShape.scale(butt);
        for (int i = 0; i < cheeks.length; i++) {
            ModelPart cheek = cheeks[i];
            boolean right = i % 2 == 0;
            cheek.xScale = scale;
            cheek.yScale = scale;
            cheek.zScale = scale;
            cheek.xRot = ButtShape.pitch(motion, (right ? model.rightLeg : model.leftLeg).xRot);
            if (profiles[i / 2] == ButtShape.Profile.PANTS) {
                cheek.visible = (right ? model.rightPants : model.leftPants).visible;
            }
        }
    }

    /** The chest's depth and texture layout change with its size, so a new size replaces its parts. */
    private void buildChest(float size) {
        chest = new ChestShape(size);
        breasts.clear();
        for (int i = 0; i < carriers.length; i++) {
            List<ChestShape.Breast> shapes = chest.breasts(carriers[i]);
            Map<String, ModelPart> parts = new LinkedHashMap<>();
            for (int b = 0; b < shapes.size(); b++) {
                ChestShape.Breast shape = shapes.get(b);
                ModelPart breast = part(shape.cubes, new PartPose(0f, ChestShape.PIVOT_Y, ChestShape.PIVOT_Z,
                        -chest.tilt, shape.yaw, 0f, 1f, 1f, chest.depthScale));
                parts.put(shapes.size() == 1 ? "plate" : b == 0 ? "right" : "left", breast);
                breasts.add(breast);
            }
            ModelPart group = new ModelPart(List.of(), parts);
            group.visible = false;
            children(carrierParts[i]).put("recte_boobs", group);
            chestGroups[i] = group;
        }
    }

    /** The butt keeps its parts at every size and scales them. */
    private void buildButt() {
        Map<String, ModelPart> parts = new LinkedHashMap<>();
        cheeks = new ModelPart[profiles.length * 2];
        float scale = ButtShape.scale(1f);
        for (int p = 0; p < profiles.length; p++) {
            for (int side = 0; side < 2; side++) {
                boolean right = side == 0;
                ModelPart cheek = part(ButtShape.cheek(profiles[p], right), new PartPose(0f, ButtShape.PIVOT_Y,
                        ButtShape.PIVOT_Z, 0f, right ? -ButtShape.YAW : ButtShape.YAW, 0f, scale, scale, scale));
                parts.put(profiles[p].name().toLowerCase(Locale.ROOT) + (right ? "_right" : "_left"), cheek);
                cheeks[p * 2 + side] = cheek;
            }
        }
        buttGroup = new ModelPart(List.of(), parts);
        buttGroup.visible = false;
        children(model.body).put("recte_butt", buttGroup);
    }

    private void hide() {
        for (ModelPart group : chestGroups) {
            if (group != null) {
                group.visible = false;
            }
        }
        if (buttGroup != null) {
            buttGroup.visible = false;
        }
    }

    private static ModelPart part(List<ShapeCube> cubes, PartPose pose) {
        List<ModelPart.Cube> built = new ArrayList<>(cubes.size());
        for (ShapeCube cube : cubes) {
            EnumSet<Direction> faces = EnumSet.noneOf(Direction.class);
            for (ShapeCube.Face face : cube.faces) {
                faces.add(Direction.valueOf(face.name()));
            }
            built.add(new ModelPart.Cube(cube.u, cube.v, cube.x, cube.y, cube.z, cube.width, cube.height,
                    cube.depth, cube.grow, cube.grow, cube.grow, false, cube.textureWidth, cube.textureHeight,
                    faces));
        }
        ModelPart part = new ModelPart(built, Map.of());
        part.setInitialPose(pose);
        part.loadPose(pose);
        return part;
    }

    private static Map<String, ModelPart> children(ModelPart part) {
        return ((ModelPartAccessor) (Object) part).recte$cosmetics$children();
    }
}
