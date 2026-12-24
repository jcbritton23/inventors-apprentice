package inventorsapprentice.test;

import inventorsapprentice.client.PadScreen;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.moon.Launches;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.moon.Ship;
import inventorsapprentice.rules.Profile;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** Builds a rocket, flies to the moon and back, and tries every way of getting home. */
public class MoonTrip implements FabricClientGameTest {
	private static final Map<String, String> MATERIALS = Map.of("hull", "floaty=60,heat_proof=90", "engine", "tough=90,explosive=60", "fuel_tank", "tough=60,bouncy=70", "window", "tough=30,see_through=80");
	private BlockPos pad;

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void need(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}

	private static void supplies(ServerPlayer player) {
		MATERIALS.forEach((part, profile) -> player.getInventory().add(ModContent.make(MoonContent.parts().get(part), Profile.parse(profile), 1)));
		player.getInventory().add(new ItemStack(Items.GUNPOWDER, 5));
	}

	private void press(ClientGameTestContext context, TestSingleplayerContext world, String button) {
		world.getServer().runOnServer(server -> Launches.show(player(server), player(server).level().dimension() == MoonContent.MOON ? here(player(server)) : pad));
		context.waitForScreen(PadScreen.class);
		context.waitTicks(3);
		context.clickScreenButton("moon.inventors_apprentice." + button);
	}

	/** The pad under the ship he is in. */
	private static BlockPos here(ServerPlayer player) {
		return BlockPos.betweenClosedStream(player.blockPosition().offset(-5, -13, -5), player.blockPosition().offset(5, 3, 5))
				.filter(p -> player.level().getBlockState(p).is(MoonContent.LAUNCH_PAD)).map(BlockPos::immutable).findFirst().orElseThrow();
	}

	private static void waitFor(ClientGameTestContext context, TestSingleplayerContext world, boolean moon) {
		for (int i = 0; i < 60; i++) {
			context.waitTicks(10);
			if (world.getServer().computeOnServer(server -> MoonContent.onMoon(player(server)) == moon && player(server).isPassenger() && player(server).tickCount > 0
					&& inventorsapprentice.moon.Flights.of(server).flying(player(server).getUUID()) == null)) return;
		}
		throw new AssertionError("Never arrived at " + (moon ? "the moon" : "Earth"));
	}

	/** Every pig in either world, for the log. */
	private static String pigs(MinecraftServer server) {
		StringBuilder text = new StringBuilder();
		for (ServerLevel level : server.getAllLevels()) level.getEntities(net.minecraft.world.entity.EntityTypes.PIG, p -> true).forEach(p -> text.append(level.dimension().identifier()).append(' ').append(p.position()).append("; "));
		return text.toString();
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				pad = player.blockPosition().offset(0, 0, -8);
				player.level().setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
				supplies(player);
				Journal.of(server).record(server, Profile.parse("bouncy=70"), "Tester", "x");
				Journal.of(server).rename(server, "bouncy=70", "Still Here", -1);
			});
			context.getInput().lookAt(180.0F, -10.0F);
			context.waitTicks(20);
			world.getServer().runOnServer(server -> Launches.show(player(server), pad));
			context.waitForScreen(PadScreen.class);
			context.waitTicks(3);
			context.takeScreenshot("moon_1_pad");
			context.clickScreenButton("moon.inventors_apprentice.build");
			context.waitTicks(80);
			context.takeScreenshot("moon_2_rocket");
			world.getServer().runOnServer(server -> {
				Ship ship = Ship.scan(player(server).level(), pad);
				need(ship.ready(), "quick rocket should be ready: " + ship.problem() + ship.missing());
				((BarrelBlockEntity) player(server).level().getBlockEntity(pad.offset(1, 3, 0))).setItem(0, new ItemStack(Items.DIAMOND, 9));
			});
			world.getServer().runOnServer(server -> {
				BlockPos seat = pad.above(3);
				var was = player(server).level().getBlockState(seat);
				player(server).level().setBlockAndUpdate(seat, Blocks.OAK_PLANKS.defaultBlockState());
				Launches.show(player(server), pad);
				player(server).level().setBlockAndUpdate(seat, was);
			});
			context.waitForScreen(PadScreen.class);
			context.waitTicks(3);
			context.takeScreenshot("moon_2b_needs_seat");
			context.setScreen(() -> null);
			world.getServer().runOnServer(server -> Launches.show(player(server), pad));
			context.waitForScreen(PadScreen.class);
			context.waitTicks(3);
			context.takeScreenshot("moon_3_ready");
			context.clickScreenButton("moon.inventors_apprentice.launch");
			context.waitTicks(50);
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			context.waitTicks(80);
			context.takeScreenshot("moon_4_liftoff");
			context.waitTicks(70);
			need(world.getServer().computeOnServer(server -> inventorsapprentice.moon.Flights.of(server).flying(player(server).getUUID()) != null && player(server).isPassenger()), "he should still be flying, in his seat, 5 seconds after liftoff");
			System.out.println("[moon] 5 seconds up, " + (int) (world.getServer().computeOnServer(server -> player(server).getY()) - pad.getY()) + " blocks high");
			context.takeScreenshot("moon_4b_high");
			waitFor(context, world, true);
			context.waitTicks(60);
			context.takeScreenshot("moon_5_landed");
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				BlockPos there = here(player);
				need(Ship.scan(player.level(), there).ready(), "ship should be whole on the moon");
				need(((BarrelBlockEntity) player.level().getBlockEntity(there.offset(1, 3, 0))).getItem(0).getCount() == 9, "cargo should arrive");
				need(Ship.scan(server.overworld(), pad).blocks().isEmpty() && server.overworld().getBlockState(pad).is(MoonContent.LAUNCH_PAD), "Earth keeps only the pad");
				need(player.getInventory().countItem(Items.GUNPOWDER) == 3, "fuel should cost 4 of the 5 plus 2 from the starter kit, left " + player.getInventory().countItem(Items.GUNPOWDER));
				player.stopRiding();
				player.teleportTo(there.getX() + 9.5, player.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, there.getX() + 9, there.getZ() + 9), there.getZ() + 9.5);
			});
			context.getInput().lookAt(135.0F, -15.0F);
			context.waitTicks(40);
			context.takeScreenshot("moon_6_surface");
			double ground = context.computeOnClient(client -> client.player.getY()), best = ground;
			context.getInput().holdKeyFor(options -> options.keyJump, 2);
			for (int i = 0; i < 40; i++) {
				context.waitTick();
				best = Math.max(best, context.computeOnClient(client -> client.player.getY()));
			}
			System.out.println("[moon] jump height " + (best - ground));
			need(best - ground > 2.5, "moon jump should be high, was " + (best - ground));
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				BlockPos there = BlockPos.betweenClosedStream(player.blockPosition().offset(-12, -8, -12), player.blockPosition().offset(-6, 8, -6)).filter(p -> player.level().getBlockState(p).is(MoonContent.LAUNCH_PAD)).map(BlockPos::immutable).findFirst().orElseThrow();
				player.teleportTo(there.getX() + 0.5, there.getY() + 3.6, there.getZ() + 0.5);
			});
			context.waitTicks(5);
			press(context, world, "fly_home");
			waitFor(context, world, false);
			world.getServer().runOnServer(server -> need(Ship.scan(server.overworld(), pad).ready(), "should land on the same pad at home"));
			System.out.println("[moon] round trip ok");

			// Ship broken on the moon: Call home still works.
			world.getServer().runOnServer(server -> player(server).getInventory().add(new ItemStack(Items.GUNPOWDER, 20)));
			press(context, world, "launch");
			waitFor(context, world, true);
			world.getServer().runOnServer(server -> player(server).level().setBlockAndUpdate(here(player(server)).above(), Blocks.AIR.defaultBlockState()));
			press(context, world, "call_home");
			context.waitTicks(20);
			world.getServer().runOnServer(server -> {
				need(!MoonContent.onMoon(player(server)) && player(server).isAlive(), "Call home should work without a ship");
				need(player(server).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) > 0.07, "gravity should be back to normal");
				supplies(player(server));
				player(server).teleportTo(pad.getX() + 0.5, pad.getY(), pad.getZ() + 5.5);
			});
			System.out.println("[moon] call home without ship ok");

			// Dying there brings the ship back.
			context.waitTicks(10);
			press(context, world, "build");
			context.waitTicks(80);
			press(context, world, "launch");
			waitFor(context, world, true);
			world.getServer().runOnServer(server -> player(server).kill(player(server).level()));
			context.waitTicks(10);
			context.runOnClient(client -> client.player.respawn());
			context.waitTicks(20);
			context.setScreen(() -> null);
			world.getServer().runOnServer(server -> {
				need(!MoonContent.onMoon(player(server)) && player(server).isAlive(), "should wake up on Earth");
				need(Ship.scan(server.overworld(), pad).ready(), "the ship should come back too");
				player(server).getInventory().add(new ItemStack(Items.GUNPOWDER, 8));
				// A ship no sensible person would build: a wide wooden deck, glass posts, a chest, and a pig.
				ServerLevel level = server.overworld();
				Ship.scan(level, pad).blocks().forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32 | 256 | 512));
				for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.setBlockAndUpdate(pad.offset(x, 1, z), Blocks.OAK_PLANKS.defaultBlockState());
				for (int y = 2; y <= 12; y++) level.setBlockAndUpdate(pad.offset(-4, y, -4), Blocks.GLASS.defaultBlockState());
				int spot = -3;
				for (String part : MATERIALS.keySet()) {
					BlockPos at = pad.offset(spot, 2, -3);
					level.setBlockAndUpdate(at, net.minecraft.world.level.block.Block.byItem(MoonContent.parts().get(part)).defaultBlockState());
					level.getBlockEntity(at).applyComponentsFromItemStack(ModContent.make(MoonContent.parts().get(part), Profile.parse(MATERIALS.get(part)), 1));
					spot += 2;
				}
				level.setBlockAndUpdate(pad.offset(0, 2, 0), MoonContent.SEAT.defaultBlockState());
				level.setBlockAndUpdate(pad.offset(3, 2, 3), Blocks.CHEST.defaultBlockState());
				((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(pad.offset(3, 2, 3))).setItem(0, new ItemStack(Items.CAKE));
				net.minecraft.world.entity.EntityTypes.PIG.spawn(level, pad.offset(2, 2, 0), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				player(server).teleportTo(pad.getX() + 0.5, pad.getY(), pad.getZ() + 5.5);
			});
			System.out.println("[moon] dying there ok");

			// Quit in the middle of liftoff.
			context.waitTicks(10);
			press(context, world, "launch");
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			context.waitTicks(130);
			context.takeScreenshot("moon_8_custom_liftoff");
			System.out.println("[moon] pad " + pad + " pigs mid-flight: " + world.getServer().computeOnServer(MoonTrip::pigs));
			need(world.getServer().computeOnServer(server -> inventorsapprentice.moon.Flights.of(server).flying(player(server).getUUID()) != null), "should be mid-flight now");
		}
		try (TestSingleplayerContext world = save.open()) {
			waitFor(context, world, true);
			context.waitTicks(20);
			world.getServer().runOnServer(server -> {
				BlockPos there = here(player(server));
				Ship ship = Ship.scan(player(server).level(), there);
				need(ship.ready() && ship.blocks().size() == 98, "the whole custom ship should be waiting after quitting mid-flight, got " + ship.blocks().size() + ship.missing() + ship.problem());
				need(((net.minecraft.world.level.block.entity.ChestBlockEntity) player(server).level().getBlockEntity(there.offset(3, 2, 3))).getItem(0).is(Items.CAKE), "the cake should arrive");
				System.out.println("[moon] pad there " + there + " pigs after reopening: " + pigs(server));
				need(!player(server).level().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, ship.box().inflate(4)).isEmpty(), "the pig should arrive");
				need(Journal.of(server).get(Profile.parse("bouncy=70")).name().equals("Still Here"), "names should survive closing the world");
			});
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			context.waitTicks(5);
			context.takeScreenshot("moon_7_reopened");
			System.out.println("[moon] quit mid-flight and reopen ok, names kept");
		}
	}
}
