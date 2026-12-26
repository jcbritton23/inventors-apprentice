package inventorsapprentice.client;

import inventorsapprentice.content.ModContent;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

/** The list beside the Lab has to show all ten Earth powers, and everything on it has to work and give the power it is listed under. */
public final class MixablesCheck {
	private MixablesCheck() {
	}

	public static void run() {
		check(Mixables.rows(false), 10);
		check(Mixables.rows(true), 13);
	}

	private static void check(Map<String, List<ItemStack>> rows, int count) {
		if (rows.size() != count) throw new AssertionError("The list has " + rows.keySet());
		rows.forEach((trait, items) -> items.forEach(item -> {
			if (ModContent.ingredient(item) == null || ModContent.ingredient(item).level(trait) < 2) throw new AssertionError(item + " does not give " + trait);
		}));
	}
}
