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
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Brightness;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Once he has invented enough and is outside, something falls out of the sky nearby. It only ever lands on natural ground, open if there is any. */
public final class Meteors {
	public static final int INVENTIONS = 10;
	private static final int REACH = 4, WARNING = 40, FALL = 100, TAIL = 16, TREE = 32;
	private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, InventorsApprentice.id("meteorite_ground"));
	/** Checks (one every 2 seconds) between reminders: one a minute. */
	private static final int REMIND = 30;
	private static boolean falling;
	private static int indoors, crowded;
	/** The light over the crater, until he opens the capsule. */
	private static Display.BlockDisplay beam;

	private Meteors() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			falling = false;
			indoors = 0;
			crowded = 0;
			beam = null;
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, where) -> dispatcher.register(Commands.literal("meteor")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(c -> now(c.getSource()))));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 40 != 0) return;
			Journal journal = Journal.of(server);
			Story story = journal.story();
			ServerLevel level = server.overworld();
			if (story.plans()) {
				if (beam != null) Launches.dropTemporary(beam);
				beam = null;
				return;
			}
			if (story.meteor().isPresent()) mark(level, story.meteor().get());
			else if (!falling && journal.entries().size() >= INVENTIONS) {
				// It comes as soon as he is outside and not busy in a screen, day or night. Until then it keeps telling him to go out.
				List<ServerPlayer> free = level.getPlayers(p -> !p.isSpectator() && p.containerMenu == p.inventoryMenu);
				List<ServerPlayer> outside = free.stream().filter(p -> level.getBrightness(LightLayer.SKY, p.blockPosition().above()) >= 10).toList();
				if (!outside.isEmpty()) tryNear(level, outside.get(level.getRandom().nextInt(outside.size())).blockPosition());
				else if (!free.isEmpty() && indoors++ % REMIND == 0) tell(level, "go_out");
			}
		});
	}

	private static void tell(ServerLevel level, String key) {
		level.getPlayers(p -> true).forEach(p -> p.sendSystemMessage(Component.translatable("moon.inventors_apprentice." + key)));
	}

	/** For testing: /meteor drops one right now, any time of day. */
	private static int now(CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		BlockPos near = BlockPos.containing(source.getPosition()), spot = falling || level != level.getServer().overworld() ? null : spot(level, near);
		if (spot == null) {
			source.sendFailure(Component.translatable("moon.inventors_apprentice." + (falling ? "look_up" : "crowded")));
			return 0;
		}
		fall(level, spot, near);
		return 1;
	}

	/** Smoke by day and a tall light by night, so he can find the crater. */
	private static void mark(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) return;
		far(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, Vec3.atCenterOf(pos), 5, 0.4, 0.01);
		if (beam != null && !beam.isRemoved()) {
			if (beam.blockPosition().equals(pos.above(4))) return;
			Launches.dropTemporary(beam);
		}
		beam = glow(level, Blocks.OCHRE_FROGLIGHT.defaultBlockState(), new Vector3f(-0.4F, 0, -0.4F), new Vector3f(0.8F, 90, 0.8F), Vec3.atCenterOf(pos.above(4)));
		show(level, beam);
	}

	private static Display.BlockDisplay glow(ServerLevel level, BlockState state, Vector3f from, Vector3f size, Vec3 at) {
		Display.BlockDisplay light = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
		light.setBlockState(state);
		light.setTransformation(new Transformation(from, null, size, null));
		light.setBrightnessOverride(Brightness.FULL_BRIGHT);
		light.setViewRange(5);
		light.setPos(at.x, at.y, at.z);
		return light;
	}

	private static void show(ServerLevel level, Display.BlockDisplay light) {
		Launches.keepTemporary(light);
		level.addFreshEntity(light);
	}

	/** Particles that can be seen from a long way off. */
	private static void far(ServerLevel level, SimpleParticleType what, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(what, true, true, at.x, at.y, at.z, count, spread, spread, spread, speed, ClientboundLevelParticlesPacket.RandomizationType.DEFAULT);
	}

	private static void tryNear(ServerLevel level, BlockPos near) {
		BlockPos spot = spot(level, near);
		if (spot != null) fall(level, spot, near);
		else if (crowded++ % REMIND == 2) tell(level, "crowded");
	}

	/** A good place 40 to 80 blocks away: open ground if a dozen guesses find any, otherwise woods or a hillside. Null if there is only water or buildings. */
	public static BlockPos spot(ServerLevel level, BlockPos near) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < 40; i++) {
			double angle = random.nextDouble() * Math.PI * 2, far = 40 + random.nextInt(40);
			BlockPos spot = ground(level, near.getX() + (int) (Math.cos(angle) * far), near.getZ() + (int) (Math.sin(angle) * far), i >= 12);
			if (spot != null) return spot;
		}
		return null;
	}

	/** The ground under wild trees and plants, or whatever else is on top. Leaves he placed himself, and logs with no leaves over them, count as built. */
	private static int under(ServerLevel level, int x, int y, int z) {
		boolean leaves = false;
		for (int i = 0; i < TREE; i++, y--) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			if (state.is(BlockTags.LEAVES) && !state.getValueOrElse(LeavesBlock.PERSISTENT, false)) leaves = true;
			else if (!(state.is(BlockTags.LOGS) && leaves) && !state.isAir() && !(state.canBeReplaced() && state.getFluidState().isEmpty())) break;
		}
		return y;
	}

	/** The top block here, if everything around it is dry, natural ground. Otherwise null. */
	private static BlockPos ground(ServerLevel level, int x, int z, boolean rough) {
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, middle = 0;
		for (int dx = -REACH; dx <= REACH; dx++) {
			for (int dz = -REACH; dz <= REACH; dz++) {
				if (!level.hasChunk(x + dx >> 4, z + dz >> 4)) return null;
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) - 1;
				if (rough) y = under(level, x + dx, y, z + dz);
				if (!level.getBlockState(new BlockPos(x + dx, y, z + dz)).is(GROUND)) return null;
				low = Math.min(low, y);
				high = Math.max(high, y);
				if (dx == 0 && dz == 0) middle = y;
			}
		}
		if (high - low > (rough ? 6 : 3)) return null;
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
		level.getPlayers(p -> true).forEach(p -> Launches.title(p, Component.translatable("moon.inventors_apprentice.look_up"), 30));
		Later.in(WARNING, () -> streak(level, spot, near));
	}

	private static void streak(ServerLevel level, BlockPos spot, BlockPos near) {
		Vec3 end = Vec3.atCenterOf(spot), start = Vec3.atCenterOf(near).lerp(end, -0.4).with(Direction.Axis.Y, end.y + 60);
		// The rock, then a tail of smaller and smaller glowing pieces a little further back along the same path.
		List<Display.BlockDisplay> rocks = new ArrayList<>();
		for (int i = 0; i <= TAIL; i++) {
			float size = i == 0 ? 11 : 10.0F * (TAIL + 1 - i) / (TAIL + 1);
			Display.BlockDisplay rock = glow(level, (i < 3 ? Blocks.OCHRE_FROGLIGHT : i < 10 ? Blocks.SHROOMLIGHT : Blocks.MAGMA_BLOCK).defaultBlockState(), new Vector3f(-size / 2), new Vector3f(size), start);
			rock.setPosRotInterpolationDuration(2);
			// The outline shows through trees, and his game lights up the whole sky while it sees one.
			if (i == 0) {
				rock.setGlowingTag(true);
				rock.setGlowColorOverride(0xFFB040);
			}
			show(level, rock);
			rocks.add(rock);
		}
		level.getPlayers(p -> true).forEach(p -> p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
				net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.FIREWORK_ROCKET_LAUNCH), SoundSource.AMBIENT, p.getX(), p.getY() + 10, p.getZ(), 2, 0.5F, 0)));
		// Everything lights up while it falls, unless he can already see in the dark.
		List<ServerPlayer> dazzled = level.getPlayers(p -> !p.hasEffect(MobEffects.NIGHT_VISION));
		dazzled.forEach(p -> p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, true, false, false)));
		for (int t = 1; t <= FALL; t++) {
			int now = t;
			Vec3 at = start.lerp(end, (double) t / FALL);
			Later.in(t, () -> {
				for (int i = 0; i < rocks.size(); i++) {
					Vec3 back = start.lerp(end, Math.max(0, (now - i * 1.2) / FALL));
					rocks.get(i).setPos(back.x, back.y, back.z);
				}
				far(level, ParticleTypes.FLAME, at, 30, 1.6, 0.08);
				far(level, ParticleTypes.FIREWORK, at, 10, 1.6, 0.15);
				far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 6, 0.8, 0.02);
			});
		}
		Later.in(FALL + 1, () -> {
			rocks.forEach(Launches::dropTemporary);
			dazzled.forEach(p -> p.removeEffect(MobEffects.NIGHT_VISION));
			impact(level, spot);
			falling = false;
		});
	}

	public static void impact(ServerLevel level, BlockPos spot) {
		MinecraftServer server = level.getServer();
		RandomSource random = level.getRandom();
		// Trees standing where it lands go up with it.
		for (BlockPos pos : BlockPos.betweenClosed(spot.offset(-REACH, -6, -REACH), spot.offset(REACH, TREE, REACH))) {
			BlockState state = level.getBlockState(pos);
			if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		}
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
		far(level, ParticleTypes.LAVA, at, 120, 2, 0.3);
		far(level, ParticleTypes.FIREWORK, at, 150, 1, 0.6);
		LightningBolt flash = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
		flash.setVisualOnly(true);
		flash.setPos(at.x, at.y, at.z);
		level.addFreshEntity(flash);
		level.playSound(null, spot, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 8, 0.5F);
		Journal.of(server).meteorFell(server, capsule);
		for (ServerPlayer player : level.getPlayers(p -> true)) {
			Vec3 way = at.subtract(player.position());
			Direction side = Direction.getApproximateNearest(way.x, 0, way.z);
			player.sendSystemMessage(Component.translatable("moon.inventors_apprentice.meteor", Component.translatable("moon.inventors_apprentice." + side.getName()), (int) way.horizontalDistance()));
		}
	}
}
