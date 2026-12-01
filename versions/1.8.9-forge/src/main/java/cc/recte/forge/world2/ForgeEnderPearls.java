package cc.recte.forge.world2;

import cc.recte.module.impl.world2.EnderPearls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;

import java.util.List;

public final class ForgeEnderPearls implements EnderPearls {
    @Override
    public void collect(List<Pearl> out) {
        WorldClient world = Minecraft.getMinecraft().theWorld;
        if (world == null) {
            return;
        }
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof EntityEnderPearl && !entity.isDead) {
                out.add(new Pearl(entity, entity.getEntityId(), entity.posX, entity.posY, entity.posZ));
            }
        }
    }
}
