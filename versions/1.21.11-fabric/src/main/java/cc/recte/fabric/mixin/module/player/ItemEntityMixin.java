package cc.recte.fabric.mixin.module.player;

import cc.recte.module.impl.player.DroppedItem;
import cc.recte.module.impl.player.DroppedItemMotion;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin implements DroppedItem {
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
