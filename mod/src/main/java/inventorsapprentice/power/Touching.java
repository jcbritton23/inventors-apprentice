package inventorsapprentice.power;

import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.InventionText;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Mixer;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** A placed block mixes with whatever it touches, by the Lab's own rules. It borrows a neighbor's trait, or the two set off a secret reaction. */
public final class Touching {
	private static final int MOST = 3;
	/** These have nothing to do when a block is stepped on, so there is nothing to lend. They can still set off secrets. */
	private static final Set<String> QUIET = Set.of("tough", "glowing", "see_through", "echo");

	/** One extra power, and what caused it. */
	public record Extra(int strength, boolean secret, Component from) {
	}

	private Touching() {
	}

	private static Profile traits(ServerLevel level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof InventionBlockEntity block) return block.tired() ? null : block.profile();
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) return null;
		Map<String, Integer> around = Rules.get().surroundings().get(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
		return around != null ? new Profile(around) : ModContent.ingredient(new ItemStack(state.getBlock()));
	}

	private static Component name(ServerLevel level, BlockPos pos, Profile profile) {
		return level.getBlockEntity(pos) instanceof InventionBlockEntity ? InventionText.name(profile, "Block") : level.getBlockState(pos).getBlock().getName();
	}

	/** Extra traits this block has right now because of where it is. */
	public static Map<String, Extra> extras(ServerLevel level, BlockPos pos, Profile own) {
		boolean moon = level.dimension() == MoonContent.MOON;
		Map<String, Extra> found = new LinkedHashMap<>();
		for (Direction side : Direction.values()) {
			if (found.size() >= MOST) break;
			BlockPos beside = pos.relative(side);
			Profile other = traits(level, beside);
			if (other == null || other.equals(own)) continue;
			String secret = "";
			for (int[] amounts : new int[][] {{1, 1}, {2, 1}, {1, 2}}) {
				Mixer.Result mixed = Mixer.mix(own, amounts[0], other, amounts[1], moon);
				if (secret.isEmpty() && !mixed.meltdown() && !mixed.reaction().isEmpty()) secret = mixed.reaction();
			}
			if (!secret.isEmpty()) found.putIfAbsent(secret, new Extra(2, true, name(level, beside, other)));
			else other.traits().entrySet().stream().filter(e -> own.level(e.getKey()) == 0 && !QUIET.contains(e.getKey())).max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
					.ifPresent(e -> found.putIfAbsent(e.getKey(), new Extra(1, false, name(level, beside, other))));
		}
		return found;
	}

	/** Tells him what is going on, without giving away the name of a secret he has not found. */
	static Component message(ServerLevel level, Map<String, Extra> extras) {
		Map.Entry<String, Extra> best = extras.entrySet().stream().filter(e -> e.getValue().secret()).findFirst().orElse(extras.entrySet().iterator().next());
		boolean known = !best.getValue().secret() || Journal.of(level.getServer()).entries().stream().anyMatch(e -> e.profile().level(best.getKey()) > 0);
		return Component.translatable("touch.inventors_apprentice." + (best.getValue().secret() ? "secret" : "shares"), best.getValue().from(), known ? InventionText.trait(best.getKey()) : Component.literal("???"));
	}
}
