package cc.recte.forge.mixin.module.misc;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Custom Chat times its entry animation in ticks and needs the partial tick, which 1.8.9 keeps private. */
@Mixin(Minecraft.class)
public interface MinecraftTimerAccessor {
    @Accessor("timer")
    Timer recte$misc$timer();
}
