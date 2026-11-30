package cc.recte.fabric.camera;

import cc.recte.module.impl.camera.CameraView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;

public final class FabricCameraView implements CameraView {
    @Override
    public Object level() {
        return Minecraft.getInstance().level;
    }

    @Override
    public Object player() {
        return Minecraft.getInstance().player;
    }

    @Override
    public boolean canZoom() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return minecraft.level != null && player != null && player.isAlive() && !player.isSleeping()
                && !player.isScoping() && minecraft.screen == null && minecraft.getOverlay() == null
                && minecraft.isWindowActive();
    }

    @Override
    public String singleplayerWorld() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        // The root path ends in "/.", which normalize drops, leaving the save folder.
        return server == null ? null : String.valueOf(server.getWorldPath(LevelResource.ROOT).normalize().getFileName());
    }
}
