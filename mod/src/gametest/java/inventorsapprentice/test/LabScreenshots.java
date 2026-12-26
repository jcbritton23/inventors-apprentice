package inventorsapprentice.test;

import com.mojang.blaze3d.platform.InputConstants;
import inventorsapprentice.client.HelpScreen;
import inventorsapprentice.client.JournalScreen;
import inventorsapprentice.client.LabScreen;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.journal.Known;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import inventorsapprentice.content.InventionBlock;
import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.lab.LabMenu;
import inventorsapprentice.rules.Profile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Plays the real game: mixes in the Lab with the mouse button and photographs the results. */
public class LabScreenshots implements FabricClientGameTest {
	private static final String[] MATERIALS = {"tough=60,bouncy=70", "magnetic=70", "electric=90", "glowing=90,echo=30", "disco=70",
			"heat_proof=80,floaty=50", "see_through=80,floaty=40", "explosive=80", "frosty=60"};

	private static void nameInJournal(ClientGameTestContext context, String name) {
		context.runOnClient(client -> {
			var screen = client.gui.screen();
			var box = screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst().orElseThrow();
			screen.setFocused(box);
			((net.minecraft.client.gui.components.EditBox) box).setValue(name);
		});
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(10);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				BlockPos base = player.blockPosition();
				for (int i = 0; i < MATERIALS.length; i++) {
					Profile profile = Profile.parse(MATERIALS[i]);
					BlockPos pos = base.offset(i - 4, i % 2, 4);
					player.level().setBlockAndUpdate(pos, ((InventionBlock) ModContent.INVENTION_BLOCK).stateFor(profile));
					((InventionBlockEntity) player.level().getBlockEntity(pos)).applyComponentsFromItemStack(ModContent.make(ModContent.INVENTION_BLOCK_ITEM, profile, 1));
					player.level().getBlockEntity(pos).setChanged();
				}
				Item[] ours = {ModContent.LAB_ITEM, ModContent.FIZZSTONE_ITEM, ModContent.CLOUDWOOL_ITEM, ModContent.CHIMESTONE_ITEM, ModContent.EMBERGLASS_ITEM};
				for (int i = 0; i < ours.length; i++) {
					player.level().setBlockAndUpdate(base.offset(i * 2 - 4, 3, 5), ((net.minecraft.world.item.BlockItem) ours[i]).getBlock().defaultBlockState());
				}
				Profile bouncy = Profile.parse(MATERIALS[0]), magnetic = Profile.parse(MATERIALS[1]);
				player.getInventory().setItem(0, ModContent.make(ModContent.SWORD, magnetic, 1));
				player.getInventory().setItem(1, ModContent.make(ModContent.BOOTS, bouncy, 1));
				player.getInventory().setItem(2, ModContent.make(ModContent.MATERIAL, bouncy, 8));
				player.getInventory().setItem(3, ModContent.make(ModContent.INVENTION_BLOCK_ITEM, magnetic, 4));
				player.setItemSlot(EquipmentSlot.FEET, ModContent.make(ModContent.BOOTS, bouncy, 1));
				Item[] gear = {ModContent.PICKAXE, ModContent.AXE, ModContent.SHOVEL, ModContent.HELMET, ModContent.CHESTPLATE, ModContent.LEGGINGS};
				for (int i = 0; i < gear.length; i++) player.getInventory().setItem(9 + i, ModContent.make(gear[i], Profile.parse(MATERIALS[i]), 1));
				var stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(player.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				stand.snapTo(base.getX() - 1.5, base.getY(), base.getZ() + 2.5, 180, 0);
				stand.setItemSlot(EquipmentSlot.HEAD, ModContent.make(ModContent.HELMET, magnetic, 1));
				stand.setItemSlot(EquipmentSlot.CHEST, ModContent.make(ModContent.CHESTPLATE, magnetic, 1));
				stand.setItemSlot(EquipmentSlot.LEGS, ModContent.make(ModContent.LEGGINGS, magnetic, 1));
				stand.setItemSlot(EquipmentSlot.FEET, ModContent.make(ModContent.BOOTS, magnetic, 1));
				player.level().addFreshEntity(stand);
			});
			context.getInput().lookAt(0.0F, -5.0F);
			context.waitTicks(60);
			context.takeScreenshot("1_blocks");
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				BlockPos lab = player.blockPosition().offset(-1, 0, 1);
				player.level().setBlockAndUpdate(lab, ModContent.LAB.defaultBlockState());
				player.openMenu(ModContent.LAB.defaultBlockState().getMenuProvider(player.level(), lab));
				player.containerMenu.getSlot(0).set(new ItemStack(Items.GUNPOWDER, 2));
				player.containerMenu.getSlot(1).set(new ItemStack(Items.TORCH, 1));
			});
			context.waitForScreen(LabScreen.class);
			context.waitTicks(10);
			context.takeScreenshot("2_lab_ready");
			context.clickScreenButton("lab.inventors_apprentice.mix");
			context.waitTicks(12);
			context.takeScreenshot("3_lab_mixing");
			context.waitTicks(30);
			boolean reacted = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().containerMenu instanceof LabMenu menu
					&& menu.lastResult() == LabMenu.BONUS && menu.getSlot(2).getItem().getCount() == 12);
			if (!reacted) throw new AssertionError("Clicking Mix did not make 12 with a bonus power");
			context.takeScreenshot("3b_lab_done");
			if (!context.computeOnClient(client -> client.gui.screen().isInputCaptured())) throw new AssertionError("He should be able to just start typing a name");
			context.getInput().typeChars("Eject Jelly");
			context.getInput().pressKey(InputConstants.KEY_E);
			context.waitTicks(25);
			context.takeScreenshot("4_lab_named");
			context.waitForScreen(LabScreen.class);
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitTicks(2);
			if (context.computeOnClient(client -> client.gui.screen().isInputCaptured())) throw new AssertionError("Enter should finish the name");
			context.takeScreenshot("4b_lab_after_name");
			String name = world.getServer().computeOnServer(server -> Journal.of(server).entries().iterator().next().name());
			if (!name.equals("Eject Jelly")) throw new AssertionError("Name did not reach the Journal: " + name);
			world.getServer().runOnServer(server -> {
				Journal journal = Journal.of(server);
				for (String m : MATERIALS) journal.record(server, Profile.parse(m), "Tester", "3*minecraft:slime_ball+1*@bouncy=60");
				journal.findPlans(server);
				journal.rename(server, MATERIALS[2], "Turbo Pickle", 0x5FD35F);
			});
			context.setScreen(() -> null);
			context.waitTicks(5);
			context.getInput().pressKey(InputConstants.KEY_J);
			context.waitForScreen(HelpScreen.class);
			context.setScreen(() -> null);
			context.waitTicks(2);
			context.getInput().pressKey(InputConstants.KEY_J);
			context.waitForScreen(JournalScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("5_journal");
			context.clickScreenButton("lab.inventors_apprentice.silly");
			context.waitTicks(10);
			context.takeScreenshot("6_journal_silly");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			nameInJournal(context, "turbo pickle");
			context.takeScreenshot("6b_journal_taken");
			if (!context.computeOnClient(client -> client.gui.screen().isInputCaptured())) throw new AssertionError("A taken name should keep him in the box");
			nameInJournal(context, "Moon Burp");
			if (context.computeOnClient(client -> client.gui.screen().isInputCaptured())) throw new AssertionError("Enter should finish the name in the Journal");
			if (!context.computeOnClient(client -> Known.all().getFirst().name()).equals("Moon Burp")) throw new AssertionError("Enter in the Journal did not save the name");
			boolean named = context.computeOnClient(client -> {
				String his = Known.all().getFirst().name();
				return !his.isEmpty() && client.gui.screen().children().stream().anyMatch(c -> c instanceof Button b && b.getMessage().getString().equals(his));
			});
			if (!named) throw new AssertionError("The Journal list did not pick up the new name");
			context.clickScreenButton("moon.inventors_apprentice.rocket");
			context.waitTicks(3);
			context.takeScreenshot("7_rocket_page");
			world.getServer().runOnServer(server -> {
				Journal.of(server).record(server, Profile.parse("tough=90"), "Tester", "1*minecraft:cobblestone+1*minecraft:cobblestone");
				Journal.of(server).record(server, Profile.parse("explosive=90"), "Tester", "1*minecraft:gunpowder+1*minecraft:gunpowder");
				Journal.of(server).rename(server, "tough=90", "Forbidden Hot Potato Sock", -1);
				Journal.of(server).record(server, Profile.parse("floaty=50,glowing=50"), "Tester", "1*minecraft:feather+1*minecraft:torch");
				Journal.of(server).record(server, Profile.parse("floaty=50,tough=50"), "Tester", "1*minecraft:feather+1*minecraft:cobblestone");
				Journal.of(server).visitMoon(server);
			});
			context.waitTicks(5);
			context.takeScreenshot("7b_rocket_next");
			context.clickScreenButton("moon.inventors_apprentice.fly_next");
			context.waitTicks(3);
			context.takeScreenshot("7c_own_ship");
			context.clickScreenButton("moon.inventors_apprentice.parts");
			context.waitTicks(3);
			context.clickScreenButton("moon.inventors_apprentice.inventions");
			context.waitTicks(3);
			context.takeScreenshot("7c_journal_again");
			context.clickScreenButton("help.inventors_apprentice.help");
			for (int page = 1; page <= 13; page++) {
				context.waitTicks(3);
				context.takeScreenshot("8_help_" + page);
				if (page == 4) {
					context.getInput().setCursorPos(364, 250);
					context.waitTicks(3);
					context.takeScreenshot("8_help_point");
					context.getInput().setCursorPos(2, 2);
				}
				if (page < 13) context.clickScreenButton("help.inventors_apprentice.next");
			}
			context.setScreen(() -> null);
			world.getServer().runOnServer(server -> Journal.of(server).rename(server, MATERIALS[1], "Paint Test", 0xF4F4F4));
			context.waitTicks(20);
			context.takeScreenshot("9_recolored");
			context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
			context.waitTicks(3);
			context.takeScreenshot("9b_gear");
			context.setScreen(() -> null);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				var level = player.level();
				BlockPos wall = player.blockPosition().offset(0, 0, -4);
				for (int x = -5; x <= 5; x++) for (int y = 0; y <= 5; y++) for (int z = -5; z <= 0; z++) level.setBlockAndUpdate(wall.offset(x, y, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
				int[][] ores = {{-2, 1, -2}, {-2, 2, -2}, {1, 3, -3}, {2, 1, -2}, {0, 1, -4}};
				for (int[] o : ores) level.setBlockAndUpdate(wall.offset(o[0], o[1], o[2]), net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState());
				player.setItemSlot(EquipmentSlot.MAINHAND, ModContent.make(ModContent.PICKAXE, Profile.parse("see_through=90"), 1));
				player.gameMode.destroyBlock(wall.offset(0, 1, 0));
			});
			context.getInput().lookAt(180.0F, 0.0F);
			context.waitTicks(20);
			context.takeScreenshot("9c_ores");
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				var level = player.level();
				BlockPos at = player.blockPosition().offset(0, -1, 0);
				Profile electric = Profile.parse("electric=80");
				level.setBlockAndUpdate(at, ((InventionBlock) ModContent.INVENTION_BLOCK).stateFor(electric));
				((InventionBlockEntity) level.getBlockEntity(at)).applyComponentsFromItemStack(ModContent.make(ModContent.INVENTION_BLOCK_ITEM, electric, 1));
				level.setBlockAndUpdate(at.east(), net.minecraft.world.level.block.Blocks.SLIME_BLOCK.defaultBlockState());
			});
			context.waitTicks(15);
			context.takeScreenshot("9d_touching");
		}
	}
}
