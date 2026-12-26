package inventorsapprentice.test;

import inventorsapprentice.client.JournalScreen;
import inventorsapprentice.client.LabScreen;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Mixer;
import inventorsapprentice.rules.Profile;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The meteorite, the Moon Gates, the Moon Lab, and what is in the ground up there. */
public class MoonLife implements FabricClientGameTest {
	private BlockPos earthGate, moonGate;

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void need(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}

	private static BlockPos putGate(ServerPlayer player, int dx) {
		ServerLevel level = player.level();
		int x = player.getBlockX() + dx, z = player.getBlockZ();
		BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
		level.setBlockAndUpdate(pos, MoonContent.MOON_GATE.defaultBlockState());
		MoonContent.MOON_GATE.setPlacedBy(level, pos, level.getBlockState(pos), player, new ItemStack(MoonContent.MOON_GATE));
		return pos;
	}

	private static void standOn(ServerPlayer player, BlockPos gate) {
		player.teleportTo(gate.getX() + 0.5, gate.getY() + 0.32, gate.getZ() + 0.5);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set midnight");
			world.getServer().runOnServer(server -> {
				for (int i = 1; i <= 9; i++) Journal.of(server).record(server, Profile.parse("bouncy=" + (20 + i)), "Tester", "1*minecraft:slime_ball+1*minecraft:string");
			});
			context.waitTicks(100);
			need(world.getServer().computeOnServer(server -> Journal.of(server).story().meteor().isEmpty()), "9 inventions is too early for a meteorite");
			context.setScreen(JournalScreen::new);
			context.waitTicks(3);
			context.takeScreenshot("life_0_journal_before");
			context.setScreen(() -> null);
			world.getServer().runOnServer(server -> BlockPos.betweenClosed(player(server).blockPosition().offset(-9, 3, -9), player(server).blockPosition().offset(9, 3, 9)).forEach(p -> player(server).level().setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())));
			context.waitTicks(20);
			world.getServer().runOnServer(server -> Journal.of(server).record(server, Profile.parse("bouncy=70"), "Tester", "1*minecraft:slime_ball+1*minecraft:string"));
			context.waitTicks(100);
			world.getServer().runOnServer(server -> {
				need(player(server).level().getEntitiesOfClass(Display.BlockDisplay.class, new AABB(player(server).blockPosition()).inflate(250)).isEmpty() && Journal.of(server).story().meteor().isEmpty(), "it should wait until he is outside");
				BlockPos.betweenClosed(player(server).blockPosition().offset(-9, 3, -9), player(server).blockPosition().offset(9, 3, 9)).forEach(p -> player(server).level().removeBlock(p, false));
			});
			boolean seen = false, landed = false;
			for (int i = 0; i < 100 && !landed; i++) {
				context.waitTicks(3);
				Vec3 rock = world.getServer().computeOnServer(server -> {
					var found = player(server).level().getEntitiesOfClass(Display.BlockDisplay.class, new AABB(player(server).blockPosition()).inflate(250));
					return found.isEmpty() ? null : found.getFirst().position();
				});
				if (rock != null && !seen) {
					for (int shot = 0; shot < 5; shot++) {
						Vec3 now = world.getServer().computeOnServer(server -> {
							var found = player(server).level().getEntitiesOfClass(Display.BlockDisplay.class, new AABB(player(server).blockPosition()).inflate(250));
							return found.isEmpty() ? null : found.getFirst().position();
						});
						if (now == null) break;
						Vec3 way = now.subtract(context.computeOnClient(client -> client.player.getEyePosition()));
						context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) (shot == 4 ? -12 : -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()))));
						context.waitTicks(4);
						context.takeScreenshot("life_1_meteor" + shot);
						context.waitTicks(14);
					}
					seen = true;
				}
				landed = world.getServer().computeOnServer(server -> Journal.of(server).story().meteor().isPresent());
			}
			need(seen && landed, "a meteorite should fall on the 10th invention, once he is outside, seen " + seen + " landed " + landed);
			context.waitTicks(60);
			Vec3 crater = world.getServer().computeOnServer(server -> Vec3.atCenterOf(Journal.of(server).story().meteor().orElseThrow())).subtract(context.computeOnClient(client -> client.player.getEyePosition()));
			context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-crater.x, crater.z)), -15.0F);
			context.waitTicks(5);
			context.takeScreenshot("life_1b_beam");
			BlockPos capsule = world.getServer().computeOnServer(server -> Journal.of(server).story().meteor().orElseThrow());
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				double far = Math.sqrt(player.distanceToSqr(Vec3.atCenterOf(capsule)));
				int metal = 0;
				for (BlockPos p : BlockPos.betweenClosed(capsule.offset(-4, -5, -4), capsule.offset(4, 3, 4))) if (player.level().getBlockState(p).is(MoonContent.STARMETAL)) metal++;
				System.out.println("[life] meteorite " + (int) far + " blocks away with " + metal + " starmetal");
				need(player.level().getBlockState(capsule).is(MoonContent.CAPSULE), "capsule should be in the crater");
				need(metal >= 5 && metal <= 10, "starmetal in the crater: " + metal);
				need(far > 30 && player.getHealth() == player.getMaxHealth(), "it should land well away from him");
				player.teleportTo(capsule.getX() + 0.5, capsule.getY() + 7, capsule.getZ() + 9.5);
				player.getAbilities().mayfly = true;
				player.getAbilities().flying = true;
				player.onUpdateAbilities();
			});
			context.getInput().lookAt(180.0F, 38.0F);
			context.waitTicks(60);
			context.takeScreenshot("life_2_crater");
			context.setScreen(JournalScreen::new);
			context.waitTicks(3);
			context.takeScreenshot("life_3_journal_look");
			context.setScreen(() -> null);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				ServerLevel level = player.level();
				level.getBlockState(capsule).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(capsule), net.minecraft.core.Direction.UP, capsule, false));
				need(level.getBlockState(capsule).isAir() && Journal.of(server).story().plans(), "opening the capsule should give the plans");
				need(level.getEntitiesOfClass(ItemEntity.class, new AABB(capsule).inflate(6)).stream().filter(e -> e.getItem().is(Items.GUNPOWDER)).mapToInt(e -> e.getItem().getCount()).sum() == 5, "and 5 gunpowder: 1 for the engine and 4 to fly");
				player.getAbilities().flying = false;
				player.onUpdateAbilities();
				player.teleportTo(capsule.getX() + 14.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, capsule.getX() + 14, capsule.getZ()), capsule.getZ() + 0.5);
				earthGate = putGate(player, 2);
				need(!Journal.of(server).story().moon(), "nobody has been to the moon yet");
			});
			context.waitTicks(10);
			context.takeScreenshot("life_4_plans");
			world.getServer().runCommand("execute in inventors_apprentice:moon run tp @a 300 120 300");
			context.waitTicks(60);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				need(MoonContent.onMoon(player), "should be on the moon");
				need(Journal.of(server).story().moon(), "the Journal should know");
				moonGate = putGate(player, 2);
				standOn(player, moonGate);
			});
			context.waitTicks(20);
			context.takeScreenshot("life_5_gate");
			context.waitTicks(50);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				need(!MoonContent.onMoon(player) && player.blockPosition().equals(earthGate), "gate should lead to Earth, he is at " + player.blockPosition() + " not " + earthGate);
			});
			context.waitTicks(80);
			need(world.getServer().computeOnServer(server -> !MoonContent.onMoon(player(server))), "standing still should not send him straight back");
			world.getServer().runOnServer(server -> player(server).teleportTo(earthGate.getX() + 3.5, earthGate.getY(), earthGate.getZ() + 0.5));
			context.waitTicks(5);
			world.getServer().runOnServer(server -> standOn(player(server), earthGate));
			context.waitTicks(70);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				need(MoonContent.onMoon(player) && player.blockPosition().equals(moonGate), "and back to the moon");
				// A missing partner must not strand or crash anything.
				server.overworld().removeBlock(earthGate, false);
				player.teleportTo(moonGate.getX() + 3.5, moonGate.getY() + 1, moonGate.getZ() + 0.5);
			});
			context.waitTicks(5);
			world.getServer().runOnServer(server -> standOn(player(server), moonGate));
			context.waitTicks(70);
			need(world.getServer().computeOnServer(server -> MoonContent.onMoon(player(server))), "a gate with no partner does nothing");
			System.out.println("[life] gates ok");

			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				ServerLevel level = player.level();
				Map<String, Integer> counts = new TreeMap<>();
				int chunks = 0;
				for (int cx = -3; cx <= 3; cx++) {
					for (int cz = -3; cz <= 3; cz++) {
						var chunk = level.getChunk((player.getBlockX() >> 4) + cx, (player.getBlockZ() >> 4) + cz);
						chunks++;
						for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), 1, chunk.getPos().getMinBlockZ(), chunk.getPos().getMinBlockX() + 15, 110, chunk.getPos().getMinBlockZ() + 15)) {
							Block block = chunk.getBlockState(p).getBlock();
							for (Block stone : new Block[] {MoonContent.FLIPSTONE, MoonContent.BLINKSTONE, MoonContent.SNOOZESTONE, MoonContent.STARMETAL}) {
								if (block != stone) continue;
								counts.merge(stone.getDescriptionId(), 1, Integer::sum);
								if (chunk.getBlockState(p.above()).isAir()) counts.merge(stone.getDescriptionId() + " in the open", 1, Integer::sum);
							}
						}
					}
				}
				System.out.println("[life] moon blocks in " + chunks + " chunks: " + counts);
				need(counts.size() >= 4, "all four materials should be up there: " + counts);
				BlockPos base = player.blockPosition();
				Block[] row = {MoonContent.FLIPSTONE, MoonContent.BLINKSTONE, MoonContent.SNOOZESTONE, MoonContent.STARMETAL, MoonContent.CAPSULE, MoonContent.MOON_LAB, MoonContent.MOON_GATE};
				for (int i = 0; i < row.length; i++) level.setBlockAndUpdate(base.offset(i - 3, 1, -4), row[i].defaultBlockState());
			});
			context.getInput().lookAt(180.0F, 5.0F);
			context.waitTicks(20);
			context.takeScreenshot("life_6_materials");
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				BlockPos lab = player.blockPosition().offset(2, 1, -4);
				player.openMenu(MoonContent.MOON_LAB.defaultBlockState().getMenuProvider(player.level(), lab));
				player.containerMenu.getSlot(0).set(new ItemStack(Items.REDSTONE, 2));
				player.containerMenu.getSlot(1).set(new ItemStack(Items.WOOL.asList().get(5), 1));
			});
			context.waitForScreen(LabScreen.class);
			context.waitTicks(5);
			context.clickScreenButton("lab.inventors_apprentice.mix");
			context.waitTicks(40);
			context.takeScreenshot("life_7_moon_lab");
			world.getServer().runOnServer(server -> {
				Profile made = player(server).containerMenu.getSlot(2).getItem().get(ModContent.PROFILE);
				need(made != null && made.equals(Mixer.mix(Profile.parse("electric=60"), 2, Profile.parse("bouncy=60"), 1, true).profile()), "the Moon Lab should roll moon powers, made " + made);
				need(Journal.of(server).get(made).recipes().stream().anyMatch(r -> r.startsWith("moon!")), "the recipe should say Moon Lab");
			});
			context.setScreen(JournalScreen::new);
			context.waitTicks(5);
			context.takeScreenshot("life_8_moon_journal");
			context.setScreen(() -> null);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				BlockPos at = player.blockPosition().above(20);
				player.level().setBlockAndUpdate(at.east(), net.minecraft.world.level.block.Blocks.SLIME_BLOCK.defaultBlockState());
				var extras = inventorsapprentice.power.Touching.extras(player.level(), at, Profile.parse("electric=80"));
				String rolled = Mixer.mix(Profile.parse("electric=80"), 1, Profile.parse("bouncy=90"), 1, true).bonus();
				need(extras.keySet().equals(java.util.Set.of(rolled.isEmpty() ? "bouncy" : rolled)), "electric beside slime should do what the Moon Lab says, was " + extras);
				player.level().setBlockAndUpdate(at.east(), MoonContent.MOON_DUST.defaultBlockState());
				extras = inventorsapprentice.power.Touching.extras(player.level(), at, Profile.parse("bouncy=80"));
				rolled = Mixer.mix(Profile.parse("bouncy=80"), 1, Profile.parse("floaty=60"), 1, true).bonus();
				need(extras.containsKey(rolled.isEmpty() ? "floaty" : rolled), "moon dust should count as floaty, was " + extras);
			});
			System.out.println("[life] moon lab ok");
		}
	}
}
