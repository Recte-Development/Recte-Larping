package cc.recte.fabric.mixin.module.misc;

import cc.recte.fabric.misc.ChatRendering;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom Chat: while a chat message wraps in Inter, vanilla's wrapping measures with Inter's widths. */
@Mixin(ComponentRenderUtils.class)
public abstract class ComponentRenderUtilsMixin {
    @WrapOperation(method = "wrapComponents", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;getSplitter()Lnet/minecraft/client/StringSplitter;"))
    private static StringSplitter recte$misc$splitter(Font font, Operation<StringSplitter> original) {
        return ChatRendering.splitter(original.call(font));
    }
}
