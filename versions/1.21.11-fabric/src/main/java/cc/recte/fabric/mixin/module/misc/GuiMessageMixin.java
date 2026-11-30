package cc.recte.fabric.mixin.module.misc;

import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.misc.ChatEntry;
import cc.recte.theme.Theme;
import net.minecraft.client.GuiMessage;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.ArrayList;
import java.util.List;

/** Custom Chat: the timestamp and the repeat count, added as a message is wrapped into lines. */
@Mixin(GuiMessage.class)
public abstract class GuiMessageMixin {
    @ModifyArg(method = "splitLines", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"),
            index = 0)
    private FormattedText recte$misc$decorate(FormattedText content) {
        CustomChat chat = CustomChat.active();
        if (chat == null) {
            return content;
        }
        ChatEntry entry = chat.entry(this);
        String time = chat.timestamp(entry);
        String repeats = CustomChat.repeatSuffix(entry);
        if (time == null && repeats == null) {
            return content;
        }
        List<FormattedText> parts = new ArrayList<FormattedText>(3);
        if (time != null) {
            parts.add(FormattedText.of(time, Style.EMPTY.withColor(Theme.TEXT_SECONDARY & 0xFFFFFF)));
        }
        parts.add(content);
        if (repeats != null) {
            parts.add(FormattedText.of(repeats, Style.EMPTY.withColor(Theme.ACCENT & 0xFFFFFF)));
        }
        return FormattedText.composite(parts);
    }
}
