package inventorsapprentice.moon;

import com.mojang.math.Transformation;
import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.power.Later;
import inventorsapprentice.rules.Profile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

/** Everything the launch pad does: building the quick rocket, countdown, liftoff, landing, and calling home. */
public final class Launches {
	public static final int FUEL = 4, COUNTDOWN = 100, RISE = 120;
	public static final int BUILD = 0, LAUNCH = 1, CALL_HOME = 2;
	private static final String TAG = "inventors_apprentice_temporary";
	private static final int MOST_PICTURES = 500;

	/** What the pad's screen shows. */
	public record Status(BlockPos pad, boolean moon, String problem, List<String> missing, List<String> held, int fuel, int blocks) implements CustomPacketPayload {
		public static final Type<Status> TYPE = new Type<>(InventorsApprentice.id("pad"));
		static final StreamCodec<RegistryFriendlyByteBuf, Status> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Status::pad, ByteBufCodecs.BOOL, Status::moon,
				ByteBufCodecs.STRING_UTF8, Status::problem, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Status::missing,
				ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Status::held, ByteBufCodecs.VAR_INT, Status::fuel, ByteBufCodecs.VAR_INT, Status::blocks, Status::new);

		@Override
		public Type<Status> type() {
			return TYPE;
		}
	}

	public record Press(BlockPos pad, int button) implements CustomPacketPayload {
		public static final Type<Press> TYPE = new Type<>(InventorsApprentice.id("pad_press"));
		static final StreamCodec<RegistryFriendlyByteBuf, Press> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Press::pad, ByteBufCodecs.VAR_INT, Press::button, Press::new);

		@Override
		public Type<Press> type() {
			return TYPE;
		}
	}

	private static final class Flight {
		final ServerLevel from;
		final BlockPos pad;
		final ServerPlayer pilot;
		Entity chair;
		BlockPos seat, newPad;
		int tick;
		boolean flying;
		final List<ServerPlayer> riders = new ArrayList<>();
		final List<Entity> pictures = new ArrayList<>();
		/** Animals on board when the countdown began, and where each one stood. */
		final Map<LivingEntity, Vec3> animals = new HashMap<>();

		Flight(ServerLevel from, BlockPos pad, ServerPlayer pilot) {
			this.from = from;
			this.pad = pad;
			this.pilot = pilot;
		}
	}

	private static final List<Flight> FLIGHTS = new ArrayList<>();
	private static final Set<BlockPos> BUILDING = new HashSet<>();
	/** Other short-lived things, such as a falling meteorite, that their owners remove themselves. */
	private static final Set<Entity> KEPT = new HashSet<>();
	private static final Set<Entity> CHAIRS = new HashSet<>();

	private Launches() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Status.TYPE, Status.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Press.TYPE, Press.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Press.TYPE, (press, context) -> press(context.player(), press.pad(), press.button()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Flight flight : List.copyOf(FLIGHTS)) if (!tick(flight)) FLIGHTS.remove(flight);
			CHAIRS.removeIf(chair -> {
				if (chair.isVehicle() || chair.isPassenger() || chair.tickCount < 10 || FLIGHTS.stream().anyMatch(f -> f.chair == chair)) return false;
				chair.discard();
				return true;
			});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			FLIGHTS.clear();
			BUILDING.clear();
			CHAIRS.clear();
			KEPT.clear();
		});
		// Chairs and liftoff pictures are never meant to outlive the game that made them.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(TAG) && !CHAIRS.contains(entity) && !KEPT.contains(entity)) Later.in(1, entity::discard);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Later.in(5, () -> {
			if (Flights.of(server).flying(handler.player.getUUID()) != null) arrive(handler.player);
		}));
		ServerPlayerEvents.AFTER_RESPAWN.register((old, fresh, alive) -> {
			if (!alive && MoonContent.onMoon(old)) bringShipHome(fresh.level().getServer(), fresh);
		});
	}

	// ---- the pad's screen

	public static Status status(ServerPlayer player, BlockPos pad) {
		Ship ship = Ship.scan(player.level(), pad);
		List<String> held = MoonContent.parts().entrySet().stream().filter(p -> player.getInventory().countItem(p.getValue()) > 0).map(Map.Entry::getKey).toList();
		return new Status(pad, MoonContent.onMoon(player), ship.problem(), ship.missing(), held, player.hasInfiniteMaterials() ? FUEL : Math.min(FUEL, fuel(player, 0)), ship.blocks().size());
	}

	public static void show(ServerPlayer player, BlockPos pad) {
		if (player.level().dimension() != Level.OVERWORLD && !MoonContent.onMoon(player)) say(player, "wrong_world");
		else if (ServerPlayNetworking.canSend(player, Status.TYPE)) ServerPlayNetworking.send(player, status(player, pad));
	}

	public static void press(ServerPlayer player, BlockPos pad, int button) {
		if (button == CALL_HOME) {
			callHome(player);
			return;
		}
		ServerLevel level = player.level();
		if (player.distanceToSqr(Vec3.atCenterOf(pad)) > 100 || !level.getBlockState(pad).is(MoonContent.LAUNCH_PAD) || busy(level, pad)) return;
		if (button == BUILD) build(player, pad);
		else if (button == LAUNCH) launch(player, pad);
	}

	private static boolean busy(ServerLevel level, BlockPos pad) {
		return BUILDING.contains(pad) || FLIGHTS.stream().anyMatch(f -> f.from == level && f.pad.equals(pad));
	}

	private static void say(ServerPlayer player, String key, Object... values) {
		player.sendOverlayMessage(Component.translatable("moon.inventors_apprentice." + key, values));
	}

	/** Counts fuel: anything explosive, including his own inventions. Takes up to the given amount. */
	private static int fuel(ServerPlayer player, int take) {
		int found = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			Profile profile = ModContent.ingredient(stack);
			if (profile == null || profile.level("explosive") == 0) continue;
			found += stack.getCount();
			int now = Math.min(take, stack.getCount());
			stack.shrink(now);
			take -= now;
		}
		return found;
	}

	// ---- the quick rocket

	private static boolean build(ServerPlayer player, BlockPos pad) {
		ServerLevel level = player.level();
		for (BlockPos p : BlockPos.betweenClosed(pad.offset(-1, 1, -1), pad.offset(1, 8, 1))) {
			if (!level.getBlockState(p).canBeReplaced() && !level.getBlockState(p).isAir()) {
				say(player, "in_the_way");
				return false;
			}
		}
		for (Item part : MoonContent.parts().values()) if (player.getInventory().countItem(part) == 0) return false;
		Map<String, BlockPos> spots = Map.of("engine", pad.above(1), "fuel_tank", pad.above(2), "window", pad.offset(0, 4, -1), "hull", pad.above(6));
		Profile color = null;
		for (Map.Entry<String, Item> part : MoonContent.parts().entrySet()) {
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				ItemStack stack = player.getInventory().getItem(i);
				if (!stack.is(part.getValue())) continue;
				if (part.getKey().equals("hull")) color = stack.get(ModContent.PROFILE);
				put(level, spots.get(part.getKey()), Block.byItem(part.getValue()).defaultBlockState(), stack);
				stack.consume(1, player);
				break;
			}
		}
		level.setBlockAndUpdate(pad.above(3), MoonContent.SEAT.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
		level.setBlockAndUpdate(pad.offset(1, 3, 0), Blocks.BARREL.defaultBlockState());
		// The parts above are real and safe. The shell is only for looks and drops nothing.
		ItemStack shell = ModContent.make(ModContent.SHELL_ITEM, color, 1);
		List<BlockPos> plates = new ArrayList<>();
		for (int y = 1; y <= 8; y++) {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					boolean corner = x != 0 && z != 0, middle = x == 0 && z == 0;
					boolean door = z == 1 && x == 0 && (y == 3 || y == 4);
					boolean plate = switch (y) {
						case 1 -> corner;
						case 2, 3, 4, 5 -> !middle && !door;
						case 6 -> !middle;
						case 7 -> !corner;
						default -> middle;
					};
					if (plate) plates.add(pad.offset(x, y, z));
				}
			}
		}
		BUILDING.add(pad);
		int wait = 2;
		for (BlockPos plate : plates) {
			Later.in(wait, () -> {
				if (!level.getBlockState(plate).isAir() && !level.getBlockState(plate).canBeReplaced()) return;
				put(level, plate, ModContent.SHELL.defaultBlockState(), shell);
				level.playSound(null, plate, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.25F, 1.4F + level.getRandom().nextFloat() * 0.5F);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, plate.getX() + 0.5, plate.getY() + 0.5, plate.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.1);
			});
			wait += 1;
		}
		Later.in(wait + 1, () -> BUILDING.remove(pad));
		return true;
	}

	private static void put(ServerLevel level, BlockPos pos, BlockState state, ItemStack from) {
		level.setBlockAndUpdate(pos, state);
		if (level.getBlockEntity(pos) instanceof InventionBlockEntity entity) {
			entity.applyComponentsFromItemStack(from);
			entity.setChanged();
		}
	}

	// ---- flying

	public static void sit(ServerPlayer player, BlockPos seat) {
		if (player.isPassenger()) return;
		Display.ItemDisplay chair = temporary(player.level(), Vec3.atLowerCornerOf(seat).add(0.5, 0.45, 0.5));
		player.startRiding(chair, true, true);
	}

	public static void keepTemporary(Entity thing) {
		thing.addTag(TAG);
		KEPT.add(thing);
	}

	public static void dropTemporary(Entity thing) {
		KEPT.remove(thing);
		thing.discard();
	}

	private static Display.ItemDisplay temporary(ServerLevel level, Vec3 at) {
		Display.ItemDisplay thing = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		thing.setPos(at.x, at.y, at.z);
		thing.addTag(TAG);
		CHAIRS.add(thing);
		level.addFreshEntity(thing);
		return thing;
	}

	private static void launch(ServerPlayer player, BlockPos pad) {
		ServerLevel level = player.level();
		Ship ship = Ship.scan(level, pad);
		if (!ship.ready() || !MoonContent.onMoon(player) && !player.hasInfiniteMaterials() && fuel(player, 0) < FUEL) {
			show(player, pad);
			return;
		}
		Flight flight = new Flight(level, pad, player);
		flight.seat = ship.seat();
		player.stopRiding();
		sit(player, ship.seat());
		flight.chair = player.getVehicle();
		aboard(level, ship).forEach(animal -> flight.animals.put(animal, animal.position()));
		FLIGHTS.add(flight);
	}

	private static boolean tick(Flight flight) {
		return flight.flying ? rise(flight) : countdown(flight);
	}

	private static List<LivingEntity> aboard(ServerLevel level, Ship ship) {
		return level.getEntitiesOfClass(LivingEntity.class, ship.box(), e -> !(e instanceof ServerPlayer) && !e.isPassenger());
	}

	/** Animals stay put during the countdown, so nobody's dog hops off an open deck at the last second. */
	private static void holdStill(Flight flight) {
		flight.animals.forEach((animal, spot) -> {
			if (!animal.isAlive() || animal.isPassenger() || animal.level() != flight.from) return;
			if (animal instanceof Mob mob) mob.getNavigation().stop();
			if (animal.position().subtract(spot).horizontalDistanceSqr() > 0.01) animal.teleportTo(spot.x, Math.max(animal.getY(), spot.y), spot.z);
		});
	}

	private static boolean countdown(Flight flight) {
		ServerPlayer pilot = flight.pilot;
		if (pilot.isRemoved() || !pilot.isAlive() || flight.chair == null || pilot.getVehicle() != flight.chair) {
			if (!pilot.isRemoved()) say(pilot, "cancelled");
			return false;
		}
		holdStill(flight);
		int left = COUNTDOWN - flight.tick++;
		if (left > 0) {
			if (left % 20 == 0) {
				title(pilot, Component.literal("" + left / 20), 18);
				flight.from.playSound(null, flight.pad, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 1, 1);
			}
			smoke(flight, left < 40 ? 12 : 3);
			return true;
		}
		return liftoff(flight);
	}

	private static void smoke(Flight flight, int amount) {
		flight.from.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, flight.pad.getX() + 0.5, flight.pad.getY() + 1.1, flight.pad.getZ() + 0.5, amount, 1.2, 0.1, 1.2, 0.02);
		flight.from.sendParticles(ParticleTypes.FLAME, flight.pad.getX() + 0.5, flight.pad.getY() + 1.1, flight.pad.getZ() + 0.5, amount, 0.5, 0.1, 0.5, 0.05);
	}

	private static boolean liftoff(Flight flight) {
		ServerPlayer pilot = flight.pilot;
		MinecraftServer server = flight.from.getServer();
		boolean toMoon = flight.from.dimension() != MoonContent.MOON;
		ServerLevel to = Flights.level(server, toMoon);
		Flights flights = Flights.of(server);
		Ship ship = Ship.scan(flight.from, flight.pad);
		boolean fueled = !toMoon || pilot.hasInfiniteMaterials() || fuel(pilot, 0) >= FUEL;
		if (to == null || !ship.ready() || !fueled || !ship.seat().equals(flight.seat)) {
			say(pilot, "cancelled");
			return false;
		}
		long began = System.nanoTime();
		BlockPos newPad = ship.landing(to, flights.other(!toMoon, flight.pad), flight.pad);
		List<Picture> pictures = pictures(flight.from, ship);
		List<ServerPlayer> riders = flight.from.getPlayers(p -> p == pilot || p.getBoundingBox().intersects(ship.box()) && !p.isSpectator());
		List<LivingEntity> animals = aboard(flight.from, ship);
		if (newPad == null || !ship.move(flight.from, to, newPad)) {
			say(pilot, "no_landing");
			return false;
		}
		if (!to.getBlockState(newPad).is(MoonContent.LAUNCH_PAD)) to.setBlockAndUpdate(newPad, MoonContent.LAUNCH_PAD.defaultBlockState());
		if (toMoon && !pilot.hasInfiniteMaterials()) fuel(pilot, FUEL);
		flights.link(toMoon ? flight.pad : newPad, toMoon ? newPad : flight.pad);
		BlockPos by = newPad.subtract(flight.pad);
		LoggerFactory.getLogger("Inventor's Apprentice").info("Moved a ship of {} blocks and {} animals in {} ms", ship.blocks().size(), animals.size(), (System.nanoTime() - began) / 1_000_000);
		flight.seat = ship.seat().offset(by);
		flight.newPad = newPad;
		for (ServerPlayer rider : riders) {
			flights.leave(rider.getUUID(), toMoon, flight.seat);
			flights.park(rider.getUUID(), toMoon ? newPad : null);
			if (rider != pilot) rider.startRiding(flight.chair, true, true);
		}
		flight.riders.addAll(riders);
		for (LivingEntity animal : animals) {
			Vec3 at = animal.position().add(by.getX(), by.getY(), by.getZ());
			animal.teleport(new TeleportTransition(to, at, Vec3.ZERO, animal.getYRot(), animal.getXRot(), TeleportTransition.DO_NOTHING));
		}
		for (Picture picture : pictures) {
			Display shown = picture.make(flight.from, flight.chair.position());
			shown.addTag(TAG);
			CHAIRS.add(shown);
			flight.from.addFreshEntity(shown);
			shown.startRiding(flight.chair, true, false);
			flight.pictures.add(shown);
		}
		((Display) flight.chair).setPosRotInterpolationDuration(2);
		flight.from.playSound(null, flight.pad, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2, 0.6F);
		flight.flying = true;
		flight.tick = 0;
		return true;
	}

	/** One block of the ship as it looks while rising. */
	private record Picture(BlockState state, ItemStack stack, BlockPos pos) {
		Display make(ServerLevel level, Vec3 chair) {
			Vector3f shift = new Vector3f((float) (pos.getX() - chair.x), (float) (pos.getY() - chair.y), (float) (pos.getZ() - chair.z));
			Display shown;
			if (stack.isEmpty()) {
				Display.BlockDisplay block = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
				block.setBlockState(state);
				shown = block;
			} else {
				Display.ItemDisplay item = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
				item.setItemStack(stack);
				shift.add(0.5F, 0.5F, 0.5F);
				shown = item;
			}
			shown.setTransformation(new Transformation(shift, null, null, null));
			shown.setPos(chair.x, chair.y, chair.z);
			return shown;
		}
	}

	private static List<Picture> pictures(ServerLevel level, Ship ship) {
		List<Picture> list = new ArrayList<>();
		for (BlockPos p : ship.blocks()) {
			boolean seen = false;
			for (Direction side : Direction.values()) seen |= !level.getBlockState(p.relative(side)).isSolidRender();
			if (!seen || list.size() >= MOST_PICTURES) continue;
			ItemStack stack = ItemStack.EMPTY;
			if (level.getBlockEntity(p) instanceof InventionBlockEntity made && made.profile() != null) {
				stack = ModContent.make(level.getBlockState(p).getBlock().asItem(), made.profile(), 1);
			}
			list.add(new Picture(level.getBlockState(p), stack, p));
		}
		return list;
	}

	private static boolean rise(Flight flight) {
		flight.riders.removeIf(Entity::isRemoved);
		if (flight.tick++ < RISE && !flight.riders.isEmpty()) {
			flight.chair.setPos(flight.chair.position().add(0, flight.tick * 0.015, 0));
			for (ServerPlayer rider : flight.riders) if (rider.getVehicle() != flight.chair) rider.startRiding(flight.chair, true, true);
			Vec3 at = flight.chair.position();
			flight.from.sendParticles(ParticleTypes.FLAME, at.x, at.y - 3, at.z, 10, 0.4, 0.2, 0.4, 0.05);
			flight.from.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y - 4, at.z, 6, 0.6, 0.2, 0.6, 0.02);
			if (flight.tick % 6 == 0) flight.from.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, 0.6F);
			return true;
		}
		flight.pictures.forEach(Entity::discard);
		flight.riders.forEach(Launches::arrive);
		return false;
	}

	/** Puts a flying player in the seat of the ship, which is already waiting there. */
	private static void arrive(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		Flights.Spot spot = Flights.of(server).flying(player.getUUID());
		ServerLevel to = spot == null ? null : Flights.level(server, spot.moon());
		if (to == null) return;
		Vec3 at = Vec3.atBottomCenterOf(spot.pos()).add(0, 0.5, 0);
		player.stopRiding();
		player.resetFallDistance();
		player.teleport(new TeleportTransition(to, at, Vec3.ZERO, 180, 0, TeleportTransition.DO_NOTHING));
		Flights.of(server).arrive(player.getUUID());
		title(player, Component.translatable("moon.inventors_apprentice." + (spot.moon() ? "welcome" : "home")), 50);
		Later.in(3, () -> {
			if (player.isRemoved() || player.level() != to) return;
			if (to.getBlockState(spot.pos()).is(MoonContent.SEAT)) sit(player, spot.pos());
			to.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y - 2, at.z, 60, 2.5, 0.2, 2.5, 0.03);
			SoundEvent thud = SoundEvents.GENERIC_EXPLODE.value();
			to.playSound(null, at.x, at.y, at.z, thud, SoundSource.BLOCKS, 0.6F, 0.5F);
		});
	}

	static void title(ServerPlayer player, Component text, int stay) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(2, stay, 10));
		player.connection.send(new ClientboundSetTitleTextPacket(text));
	}

	// ---- never stuck

	/** Moves his parked ship back to Earth if it can still fly and nobody else is in it. Returns its seat there, or null. */
	private static BlockPos bringShipHome(MinecraftServer server, ServerPlayer player) {
		Flights flights = Flights.of(server);
		BlockPos moonPad = flights.parked(player.getUUID());
		ServerLevel moon = Flights.level(server, true), earth = server.overworld();
		if (moonPad == null || moon == null || !moon.getBlockState(moonPad).is(MoonContent.LAUNCH_PAD) || busy(moon, moonPad)) return null;
		Ship ship = Ship.scan(moon, moonPad);
		if (!ship.ready() || !moon.getPlayers(p -> p != player && p.getBoundingBox().intersects(ship.box())).isEmpty()) return null;
		BlockPos old = flights.other(true, moonPad);
		BlockPos pad = ship.landing(earth, old, old == null ? moonPad : old);
		if (pad == null || !ship.move(moon, earth, pad)) return null;
		if (!earth.getBlockState(pad).is(MoonContent.LAUNCH_PAD)) earth.setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
		flights.link(pad, moonPad);
		flights.park(player.getUUID(), null);
		return ship.seat().offset(pad.subtract(moonPad));
	}

	/** Always works from the moon, with or without a ship. */
	public static void callHome(ServerPlayer player) {
		if (!MoonContent.onMoon(player) || FLIGHTS.stream().anyMatch(f -> f.pilot == player || f.riders.contains(player))) return;
		MinecraftServer server = player.level().getServer();
		player.stopRiding();
		BlockPos seat = bringShipHome(server, player);
		player.resetFallDistance();
		if (seat != null) {
			Flights.of(server).leave(player.getUUID(), false, seat);
			arrive(player);
		} else {
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
			title(player, Component.translatable("moon.inventors_apprentice.home"), 50);
		}
	}
}
