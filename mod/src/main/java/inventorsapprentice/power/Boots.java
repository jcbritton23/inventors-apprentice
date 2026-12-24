package inventorsapprentice.power;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Profile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Notices when someone wearing invented boots jumps or lands. */
public final class Boots {
	private static final class Seen {
		int jumps = -1;
		double highest;
		boolean grounded = true;
		int softUntil;
	}

	private static final Map<UUID, Seen> SEEN = new HashMap<>();

	private Boots() {
	}

	static Profile worn(ServerPlayer player) {
		ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
		return boots.is(ModContent.BOOTS) ? boots.get(ModContent.PROFILE) : null;
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			SEEN.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
			server.getPlayerList().getPlayers().forEach(Boots::tick);
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player)) return true;
			Seen seen = SEEN.get(player.getUUID());
			if (seen != null && player.tickCount < seen.softUntil && source.is(DamageTypeTags.IS_FALL)) return false;
			Profile profile = worn(player);
			if (profile != null) {
				boolean jumper = profile.traits().keySet().stream().anyMatch(t -> java.util.Set.of("bouncy", "floaty", "explosive", "firework", "stormy", "thumpy", "flippy", "clucky").contains(t));
				if (jumper && source.is(DamageTypeTags.IS_FALL)) return false;
				if (profile.level("heat_proof") > 0 && source.is(DamageTypes.HOT_FLOOR)) return false;
			}
			ItemStack held = player.getMainHandItem();
			boolean fireproof = held.is(ModContent.SWORD) && held.has(ModContent.PROFILE) && held.get(ModContent.PROFILE).level("heat_proof") > 0;
			return !(fireproof && source.is(DamageTypeTags.IS_FIRE));
		});
	}

	/** Our powers threw him up there, so the way down is on us. */
	static void softLanding(ServerPlayer player) {
		SEEN.computeIfAbsent(player.getUUID(), id -> new Seen()).softUntil = player.tickCount + 200;
	}

	static void tick(ServerPlayer player) {
		Seen seen = SEEN.computeIfAbsent(player.getUUID(), id -> new Seen());
		int jumps = player.getStats().getValue(Stats.CUSTOM.get(Stats.JUMP));
		boolean jumped = seen.jumps >= 0 && jumps > seen.jumps;
		boolean landed = player.onGround() && !seen.grounded;
		double fell = seen.highest - player.getY();
		seen.jumps = jumps;
		seen.grounded = player.onGround();
		seen.highest = player.onGround() ? player.getY() : Math.max(seen.highest, player.getY());
		Profile profile = worn(player);
		if (profile == null || player.isSpectator()) return;
		if (landed) Powers.land(player.level(), player, profile, fell);
		if (jumped) use(player, profile);
		if (player.tickCount % 5 == 0) Powers.wearing(player.level(), player, profile);
	}

	/** One jump: do the powers, then wear the boots, with a finale if that was the last one. */
	public static void use(ServerPlayer player, Profile profile) {
		Powers.jump(player.level(), player, profile);
		ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
		boolean last = !player.hasInfiniteMaterials() && boots.getDamageValue() + 1 >= boots.getMaxDamage();
		boots.hurtAndBreak(1, player, EquipmentSlot.FEET);
		if (last) Powers.finale(player.level(), player.position(), player, profile);
	}
}
