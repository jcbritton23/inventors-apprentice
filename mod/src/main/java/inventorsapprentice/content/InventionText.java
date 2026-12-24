package inventorsapprentice.content;

import inventorsapprentice.journal.Known;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Names and descriptions made from a material's traits. */
public final class InventionText {
	private InventionText() {
	}

	/** Moon powers stay a mystery until someone has been there. */
	public static MutableComponent trait(String trait) {
		if (Rules.get().moonTraits().contains(trait) && !Known.story().moon()) return Component.literal("???");
		return Component.translatable("trait.inventors_apprentice." + trait);
	}

	/** His name for it if he has given one, otherwise something like "Bouncy Electric Boots". */
	public static Component name(Profile profile, String kind) {
		MutableComponent name = Component.empty();
		if (profile == null) return name.append("Mystery " + kind);
		String his = Known.name(profile);
		if (!his.isEmpty()) return kind.equals("Material") ? name.append(his) : name.append(his + " " + kind);
		profile.traits().entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(2).forEach(e -> name.append(trait(e.getKey())).append(" "));
		return name.append(kind);
	}

	/** What a "block", "boots", or "sword" made of this does, one line for each trait. */
	public static List<MutableComponent> uses(Profile profile, String form) {
		return profile.traits().keySet().stream().filter(t -> !Rules.get().moonTraits().contains(t) || Known.story().moon())
				.map(t -> Component.translatable("use.inventors_apprentice." + t + "." + form)).toList();
	}

	public static void describe(Profile profile, Consumer<Component> lines) {
		if (profile == null) return;
		profile.traits().forEach((trait, points) -> lines.accept(trait(trait).append(" " + profile.level(trait)).withStyle(ChatFormatting.GRAY)));
		if (!profile.quirk().isEmpty()) lines.accept(Component.literal("Quirk: " + profile.quirk()).withStyle(ChatFormatting.LIGHT_PURPLE));
	}
}
