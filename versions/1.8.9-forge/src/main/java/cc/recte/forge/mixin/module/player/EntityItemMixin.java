package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.player.DroppedItem;
import cc.recte.module.impl.player.DroppedItemMotion;
import net.minecraft.entity.item.EntityItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityItem.class)
public abstract class EntityItemMixin implements DroppedItem {
    @Unique
    private DroppedItemMotion recte$player$droppedItemMotion;

    @Override
    public DroppedItemMotion recte$player$motion() {
        if (recte$player$droppedItemMotion == null) {
            recte$player$droppedItemMotion = new DroppedItemMotion();
        }
        return recte$player$droppedItemMotion;
    }
}
