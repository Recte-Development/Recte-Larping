package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.player.DroppedItem;
import cc.recte.module.impl.player.DroppedItemMotion;
import net.minecraft.entity.item.EntityItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityItem.class)
public abstract class EntityItemMixin implements DroppedItem {
    @Unique
    private DroppedItemMotion recte$droppedItemMotion;

    @Override
    public DroppedItemMotion recte$motion() {
        if (recte$droppedItemMotion == null) {
            recte$droppedItemMotion = new DroppedItemMotion();
        }
        return recte$droppedItemMotion;
    }
}
