package cc.recte.fabric.mixin.module.player;

import net.minecraft.client.gui.components.CommandSuggestions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CommandSuggestions.class)
public interface CommandSuggestionsAccessor {
    /** The open list of suggestions, or null. */
    @Accessor("suggestions")
    CommandSuggestions.SuggestionsList recte$player$suggestions();
}
