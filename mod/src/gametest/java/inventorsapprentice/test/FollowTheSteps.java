package inventorsapprentice.test;

import com.mojang.blaze3d.platform.InputConstants;
import inventorsapprentice.client.JournalScreen;
import inventorsapprentice.client.LabScreen;
import inventorsapprentice.client.PadScreen;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Clues;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Profile;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** A child with only the listed materials does exactly what the Rocket page says, and nothing else, and has to end up on the moon. */
public class FollowTheSteps implements FabricClientGameTest {
	private static BlockPos pad;

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static int held(ServerPlayer player, Profile profile) {
		int found = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(ModContent.MATERIAL) && profile.equals(stack.get(ModContent.PROFILE))) found += stack.getCount();
		}
		return found;
	}

	/** Takes things out of his pockets, and fails if he does not have them. */
	private static ItemStack take(ServerPlayer player, ItemStack like, int count) {
		Predicate<ItemStack> same = s -> ItemStack.isSameItemSameComponents(s, like);
		ItemStack taken = like.copyWithCount(count);
		for (int i = 0; i < player.getInventory().getContainerSize() && count > 0; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!same.test(stack)) continue;
			int now = Math.min(count, stack.getCount());
			stack.shrink(now);
			count -= now;
		}
		if (count > 0) throw new AssertionError("He ran out of " + like);
		return taken;
	}

	private static ItemStack material(Profile profile) {
		return ModContent.make(ModContent.MATERIAL, profile, 1);
	}

	private static void craft(ClientGameTestContext context, TestSingleplayerContext world, String shape, java.util.Map<Character, ItemStack> key, Item wanted) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server);
			BlockPos table = player.blockPosition().offset(1, 0, 1);
			player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
			player.openMenu(Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(player.level(), table));
			for (int i = 0; i < 9; i++) if (shape.charAt(i) != ' ') player.containerMenu.getSlot(i + 1).set(take(player, key.get(shape.charAt(i)), 1));
			player.containerMenu.broadcastChanges();
		});
		context.waitForScreen(CraftingScreen.class);
		context.waitTicks(3);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server);
			if (!player.containerMenu.getSlot(0).getItem().is(wanted)) throw new AssertionError("Crafting made " + player.containerMenu.getSlot(0).getItem() + " and not " + wanted);
			player.containerMenu.quickMoveStack(player, 0);
			player.closeContainer();
			if (player.getInventory().countItem(wanted) != 1) throw new AssertionError("He should have one " + wanted);
		});
		context.waitTicks(3);
	}

	private static void page(ClientGameTestContext context, String picture, String... buttons) {
		context.setScreen(JournalScreen::new);
		context.waitTicks(2);
		context.clickScreenButton("moon.inventors_apprentice.rocket");
		for (String button : buttons) context.clickScreenButton(button);
		context.waitTicks(3);
		context.takeScreenshot(picture);
		context.setScreen(() -> null);
		context.waitTicks(2);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				player.getInventory().clearContent();
				Journal.of(server).findPlans(server);
				List.of(new ItemStack(Items.COBBLESTONE, 10), new ItemStack(Items.GLASS), new ItemStack(Items.BRICK, 2), new ItemStack(Items.FEATHER, 2),
						new ItemStack(Items.REDSTONE, 2), new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.GUNPOWDER, 4)).forEach(player.getInventory()::add);
			});
			context.waitTicks(20);
			page(context, "steps_1_start");
			int mixes = 0;
			for (String part : Clues.PARTS) {
				for (int go = 0; go < 9; go++) {
					Profile ready = world.getServer().computeOnServer(server -> Clues.ready(Journal.of(server).entries(), part, p -> held(player(server), p)));
					if (ready != null) break;
					world.getServer().runOnServer(server -> {
						ServerPlayer player = player(server);
						Clues.Step step = Clues.steps(Journal.of(server).entries(), part, p -> held(player, p)).stream().filter(s -> !s.done()).findFirst().orElseThrow();
						BlockPos lab = player.blockPosition().offset(-1, 0, 1);
						player.level().setBlockAndUpdate(lab, ModContent.LAB.defaultBlockState());
						player.openMenu(ModContent.LAB.defaultBlockState().getMenuProvider(player.level(), lab));
						player.containerMenu.getSlot(0).set(take(player, step.first(), step.join() ? 2 : 1));
						player.containerMenu.getSlot(1).set(take(player, step.second(), 1));
					});
					context.waitForScreen(LabScreen.class);
					context.waitTicks(5);
					context.clickScreenButton("lab.inventors_apprentice.mix");
					context.waitTicks(50);
					world.getServer().runOnServer(server -> {
						if (player(server).containerMenu.getSlot(2).getItem().isEmpty()) throw new AssertionError("The Lab made nothing for the " + part);
						player(server).containerMenu.quickMoveStack(player(server), 2);
						player(server).closeContainer();
					});
					context.waitTicks(5);
					mixes++;
					if (part.equals("engine") && go == 1) page(context, "steps_2_engine");
				}
				if (part.equals("engine")) page(context, "steps_3_craft_engine");
				Profile ready = world.getServer().computeOnServer(server -> Clues.ready(Journal.of(server).entries(), part, p -> held(player(server), p)));
				if (ready == null) throw new AssertionError("The steps did not make enough for the " + part);
				craft(context, world, Clues.SHAPES.get(part), java.util.Map.of('M', material(ready), 'R', new ItemStack(Items.REDSTONE)), MoonContent.parts().get(part));
			}
			page(context, "steps_4_done");
			page(context, "steps_5_fly", "moon.inventors_apprentice.fly_next");
			craft(context, world, "IIICRCCCC", java.util.Map.of('I', new ItemStack(Items.IRON_INGOT), 'R', new ItemStack(Items.REDSTONE), 'C', new ItemStack(Items.COBBLESTONE)), MoonContent.LAUNCH_PAD_ITEM);

			// A plain right-click with a block builds on the pad. With a rocket part or an empty hand, it opens the pad.
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				take(player, new ItemStack(MoonContent.LAUNCH_PAD_ITEM), 1);
				player.teleportTo(player.getX(), player.getY(), player.getZ() - 12);
				pad = player.blockPosition().offset(0, 0, -2);
				player.level().setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
				player.getInventory().setSelectedSlot(8);
				ItemStack was = player.getInventory().getItem(8).copy();
				player.getInventory().setItem(8, new ItemStack(Items.OAK_PLANKS));
				if (!was.isEmpty()) player.getInventory().setItem(20, was);
			});
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(8));
			context.getInput().lookAt(180.0F, 18.0F);
			context.waitTicks(10);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(10);
			if (context.computeOnClient(client -> client.gui.screen() != null)) throw new AssertionError("Building on the pad should not open a screen");
			world.getServer().runOnServer(server -> {
				ServerPlayer player = player(server);
				if (!player.level().getBlockState(pad.above()).is(Blocks.OAK_PLANKS)) throw new AssertionError("The block did not go on the pad");
				player.level().setBlockAndUpdate(pad.above(), Blocks.AIR.defaultBlockState());
				for (int i = 0; i < 36; i++) if (i != 8 && player.getInventory().getItem(i).is(MoonContent.parts().get("hull"))) {
					player.getInventory().setItem(8, player.getInventory().getItem(i).copy());
					player.getInventory().setItem(i, ItemStack.EMPTY);
				}
				if (!player.getInventory().getItem(8).is(MoonContent.parts().get("hull"))) throw new AssertionError("He should be holding the hull");
			});
			context.waitTicks(10);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitForScreen(PadScreen.class);
			context.waitTicks(3);
			context.takeScreenshot("steps_6_pad");
			context.clickScreenButton("moon.inventors_apprentice.build");
			context.waitTicks(100);
			// Empty hand on the side of the pad.
			context.getInput().lookAt(180.0F, 32.0F);
			context.waitTicks(5);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitForScreen(PadScreen.class);
			context.waitTicks(3);
			context.takeScreenshot("steps_7_launch");
			context.clickScreenButton("moon.inventors_apprentice.launch");
			context.waitTicks(320);
			if (!world.getServer().computeOnServer(server -> MoonContent.onMoon(player(server)))) throw new AssertionError("He followed every step and is not on the moon");
			context.takeScreenshot("steps_8_moon");
			System.out.println("[steps] made it to the moon in " + mixes + " mixes, with " + world.getServer().computeOnServer(server -> {
				StringBuilder left = new StringBuilder();
				for (int i = 0; i < player(server).getInventory().getContainerSize(); i++) if (!player(server).getInventory().getItem(i).isEmpty()) left.append(player(server).getInventory().getItem(i)).append(", ");
				return left.toString();
			}) + "left over");
		}
	}
}
