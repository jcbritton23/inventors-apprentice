package inventorsapprentice.test;

import com.mojang.blaze3d.platform.InputConstants;
import inventorsapprentice.client.LabScreen;
import inventorsapprentice.client.PadScreen;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.moon.Launches;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Profile;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Not a check: photographs a real crafting table with each rocket part laid out from the easy mixes. */
public class CraftPictures implements FabricClientGameTest {
	private record Part(String name, String material, String shape) {
	}

	private static final List<Part> PARTS = List.of(
			new Part("fuel_tank", "tough=90", "MM MM MM "),
			new Part("window", "tough=50,see_through=50", " M MMM M "),
			new Part("engine", "tough=80,explosive=50,frosty=50", "MMMMRMM M"),
			new Part("hull", "floaty=50,heat_proof=80,disco=50", "MMMM MMMM"));

	private static BlockPos pad;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1708, 960);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set noon");
			context.waitTicks(60);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.getInventory().clearContent();
				BlockPos lab = player.blockPosition().offset(-1, 0, 1);
				player.level().setBlockAndUpdate(lab, ModContent.LAB.defaultBlockState());
				player.openMenu(ModContent.LAB.defaultBlockState().getMenuProvider(player.level(), lab));
				player.containerMenu.getSlot(0).set(new ItemStack(Items.COBBLESTONE, 1));
				player.containerMenu.getSlot(1).set(new ItemStack(Items.COBBLESTONE, 1));
			});
			context.waitForScreen(LabScreen.class);
			context.waitTicks(10);
			context.takeScreenshot("craft_0_before");
			context.clickScreenButton("lab.inventors_apprentice.mix");
			context.waitTicks(50);
			context.takeScreenshot("craft_0_lab");
			for (Part part : PARTS) {
				world.getServer().runOnServer(server -> {
					ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
					player.closeContainer();
					player.getInventory().clearContent();
					BlockPos table = player.blockPosition().offset(1, 0, 1);
					player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
					player.openMenu(Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(player.level(), table));
					Profile profile = Profile.parse(part.material());
					for (int i = 0; i < 9; i++) {
						char c = part.shape().charAt(i);
						if (c == 'M') player.containerMenu.getSlot(i + 1).set(ModContent.make(ModContent.MATERIAL, profile, 1));
						if (c == 'R') player.containerMenu.getSlot(i + 1).set(new ItemStack(Items.REDSTONE));
					}
					player.containerMenu.broadcastChanges();
				});
				context.waitForScreen(CraftingScreen.class);
				context.waitTicks(15);
				boolean made = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().containerMenu.getSlot(0).getItem().is(MoonContent.parts().get(part.name())));
				if (!made) throw new AssertionError("The crafting table did not make a " + part.name());
				context.takeScreenshot("craft_" + part.name());
			}
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				for (int i = 0; i < 9; i++) player.containerMenu.getSlot(i + 1).set(new ItemStack(i < 3 ? Items.IRON_INGOT : i == 4 ? Items.REDSTONE : Items.COBBLESTONE));
				player.containerMenu.broadcastChanges();
			});
			context.waitTicks(10);
			if (!world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().containerMenu.getSlot(0).getItem().is(MoonContent.LAUNCH_PAD_ITEM))) throw new AssertionError("No launch pad");
			context.takeScreenshot("craft_pad");
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.closeContainer();
				player.getInventory().clearContent();
				pad = player.blockPosition().offset(0, 0, -9);
				player.level().setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
				for (Part part : PARTS) player.getInventory().add(ModContent.make(MoonContent.parts().get(part.name()), Profile.parse(part.material()), 1));
				player.getInventory().add(new ItemStack(Items.GUNPOWDER, 4));
			});
			context.getInput().lookAt(180.0F, -14.0F);
			context.waitTicks(20);
			world.getServer().runOnServer(server -> Launches.show(server.getPlayerList().getPlayers().getFirst(), pad));
			context.waitForScreen(PadScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("craft_build");
			context.clickScreenButton("moon.inventors_apprentice.build");
			context.waitTicks(120);
			context.takeScreenshot("craft_rocket");
			world.getServer().runOnServer(server -> Launches.show(server.getPlayerList().getPlayers().getFirst(), pad));
			context.waitForScreen(PadScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("craft_launch");
			context.setScreen(() -> null);
			context.waitTicks(5);
			// The seat recipe.
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				BlockPos table = player.blockPosition().offset(1, 0, 1);
				player.openMenu(Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(player.level(), table));
				var wool = Items.WOOL.asList().getFirst();
				for (int at : new int[] {1, 4, 5}) player.containerMenu.getSlot(at).set(new ItemStack(wool));
				for (int at : new int[] {7, 8}) player.containerMenu.getSlot(at).set(new ItemStack(Items.OAK_PLANKS));
				player.containerMenu.broadcastChanges();
			});
			context.waitForScreen(CraftingScreen.class);
			context.waitTicks(10);
			if (!world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().containerMenu.getSlot(0).getItem().is(MoonContent.SEAT.asItem()))) throw new AssertionError("No seat");
			context.takeScreenshot("craft_seat");
			// Placing the first block of his own ship by hand, with Shift, which also works in version 0.6.0.
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.closeContainer();
				player.getInventory().clearContent();
				player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.OAK_PLANKS, 32));
				BlockPos.betweenClosed(pad.offset(-2, 0, -2), pad.offset(2, 10, 2)).forEach(p -> player.level().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState()));
				pad = player.blockPosition().offset(0, 0, -1);
				player.level().setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
			});
			context.getInput().lookAt(180.0F, 38.0F);
			context.waitTicks(20);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(10);
			boolean opened = context.computeOnClient(client -> client.gui.screen() instanceof PadScreen);
			boolean placed = world.getServer().computeOnServer(server -> !server.getPlayerList().getPlayers().getFirst().level().getBlockState(pad.above()).isAir());
			System.out.println("[craft] plain click: opened=" + opened + " placed=" + placed);
			context.setScreen(() -> null);
			context.waitTicks(5);
			context.getInput().holdKey(InputConstants.KEY_LSHIFT);
			context.getInput().lookAt(180.0F, 17.0F);
			context.waitTicks(5);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(10);
			opened = context.computeOnClient(client -> client.gui.screen() instanceof PadScreen);
			placed = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().level().getBlockState(pad.above()).is(Blocks.OAK_PLANKS));
			System.out.println("[craft] shift click: opened=" + opened + " placed=" + placed);
			if (opened || !placed) throw new AssertionError("Shift and right-click did not put the block on the pad");
			context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
			// A small ship of his own.
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				var level = player.level();
				level.setBlockAndUpdate(pad.above(), Blocks.AIR.defaultBlockState());
				level.setBlockAndUpdate(pad, Blocks.AIR.defaultBlockState());
				pad = player.blockPosition().offset(0, 0, -4);
				level.setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
				level.setBlockAndUpdate(pad.above(), Blocks.OAK_PLANKS.defaultBlockState());
			});
			context.getInput().lookAt(180.0F, 5.0F);
			context.waitTicks(120);
			context.takeScreenshot("craft_shift");
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				var level = player.level();
				level.setBlockAndUpdate(pad.above(), Blocks.AIR.defaultBlockState());
				level.setBlockAndUpdate(pad, Blocks.AIR.defaultBlockState());
				pad = player.blockPosition().offset(0, 0, -8);
				level.setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
				for (int x = -4; x <= 4; x++) for (int z = -1; z <= 1; z++) level.setBlockAndUpdate(pad.offset(x, Math.abs(x) == 4 ? 2 : 1, z), Blocks.OAK_PLANKS.defaultBlockState());
				for (int y = 2; y <= 7; y++) level.setBlockAndUpdate(pad.offset(0, y, -1), Blocks.OAK_LOG.defaultBlockState());
				for (int x = -2; x <= 2; x++) for (int y = 4; y <= 6; y++) level.setBlockAndUpdate(pad.offset(x, y, 0), net.minecraft.world.level.block.Block.byItem(Items.WOOL.asList().getFirst()).defaultBlockState());
				String[] row = {"engine", "fuel_tank", "hull", "window"};
				int[] at = {-2, -1, 1, 2};
				for (int i = 0; i < 4; i++) {
					String name = row[i];
					Part part = PARTS.stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
					BlockPos spot = pad.offset(at[i], 2, 1);
					level.setBlockAndUpdate(spot, net.minecraft.world.level.block.Block.byItem(MoonContent.parts().get(name)).defaultBlockState());
					if (level.getBlockEntity(spot) instanceof inventorsapprentice.content.InventionBlockEntity e) {
						e.applyComponentsFromItemStack(ModContent.make(MoonContent.parts().get(name), Profile.parse(part.material()), 1));
						e.setChanged();
					}
				}
				level.setBlockAndUpdate(pad.offset(0, 2, 1), MoonContent.SEAT.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH));
				player.getInventory().clearContent();
				player.getInventory().add(new ItemStack(Items.GUNPOWDER, 4));
			});
			context.getInput().lookAt(180.0F, -14.0F);
			context.waitTicks(120);
			context.takeScreenshot("craft_own");
			var ship = world.getServer().computeOnServer(server -> inventorsapprentice.moon.Ship.scan(server.getPlayerList().getPlayers().getFirst().level(), pad));
			if (!ship.ready()) throw new AssertionError("Own ship not ready: " + ship.missing() + " " + ship.problem());
			context.setScreen(() -> null);
			context.waitTicks(5);
		}
	}
}
