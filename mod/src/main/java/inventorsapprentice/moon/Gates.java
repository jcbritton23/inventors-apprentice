package inventorsapprentice.moon;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** Free travel between a pair of Moon Gates. */
public final class Gates {
	private static final int CHARGE = 40;
	private static final Map<UUID, Integer> STANDING = new HashMap<>();
	/** Players who just used a gate and have not stepped off yet. */
	private static final Set<UUID> RESTING = new HashSet<>();

	private Gates() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Gates::tick));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STANDING.clear();
			RESTING.clear();
		});
	}

	private static boolean works(Level level) {
		return level.dimension() == Level.OVERWORLD || level.dimension() == MoonContent.MOON;
	}

	/** Which message to show him after placing one. */
	static String placed(ServerLevel level, BlockPos pos) {
		if (!works(level)) return "wrong_world";
		boolean moon = level.dimension() == MoonContent.MOON;
		if (Flights.of(level.getServer()).gate(level.getServer(), moon, pos) != null) return "gate_linked";
		return moon ? "gate_needs_earth" : "gate_needs_moon";
	}

	private static void tick(ServerPlayer player) {
		UUID id = player.getUUID();
		ServerLevel level = player.level();
		BlockPos pos = player.blockPosition();
		if (!works(level) || player.isSpectator() || !level.getBlockState(pos).is(MoonContent.MOON_GATE)) {
			STANDING.remove(id);
			RESTING.remove(id);
			return;
		}
		if (RESTING.contains(id)) return;
		int time = STANDING.merge(id, 1, Integer::sum);
		if (time == 1) level.playSound(null, pos, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 0.4F, 1.6F);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1, player.getZ(), 1 + time / 4, 0.4, 0.8, 0.4, 0.05);
		if (time < CHARGE) return;
		STANDING.remove(id);
		RESTING.add(id);
		boolean moon = level.dimension() == MoonContent.MOON;
		BlockPos other = Flights.of(level.getServer()).gate(level.getServer(), moon, pos);
		ServerLevel to = Flights.level(level.getServer(), !moon);
		if (other == null || to == null) {
			player.sendOverlayMessage(Component.translatable("moon.inventors_apprentice." + (moon ? "gate_needs_earth" : "gate_needs_moon")));
			return;
		}
		Vec3 at = Vec3.atBottomCenterOf(other).add(0, 0.32, 0);
		if (!to.noCollision(player.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at))) {
			player.sendOverlayMessage(Component.translatable("moon.inventors_apprentice.gate_blocked"));
			return;
		}
		player.resetFallDistance();
		player.teleport(new TeleportTransition(to, at, Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
		to.playSound(null, other, SoundEvents.PLAYER_TELEPORT, SoundSource.BLOCKS, 1, 0.8F);
	}
}
