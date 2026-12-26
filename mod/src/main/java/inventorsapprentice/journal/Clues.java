package inventorsapprentice.journal;

import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** How to make each rocket part: one mix in the Lab, then one shape at a crafting table. */
public final class Clues {
	/** The parts from easiest to hardest, and each one's crafting shape: M is the material and R is redstone. */
	public static final List<String> PARTS = List.of("fuel_tank", "window", "engine", "hull");
	public static final Map<String, String> SHAPES = Map.of("hull", "MMMM MMMM", "engine", "MMMMRMM M", "fuel_tank", "MM MM MM ", "window", " M MMM M ");

	private Clues() {
	}

	/** An easy ingredient with this trait. */
	public static ItemStack example(String trait) {
		for (Map.Entry<String, Map<String, Integer>> e : Rules.get().ingredients().entrySet()) {
			if (e.getValue().size() == 1 && e.getValue().containsKey(trait)) return BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getKey())).getDefaultInstance();
		}
		return ItemStack.EMPTY;
	}

	/** How many pieces of material a part takes. */
	public static int pieces(String part) {
		return (int) SHAPES.get(part).chars().filter(c -> c == 'M').count();
	}

	/** A material he has enough of to craft this part right now, or null. A material that also fits a harder part is saved for that one. */
	public static Profile ready(Collection<Entry> entries, String part, ToIntFunction<Profile> held) {
		return entries.stream().map(Entry::profile).filter(p -> MoonContent.qualifies(p, part) && held.applyAsInt(p) >= pieces(part) && !saved(p, part)).findFirst().orElse(null);
	}

	private static boolean saved(Profile profile, String part) {
		int needs = Rules.get().rocket().get(part).size();
		return PARTS.stream().anyMatch(other -> Rules.get().rocket().get(other).size() > needs && MoonContent.qualifies(profile, other));
	}

	/** The two things to mix for a part, one of each. */
	public static List<ItemStack> mix(String part) {
		List<String> traits = List.copyOf(Rules.get().rocket().get(part).keySet());
		return List.of(example(traits.getFirst()), example(traits.getLast()));
	}
}
