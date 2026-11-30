package cc.recte.fabric.mixin.module.misc;

import cc.recte.fabric.misc.ChatRendering;
import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.misc.ChatEntry;
import cc.recte.theme.Theme;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom Chat: the timestamp and the repeat count, added as a message is wrapped into lines, and wrapping by
 * Inter's widths when the chat's text is Inter.
 */
@Mixin(GuiMessage.class)
public abstract class GuiMessageMixin {
    @WrapOperation(method = "splitLines", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"))
    private List<FormattedCharSequence> recte$misc$wrap(FormattedText content, int width, Font font,
                                                        Operation<List<FormattedCharSequence>> original) {
        CustomChat chat = CustomChat.active();
        if (chat == null) {
            return original.call(content, width, font);
        }
        FormattedText decorated = recte$misc$decorate(chat, content);
        if (!chat.drawsInter()) {
            return original.call(decorated, width, font);
        }
        ChatRendering.wrapInter(true);
        try {
            return original.call(decorated, width, font);
        } finally {
            ChatRendering.wrapInter(false);
        }
    }

    @Unique
    private FormattedText recte$misc$decorate(CustomChat chat, FormattedText content) {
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
