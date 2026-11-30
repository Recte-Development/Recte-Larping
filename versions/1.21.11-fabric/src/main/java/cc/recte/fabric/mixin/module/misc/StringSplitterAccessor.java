package cc.recte.fabric.mixin.module.misc;

import net.minecraft.client.StringSplitter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The game font's widths, which Custom Chat's Inter wrapping falls back to for what Inter cannot show. */
@Mixin(StringSplitter.class)
public interface StringSplitterAccessor {
    @Accessor("widthProvider")
    StringSplitter.WidthProvider recte$misc$widthProvider();
}
