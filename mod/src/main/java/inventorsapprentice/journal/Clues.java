package inventorsapprentice.journal;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Mixer;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The steps for making each rocket part, and how far along he is, counting what he carries. */
public final class Clues {
	/** The parts from easiest to hardest, and each one's crafting shape: M is the material and R is redstone. */
	public static final List<String> PARTS = List.of("fuel_tank", "window", "engine", "hull");
	public static final Map<String, String> SHAPES = Map.of("hull", "MMMM MMMM", "engine", "MMMMRMM M", "fuel_tank", "MM MM MM ", "window", " M MMM M ");

	/**
	 * One mix in the Lab. "mix" puts one of each on the two sides, and "join" puts 2 of the first with 1 of the second.
	 * For a mix, he has some of what it makes and needs that many. For a join, need is how many times to do it.
	 */
	public record Step(boolean join, ItemStack first, ItemStack second, Profile made, int have, int need) {
		public boolean done() {
			return !join && have >= need;
		}
	}

	/** Strong enough that 2 of one and 1 of another keep both powers high. */
	private static final int STRONG = 90;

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

	/** A material he has enough of to craft this part right now, or null. */
	public static Profile ready(Collection<Entry> entries, String part, ToIntFunction<Profile> held) {
		return entries.stream().map(Entry::profile).filter(p -> MoonContent.qualifies(p, part) && held.applyAsInt(p) >= pieces(part)).findFirst().orElse(null);
	}

	/** The strong material he has the most of, or null if he has never made one. */
	private static Profile strong(Collection<Entry> entries, String trait, ToIntFunction<Profile> held) {
		Profile best = null;
		for (Entry entry : entries) {
			Profile p = entry.profile();
			if (p.traits().size() == 1 && p.points(trait) >= STRONG && (best == null || held.applyAsInt(p) > held.applyAsInt(best))) best = p;
		}
		return best;
	}

	/** Every mix for a rocket part, in order. */
	public static List<Step> steps(Collection<Entry> entries, String part, ToIntFunction<Profile> held) {
		Map<String, Integer> needs = Rules.get().rocket().get(part);
		List<String> traits = new ArrayList<>(needs.keySet());
		traits.sort((a, b) -> needs.get(b) - needs.get(a));
		String first = traits.getFirst(), last = traits.getLast();
		if (traits.size() == 1 || needs.get(first) < 3) return List.of(new Step(false, example(first), example(last), null, 0, pieces(part)));
		Profile a = strong(entries, first, held), b = strong(entries, last, held);
		int joined = a == null || b == null ? 0 : held.applyAsInt(Mixer.mix(a, 2, b, 1).profile());
		int times = Math.max(1, (pieces(part) - joined + 2) / 3);
		return List.of(new Step(false, example(first), example(first), a, a == null ? 0 : held.applyAsInt(a), 2 * times),
				new Step(false, example(last), example(last), b, b == null ? 0 : held.applyAsInt(b), times),
				new Step(true, material(a), material(b), null, 0, times));
	}

	private static ItemStack material(Profile profile) {
		return profile == null ? ItemStack.EMPTY : ModContent.make(ModContent.MATERIAL, profile, 1);
	}
}
