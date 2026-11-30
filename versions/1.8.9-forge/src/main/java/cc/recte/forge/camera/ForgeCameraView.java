package cc.recte.forge.camera;

import cc.recte.module.impl.camera.CameraView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.server.integrated.IntegratedServer;
import org.lwjgl.opengl.Display;

/** 1.8.9 has no spyglass and no overlays besides screens, so only the player, screens and focus gate the zoom. */
public final class ForgeCameraView implements CameraView {
    @Override
    public Object level() {
        return Minecraft.getMinecraft().theWorld;
    }

    @Override
    public Object player() {
        return Minecraft.getMinecraft().thePlayer;
    }

    @Override
    public boolean canZoom() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.thePlayer;
        return mc.theWorld != null && player != null && player.isEntityAlive() && !player.isPlayerSleeping()
                && mc.currentScreen == null && Display.isActive();
    }

    @Override
    public String singleplayerWorld() {
        IntegratedServer server = Minecraft.getMinecraft().getIntegratedServer();
        return server == null ? null : server.getFolderName();
    }
}
