package cc.recte.fabric.world2;

import cc.recte.module.impl.world2.EnderPearls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class FabricEnderPearls implements EnderPearls {
    @Override
    public void collect(List<Pearl> out) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof ThrownEnderpearl && !entity.isRemoved()) {
                Vec3 position = entity.position();
                out.add(new Pearl(entity, entity.getId(), position.x, position.y, position.z));
            }
        }
    }
}
