package inventorsapprentice.moon;

import com.mojang.math.Transformation;
import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.journal.Story;
import inventorsapprentice.power.Later;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Brightness;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** One night, once he has invented enough, something falls out of the sky nearby. It only ever lands on open natural ground. */
public final class Meteors {
	public static final int INVENTIONS = 15;
	private static final int REACH = 4, FALL = 60, TAIL = 9;
	private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, InventorsApprentice.id("meteorite_ground"));
	/** Checks (one every 2 seconds) to wait for someone to be outside: about 5 minutes of night. */
	private static final int PATIENCE = 150;
	private static boolean falling;
	private static int waited;

	private Meteors() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			falling = false;
			waited = 0;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 40 != 0) return;
			Journal journal = Journal.of(server);
			Story story = journal.story();
			ServerLevel level = server.overworld();
			if (story.plans()) return;
			if (story.meteor().isPresent()) smoke(level, story.meteor().get());
			else if (!falling && journal.entries().size() >= INVENTIONS && level.isDarkOutside()) {
				// Best if someone is outside to see it. If they stay in every night, it comes down anyway and the message tells them.
				List<ServerPlayer> outside = level.getPlayers(p -> !p.isSpectator() && level.canSeeSky(p.blockPosition().above()));
				if (outside.isEmpty() && waited++ < PATIENCE) return;
				List<ServerPlayer> players = outside.isEmpty() ? level.getPlayers(p -> !p.isSpectator()) : outside;
				if (!players.isEmpty()) tryNear(level, players.get(level.getRandom().nextInt(players.size())).blockPosition());
			}
		});
	}

	private static void smoke(ServerLevel level, BlockPos pos) {
		if (level.isLoaded(pos)) far(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, Vec3.atCenterOf(pos), 5, 0.4, 0.01);
	}

	/** Particles that can be seen from a long way off. */
	private static void far(ServerLevel level, SimpleParticleType what, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(what, true, true, at.x, at.y, at.z, count, spread, spread, spread, speed, ClientboundLevelParticlesPacket.RandomizationType.DEFAULT);
	}

	private static void tryNear(ServerLevel level, BlockPos near) {
		BlockPos spot = spot(level, near);
		if (spot != null) fall(level, spot, near);
	}

	/** A good place 40 to 80 blocks away, or null if a dozen guesses all missed. He'll be somewhere else in two seconds anyway. */
	public static BlockPos spot(ServerLevel level, BlockPos near) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < 12; i++) {
			double angle = random.nextDouble() * Math.PI * 2, far = 40 + random.nextInt(40);
			BlockPos spot = ground(level, near.getX() + (int) (Math.cos(angle) * far), near.getZ() + (int) (Math.sin(angle) * far));
			if (spot != null) return spot;
		}
		return null;
	}

	/** The top block here, if everything around it is flat, dry, natural ground. Otherwise null. */
	private static BlockPos ground(ServerLevel level, int x, int z) {
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, middle = 0;
		for (int dx = -REACH; dx <= REACH; dx++) {
			for (int dz = -REACH; dz <= REACH; dz++) {
				if (!level.hasChunk(x + dx >> 4, z + dz >> 4)) return null;
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) - 1;
				if (!level.getBlockState(new BlockPos(x + dx, y, z + dz)).is(GROUND)) return null;
				low = Math.min(low, y);
				high = Math.max(high, y);
				if (dx == 0 && dz == 0) middle = y;
			}
		}
		if (high - low > 3) return null;
		// Chests, beds, and his own inventions are all block entities, so this keeps it away from anything he built.
		for (int cx = x - 16 >> 4; cx <= x + 16 >> 4; cx++) {
			for (int cz = z - 16 >> 4; cz <= z + 16 >> 4; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) return null;
				int y = middle;
				if (chunk.getBlockEntities().keySet().stream().anyMatch(p -> Math.abs(p.getX() - x) <= 16 && Math.abs(p.getZ() - z) <= 16 && Math.abs(p.getY() - y) <= 12)) return null;
			}
		}
		return new BlockPos(x, middle, z);
	}

	/** Streaks over his head and comes down in front of him, which also keeps it close enough to be drawn. */
	private static void fall(ServerLevel level, BlockPos spot, BlockPos near) {
		falling = true;
		level.getPlayers(p -> true).forEach(p -> Launches.title(p, Component.translatable("moon.inventors_apprentice.look_up"), 40));
		Vec3 end = Vec3.atCenterOf(spot), start = Vec3.atCenterOf(near).lerp(end, -0.4).with(Direction.Axis.Y, end.y + 75);
		// The rock, then a tail of smaller and smaller glowing pieces a little further back along the same path.
		List<Display.BlockDisplay> rocks = new ArrayList<>();
		for (int i = 0; i <= TAIL; i++) {
			Display.BlockDisplay rock = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
			float size = i == 0 ? 6 : 5.0F * (TAIL + 1 - i) / (TAIL + 1);
			rock.setBlockState((i == 0 ? Blocks.MAGMA_BLOCK : i < 4 ? Blocks.SHROOMLIGHT : Blocks.OCHRE_FROGLIGHT).defaultBlockState());
			rock.setTransformation(new Transformation(new Vector3f(-size / 2), null, new Vector3f(size), null));
			rock.setBrightnessOverride(Brightness.FULL_BRIGHT);
			rock.setPosRotInterpolationDuration(2);
			rock.setViewRange(5);
			rock.setPos(start.x, start.y, start.z);
			Launches.keepTemporary(rock);
			level.addFreshEntity(rock);
			rocks.add(rock);
		}
		level.getPlayers(p -> true).forEach(p -> p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
				net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.FIREWORK_ROCKET_LAUNCH), SoundSource.AMBIENT, p.getX(), p.getY() + 10, p.getZ(), 2, 0.5F, 0)));
		for (int t = 1; t <= FALL; t++) {
			int now = t;
			Vec3 at = start.lerp(end, (double) t / FALL);
			Later.in(t, () -> {
				for (int i = 0; i < rocks.size(); i++) {
					Vec3 back = start.lerp(end, Math.max(0, (now - i * 1.2) / FALL));
					rocks.get(i).setPos(back.x, back.y, back.z);
				}
				far(level, ParticleTypes.FLAME, at, 12, 0.8, 0.05);
				far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 6, 0.8, 0.02);
			});
		}
		Later.in(FALL + 1, () -> {
			rocks.forEach(Launches::dropTemporary);
			impact(level, spot);
			falling = false;
		});
	}

	public static void impact(ServerLevel level, BlockPos spot) {
		MinecraftServer server = level.getServer();
		RandomSource random = level.getRandom();
		// Only digs where solid ground is left underneath, so it never opens a cave or reaches bedrock.
		Set<BlockPos> dug = new HashSet<>();
		for (BlockPos pos : BlockPos.betweenClosed(spot.offset(-REACH, -3, -REACH), spot.offset(REACH, 4, REACH))) {
			double dx = pos.getX() - spot.getX(), dy = (pos.getY() - spot.getY() - 1) * 1.15, dz = pos.getZ() - spot.getZ();
			BlockState state = level.getBlockState(pos);
			if (dx * dx + dy * dy + dz * dz > REACH * REACH) continue;
			boolean floor = level.getBlockState(pos.below()).is(GROUND) || dug.contains(pos.below());
			if (state.is(GROUND) && floor) dug.add(pos.immutable());
			else if (state.isAir() || !state.canBeReplaced()) continue;
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		}
		BlockPos capsule = null;
		int metal = 0;
		for (int ring = 0; ring <= 2; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					BlockPos floor = spot.offset(dx, 3, dz);
					while (floor.getY() > spot.getY() - 6 && level.getBlockState(floor).isAir()) floor = floor.below();
					if (!level.getBlockState(floor).is(GROUND)) continue;
					if (ring == 0) {
						capsule = floor.above();
						level.setBlockAndUpdate(capsule, MoonContent.CAPSULE.defaultBlockState());
						level.setBlockAndUpdate(floor, MoonContent.STARMETAL.defaultBlockState());
						metal++;
					} else if (metal < 10 && random.nextInt(3) > 0) {
						level.setBlockAndUpdate(floor, MoonContent.STARMETAL.defaultBlockState());
						metal++;
					} else level.setBlockAndUpdate(floor, Blocks.MAGMA_BLOCK.defaultBlockState());
				}
			}
		}
		if (capsule == null) return;
		Vec3 at = Vec3.atCenterOf(spot);
		far(level, ParticleTypes.EXPLOSION_EMITTER, at, 3, 1, 0);
		far(level, ParticleTypes.LAVA, at, 60, 2, 0.3);
		level.playSound(null, spot, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 8, 0.5F);
		Journal.of(server).meteorFell(server, capsule);
		for (ServerPlayer player : level.getPlayers(p -> true)) {
			Vec3 way = at.subtract(player.position());
			Direction side = Direction.getApproximateNearest(way.x, 0, way.z);
			player.sendSystemMessage(Component.translatable("moon.inventors_apprentice.meteor", Component.translatable("moon.inventors_apprentice." + side.getName()), (int) way.horizontalDistance()));
		}
	}
}
