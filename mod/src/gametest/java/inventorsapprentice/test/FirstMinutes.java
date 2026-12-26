package inventorsapprentice.test;

import com.mojang.blaze3d.platform.InputConstants;
import inventorsapprentice.client.LabScreen;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Journal;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** A brand new Survival player, using only the keyboard and mouse: from joining the world to jumping in boots he invented. */
public class FirstMinutes implements FabricClientGameTest {
	private static void need(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}

	/** Picks an item from the bar the way a player does, with the number keys. */
	private static void hold(ClientGameTestContext context, Predicate<ItemStack> wanted, String what) {
		int slot = context.computeOnClient(c -> {
			for (int i = 0; i < 9; i++) if (wanted.test(c.player.getInventory().getItem(i))) return i;
			return -1;
		});
		need(slot >= 0, "not in the bar: " + what);
		context.getInput().pressKey(options -> options.keyHotbarSlots[slot]);
		context.waitTicks(5);
	}

	private static void click(ClientGameTestContext context, int slot, int button) {
		double[] at = context.computeOnClient(c -> {
			Slot s = c.player.containerMenu.getSlot(slot);
			double scale = c.getWindow().getGuiScale();
			return new double[] {((c.gui.screen().width - 176) / 2 + s.x + 8) * scale, ((c.gui.screen().height - 166) / 2 + s.y + 8) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTick();
		context.getInput().pressMouse(button == 0 ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(5);
	}

	/** Picks a stack up and puts it down somewhere else. */
	private static void move(ClientGameTestContext context, int from, int to) {
		click(context, from, 0);
		click(context, to, 0);
	}

	private static int find(ClientGameTestContext context, int from, Predicate<ItemStack> wanted) {
		int slot = context.computeOnClient(c -> {
			var slots = c.player.containerMenu.slots;
			for (int i = from; i < slots.size(); i++) if (wanted.test(slots.get(i).getItem())) return i;
			return -1;
		});
		need(slot >= 0, "missing item");
		return slot;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setGameMode(GameType.SURVIVAL));
			context.waitTicks(90);
			hold(context, s -> s.is(Items.TORCH), "torch");
			context.waitTicks(25);
			context.takeScreenshot("first_1_joined");
			hold(context, s -> s.is(ModContent.LAB_ITEM), "Lab");
			context.getInput().lookAt(0.0F, 45.0F);
			context.waitTicks(25);
			context.takeScreenshot("first_2_holding");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(30);
			context.takeScreenshot("first_3_placed");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(LabScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("first_4_lab");
			context.runOnClient(client -> inventorsapprentice.client.MixablesCheck.run());
			move(context, find(context, 3, s -> s.is(Items.GUNPOWDER)), 0);
			move(context, find(context, 3, s -> s.is(Items.TORCH)), 1);
			context.takeScreenshot("first_5_ready");
			context.clickScreenButton("lab.inventors_apprentice.mix");
			context.waitTicks(40);
			context.takeScreenshot("first_6_made");
			context.getInput().typeChars("Boom Butter");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitTicks(10);
			context.takeScreenshot("first_6b_enter");
			find(context, 3, s -> ModContent.isInvention(s) && s.getCount() == 12);
			move(context, find(context, 3, s -> s.is(Items.REDSTONE)), 0);
			move(context, find(context, 3, s -> s.is(Items.COBBLESTONE)), 1);
			context.clickScreenButton("lab.inventors_apprentice.mix");
			context.waitTicks(40);
			context.takeScreenshot("first_7_second_mix");
			context.clickScreenButton("lab.inventors_apprentice.silly");
			context.waitTicks(5);
			String silly = world.getServer().computeOnServer(server -> List.copyOf(Journal.of(server).entries()).getLast().name());
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitTicks(5);
			need(context.computeOnClient(c -> c.player.containerMenu.getSlot(2).getItem().isEmpty()), "Enter after Silly name should take the invention");
			need(!silly.isEmpty() && world.getServer().computeOnServer(server -> List.copyOf(Journal.of(server).entries()).getLast().name()).equals(silly), "Enter should keep the silly name, not pick another");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(10);
			need(world.getServer().computeOnServer(server -> Journal.of(server).entries().stream().anyMatch(e -> e.name().equals("Boom Butter") && e.key().contains("firework"))), "the first mix should be a named firework material");
			context.waitTicks(20);
			context.takeScreenshot("first_8_tip");
			hold(context, s -> s.is(Items.CRAFTING_TABLE), "crafting table");
			context.getInput().lookAt(90.0F, 45.0F);
			context.waitTicks(5);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(CraftingScreen.class);
			click(context, find(context, 10, s -> ModContent.isInvention(s) && s.get(ModContent.PROFILE).key().contains("firework")), 0);
			for (int slot : new int[] {4, 6, 7, 9}) click(context, slot, 1);
			context.takeScreenshot("first_9_boots");
			int spare = find(context, 37, ItemStack::isEmpty);
			click(context, spare, 0);
			move(context, 0, find(context, 37, ItemStack::isEmpty));
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(10);
			hold(context, s -> s.is(ModContent.BOOTS), "boots");
			context.getInput().lookAt(0.0F, -30.0F);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(20);
			double start = context.computeOnClient(c -> c.player.getY()), top = start;
			context.getInput().holdKeyFor(options -> options.keyJump, 1);
			for (int i = 0; i < 60; i++) {
				context.waitTick();
				top = Math.max(top, context.<Double, RuntimeException>computeOnClient(c -> c.player.getY()));
				if (i == 8) context.takeScreenshot("first_10_flying");
			}
			System.out.printf("MEASURED first boots jump %.1f blocks%n", top - start);
			need(top - start > 4, "his first boots should launch him, went " + (top - start));
			context.waitTicks(80);
			need(world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().getHealth()) >= 20, "and land him safely");
			need(world.getServer().computeOnServer(server -> !inventorsapprentice.journal.Welcome.greet(server.getPlayerList().getPlayers().getFirst(), Journal.of(server))), "the kit is only given once");
			world.getServer().runCommand("meteor");
			context.waitTicks(220);
			need(world.getServer().computeOnServer(server -> Journal.of(server).story().meteor().isPresent()), "/meteor should drop one right away, even by day");
		}
	}
}
