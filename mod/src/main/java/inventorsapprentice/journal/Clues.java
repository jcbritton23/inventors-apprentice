package inventorsapprentice.journal;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.lab.LabMenu;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Mixer;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Hints worked out from what he has already made: which secrets are solved, and what to try next for each rocket part. */
public final class Clues {
	/** What to try next. The traits are the ones to look for; the mix is what to combine once he has both halves. */
	public record Hint(String key, List<String> traits, List<Profile> mix) {
	}

	/** Strong enough that 2 of one and 1 of another keep both powers high. */
	private static final int STRONG = 90;

	private Clues() {
	}

	/** Every secret reaction he has really made in this kind of Lab, by its result. */
	public static Set<String> solved(Collection<Entry> entries, boolean moon) {
		Set<String> found = new LinkedHashSet<>();
		for (Entry entry : entries) {
			for (String recipe : entry.recipes()) {
				if (recipe.startsWith(LabMenu.MOON_RECIPE) != moon) continue;
				String[] sides = (moon ? recipe.substring(LabMenu.MOON_RECIPE.length()) : recipe).split("\\+");
				if (sides.length != 2) continue;
				Profile a = side(sides[0]), b = side(sides[1]);
				if (a == null || b == null) continue;
				String reaction = Mixer.mix(a, count(sides[0]), b, count(sides[1]), moon).reaction();
				if (!reaction.isEmpty()) found.add(reaction);
			}
		}
		return found;
	}

	private static int count(String side) {
		return Math.clamp(Integer.parseInt(side.substring(0, side.indexOf('*'))), 1, Rules.get().maxAmount());
	}

	private static Profile side(String side) {
		String id = side.substring(side.indexOf('*') + 1);
		return id.startsWith("@") ? Profile.parse(id.substring(1)) : ModContent.ingredient(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)).getDefaultInstance());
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
