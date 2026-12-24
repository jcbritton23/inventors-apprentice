package inventorsapprentice.journal;

import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Works out what to try next for each rocket part from what he has already made. */
public final class Clues {
	/** What to try next. The traits are the ones to look for; the mix is what to combine once he has both halves. */
	public record Hint(String key, List<String> traits, List<Profile> mix) {
	}

	/** Strong enough that 2 of one and 1 of another keep both powers high. */
	private static final int STRONG = 90;

	private Clues() {
	}

	/** An easy ingredient with this trait, to show as a picture. */
	public static ItemStack example(String trait) {
		for (Map.Entry<String, Map<String, Integer>> e : Rules.get().ingredients().entrySet()) {
			if (e.getValue().size() == 1 && e.getValue().containsKey(trait)) return BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getKey())).getDefaultInstance();
		}
		return ItemStack.EMPTY;
	}

	private static Profile strong(Collection<Entry> entries, String trait) {
		return entries.stream().map(Entry::profile).filter(p -> p.traits().size() == 1 && p.points(trait) >= STRONG).findFirst().orElse(null);
	}

	/** The next step for a rocket part, or null once he has a material that works. */
	public static Hint next(Collection<Entry> entries, String part) {
		if (entries.stream().anyMatch(e -> MoonContent.qualifies(e.profile(), part))) return null;
		Map<String, Integer> needs = Rules.get().rocket().get(part);
		List<String> traits = new ArrayList<>(needs.keySet());
		traits.sort((a, b) -> needs.get(b) - needs.get(a));
		if (traits.size() == 1) return new Hint("both_sides", traits, List.of());
		if (needs.get(traits.getFirst()) < 3) return new Hint("two_things", traits, List.of());
		List<Profile> ready = new ArrayList<>();
		for (String trait : traits) {
			Profile have = strong(entries, trait);
			if (have == null) return new Hint(ready.isEmpty() ? "first" : "next", List.of(trait), List.of());
			ready.add(have);
		}
		return new Hint("join", traits, ready);
	}
}
