package inventorsapprentice.test;

import inventorsapprentice.content.InventionBlock;
import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import com.mojang.serialization.JsonOps;
import inventorsapprentice.journal.Clues;
import inventorsapprentice.journal.Entry;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.journal.Known;
import inventorsapprentice.lab.LabMenu;
import inventorsapprentice.rules.Mixer;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.moon.Ship;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;

public class LabTests {
	private static final BlockPos POS = new BlockPos(1, 1, 1);

	private static void check(GameTestHelper test, boolean ok, String message) {
		if (!ok) throw test.assertionException(Component.literal(message));
	}

	private static LabMenu open(GameTestHelper test, Player player) {
		test.setBlock(POS, ModContent.LAB);
		return new LabMenu(1, player.getInventory(), ContainerLevelAccess.create(test.getLevel(), test.absolutePos(POS)));
	}

	private static ItemStack craft(GameTestHelper test, int width, int height, ItemStack... items) {
		CraftingInput input = CraftingInput.of(width, height, List.of(items));
		return test.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, test.getLevel())
				.map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	@GameTest(maxTicks = 60)
	public void almostSaysWhichSide(GameTestHelper test) {
		LabMenu menu = open(test, test.makeMockPlayer(GameType.SURVIVAL));
		menu.getSlot(0).set(new ItemStack(Items.GUNPOWDER));
		menu.getSlot(1).set(new ItemStack(Items.TORCH));
		menu.clickMenuButton(null, LabMenu.MIX_BUTTON);
		test.runAfterDelay(30, () -> {
			check(test, menu.lastResult() == LabMenu.MORE_LEFT, "should ask for more gunpowder, was " + menu.lastResult());
			test.succeed();
		});
	}

	@GameTest
	public void theHintIsAlwaysRight(GameTestHelper test) {
		var all = Rules.get().ingredients().values().stream().map(Profile::new).toList();
		int hints = 0;
		for (boolean moon : new boolean[] {false, true}) for (Profile a : all) for (Profile b : all) for (int x = 1; x <= 4; x++) for (int y = 1; y <= 4; y++) {
			var mixed = Mixer.mix(a, x, b, y, moon);
			int side = mixed.almost() ? Mixer.nudge(a, x, b, y, moon) : 0;
			if (side == 0) continue;
			hints++;
			boolean works = false;
			for (int i = 1; i <= 4; i++) for (int j = 1; j <= 4; j++) if (side < 0 ? i * y > x * j : i * y < x * j) works |= !Mixer.mix(a, i, b, j, moon).reaction().isEmpty();
			check(test, works, "bad hint for " + a.key() + " x" + x + " and " + b.key() + " x" + y);
		}
		check(test, hints > 100, "expected plenty of hints, got " + hints);
		test.succeed();
	}

	/** Does exactly what the Rocket page says, with the ingredient it pictures. */
	@GameTest
	public void rocketHintsReallyWork(GameTestHelper test) {
		for (String part : Rules.get().rocket().keySet()) {
			List<Entry> made = new java.util.ArrayList<>();
			for (int step = 0; step < 5; step++) {
				Clues.Hint hint = Clues.next(made, part);
				if (hint == null) break;
				Profile a = hint.mix().isEmpty() ? ModContent.ingredient(Clues.example(hint.traits().getFirst())) : hint.mix().getFirst();
				Profile b = hint.mix().isEmpty() ? ModContent.ingredient(Clues.example(hint.traits().getLast())) : hint.mix().getLast();
				made.add(new Entry(Mixer.mix(a, hint.mix().isEmpty() ? 1 : 2, b, 1).profile().key(), "", -1, "Tester", List.of()));
			}
			check(test, Clues.next(made, part) == null, "the hints never made a " + part + ": " + made);
		}
		test.succeed();
	}

	/** With the pictured ingredients, every clue can be finished: two to one for lots, one to one for the same. */
	@GameTest
	public void secretCluesAreTrue(GameTestHelper test) {
		for (boolean moon : new boolean[] {false, true}) for (Rules.Reaction r : moon ? Rules.get().moonReactions() : Rules.get().reactions()) {
			int lots = r.lean() ? 2 : 1;
			var mixed = Mixer.mix(ModContent.ingredient(Clues.example(r.lead())), lots, ModContent.ingredient(Clues.example(r.with())), 1, moon);
			check(test, mixed.reaction().equals(r.result()), "clue for " + r.result() + " gives " + mixed.reaction());
			String recipe = (moon ? LabMenu.MOON_RECIPE : "") + lots + "*" + BuiltInRegistries.ITEM.getKey(Clues.example(r.lead()).getItem()) + "+1*" + BuiltInRegistries.ITEM.getKey(Clues.example(r.with()).getItem());
			List<Entry> made = List.of(new Entry(mixed.profile().key(), "", -1, "Tester", List.of(recipe)));
			check(test, Clues.solved(made, moon).equals(java.util.Set.of(r.result())) && Clues.solved(made, !moon).isEmpty(), "should count as solved: " + recipe);
		}
		test.succeed();
	}

	@GameTest
	public void labIsEasyToMake(GameTestHelper test) {
		ItemStack no = ItemStack.EMPTY, c = new ItemStack(Items.COBBLESTONE);
		check(test, craft(test, 3, 3, no, new ItemStack(Items.TORCH), no, c, new ItemStack(Items.CRAFTING_TABLE), c, c, c, c).is(ModContent.LAB_ITEM), "a torch, a crafting table, and 5 cobblestone should make a Lab");
		test.succeed();
	}

	@GameTest(maxTicks = 60)
	public void mixesTwoItems(GameTestHelper test) {
		LabMenu menu = open(test, test.makeMockPlayer(GameType.SURVIVAL));
		menu.getSlot(0).set(new ItemStack(Items.SLIME_BALL));
		menu.getSlot(1).set(new ItemStack(Items.IRON_INGOT));
		check(test, menu.status() == LabMenu.READY, "Lab should be ready, was " + menu.status());
		menu.clickMenuButton(null, LabMenu.MIX_BUTTON);
		test.runAfterDelay(30, () -> {
			ItemStack made = menu.getSlot(2).getItem();
			check(test, made.getCount() == 8, "should make 8, made " + made.getCount());
			check(test, Profile.parse("tough=60,bouncy=70").equals(made.get(ModContent.PROFILE)), "wrong material: " + made.get(ModContent.PROFILE));
			check(test, menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().isEmpty(), "ingredients should be used up");
			test.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void secretReaction(GameTestHelper test) {
		LabMenu menu = open(test, test.makeMockPlayer(GameType.SURVIVAL));
		menu.getSlot(0).set(new ItemStack(Items.REDSTONE, 2));
		menu.getSlot(1).set(new ItemStack(Items.WOOL.asList().get(5)));
		menu.clickMenuButton(null, LabMenu.MIX_BUTTON);
		test.runAfterDelay(30, () -> {
			check(test, menu.lastResult() == LabMenu.REACTION, "should be a reaction, was " + menu.lastResult());
			check(test, menu.getSlot(2).getItem().get(ModContent.PROFILE).level("magnetic") > 0, "should be magnetic");
			test.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void remixingNeverMultiplies(GameTestHelper test) {
		LabMenu menu = open(test, test.makeMockPlayer(GameType.SURVIVAL));
		menu.getSlot(0).set(ModContent.make(ModContent.MATERIAL, Profile.parse("bouncy=60"), 4));
		menu.getSlot(1).set(ModContent.make(ModContent.MATERIAL, Profile.parse("tough=60"), 4));
		menu.clickMenuButton(null, LabMenu.MIX_BUTTON);
		test.runAfterDelay(30, () -> {
			check(test, menu.getSlot(2).getItem().getCount() == 8, "8 in should give 8 out");
			test.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void meltdownCostsOneOfEach(GameTestHelper test) {
		LabMenu menu = open(test, test.makeMockPlayer(GameType.SURVIVAL));
		menu.getSlot(0).set(ModContent.make(ModContent.MATERIAL, Profile.parse("bouncy=90,glowing=90"), 3));
		menu.getSlot(1).set(ModContent.make(ModContent.MATERIAL, Profile.parse("electric=90,explosive=90"), 3));
		check(test, menu.status() == LabMenu.TOO_MUCH, "should warn first, was " + menu.status());
		menu.clickMenuButton(null, LabMenu.MIX_BUTTON);
		test.runAfterDelay(30, () -> {
			check(test, menu.getSlot(0).getItem().getCount() == 2 && menu.getSlot(1).getItem().getCount() == 2, "should cost one of each");
			check(test, menu.getSlot(2).getItem().isEmpty(), "should make nothing");
			test.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void unlistedItemsAreSafe(GameTestHelper test) {
		LabMenu menu = open(test, test.makeMockPlayer(GameType.SURVIVAL));
		menu.getSlot(0).set(new ItemStack(Items.CAKE));
		menu.getSlot(1).set(new ItemStack(Items.SLIME_BALL));
		menu.clickMenuButton(null, LabMenu.MIX_BUTTON);
		test.runAfterDelay(30, () -> {
			check(test, menu.status() == LabMenu.NOT_AN_INGREDIENT, "should say no");
			check(test, menu.getSlot(0).getItem().is(Items.CAKE), "cake should be kept");
			test.succeed();
		});
	}

	@GameTest
	public void closingGivesEverythingBack(GameTestHelper test) {
		Player player = test.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		LabMenu menu = open(test, player);
		menu.getSlot(0).set(new ItemStack(Items.SLIME_BALL, 3));
		menu.removed(player);
		check(test, player.getInventory().countItem(Items.SLIME_BALL) == 3, "slime should come back");
		test.succeed();
	}

	@GameTest
	public void craftsBlockBootsAndSword(GameTestHelper test) {
		Profile profile = Profile.parse("bouncy=70,tough=60");
		ItemStack m = ModContent.make(ModContent.MATERIAL, profile, 1), none = ItemStack.EMPTY;
		ItemStack blocks = craft(test, 2, 2, m, m, m, m);
		ItemStack boots = craft(test, 3, 3, m, none, m, m, none, m, none, none, none);
		ItemStack sword = craft(test, 3, 3, none, m, none, none, m, none, none, new ItemStack(Items.STICK), none);
		check(test, blocks.is(ModContent.INVENTION_BLOCK_ITEM) && blocks.getCount() == 4, "4 blocks, got " + blocks);
		check(test, boots.is(ModContent.BOOTS) && sword.is(ModContent.SWORD), "boots and sword, got " + boots + " " + sword);
		for (ItemStack made : List.of(blocks, boots, sword)) check(test, profile.equals(made.get(ModContent.PROFILE)), "material should carry over");
		check(test, boots.getMaxDamage() == profile.uses() && sword.getMaxDamage() == profile.uses(), "uses should come from the material");
		check(test, boots.has(DataComponents.EQUIPPABLE), "boots should be wearable");
		ItemStack other = ModContent.make(ModContent.MATERIAL, Profile.parse("electric=60"), 1);
		check(test, craft(test, 2, 2, m, m, m, other).isEmpty(), "mixed materials should not craft");
		test.succeed();
	}

	/** The same shapes as iron, and the iron recipes themselves still work. */
	@GameTest
	public void craftsToolsAndArmorLikeIron(GameTestHelper test) {
		String[] shapes = {"MMM S  S ", "MM MS  S ", "MM SM S  ", " M  S  S ", "MMMM M   ", "M MMMMMMM", "MMMM MM M"};
		net.minecraft.world.item.Item[] ours = {ModContent.PICKAXE, ModContent.AXE, ModContent.AXE, ModContent.SHOVEL, ModContent.HELMET, ModContent.CHESTPLATE, ModContent.LEGGINGS};
		net.minecraft.world.item.Item[] iron = {Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS};
		Profile profile = Profile.parse("bouncy=70,tough=60");
		for (int i = 0; i < shapes.length; i++) {
			for (boolean his : new boolean[] {true, false}) {
				ItemStack m = his ? ModContent.make(ModContent.MATERIAL, profile, 1) : new ItemStack(Items.IRON_INGOT);
				ItemStack[] grid = new ItemStack[9];
				for (int c = 0; c < 9; c++) grid[c] = shapes[i].charAt(c) == 'M' ? m : shapes[i].charAt(c) == 'S' ? new ItemStack(Items.STICK) : ItemStack.EMPTY;
				ItemStack made = craft(test, 3, 3, grid);
				check(test, made.is(his ? ours[i] : iron[i]), shapes[i] + " made " + made);
				if (!his) continue;
				check(test, profile.equals(made.get(ModContent.PROFILE)) && made.getMaxDamage() == profile.uses(), "material should carry over to " + made);
			}
		}
		test.succeed();
	}

	@GameTest
	public void placedBlockRemembersAndDropsItself(GameTestHelper test) {
		Profile profile = Profile.parse("glowing=90,see_through=60");
		Player player = test.makeMockPlayer(GameType.SURVIVAL);
		test.setBlock(new BlockPos(1, 0, 1), net.minecraft.world.level.block.Blocks.STONE);
		ItemStack held = ModContent.make(ModContent.INVENTION_BLOCK_ITEM, profile, 1);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
		test.placeAt(player, held, new BlockPos(1, 0, 1), Direction.UP);
		InventionBlockEntity entity = test.getBlockEntity(POS, InventionBlockEntity.class);
		check(test, profile.equals(entity.profile()), "placed block should know its material, has " + entity.profile());
		check(test, test.getBlockState(POS).getValue(InventionBlock.LIGHT) == 15, "should glow");
		check(test, test.getBlockState(POS).getValue(InventionBlock.CLEAR), "should be clear");
		var saved = entity.saveWithFullMetadata(test.getLevel().registryAccess());
		var loaded = (InventionBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), saved, test.getLevel().registryAccess());
		check(test, profile.equals(loaded.profile()), "should survive save and load");
		List<ItemStack> drops = Block.getDrops(test.getBlockState(POS), test.getLevel(), test.absolutePos(POS), entity, null, ItemStack.EMPTY);
		check(test, drops.size() == 1 && profile.equals(drops.getFirst().get(ModContent.PROFILE)), "should drop itself, got " + drops);
		test.succeed();
	}

	@GameTest(maxTicks = 60)
	public void closingMidMixGivesEverythingBack(GameTestHelper test) {
		Player player = test.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		LabMenu menu = open(test, player);
		menu.getSlot(0).set(new ItemStack(Items.SLIME_BALL, 2));
		menu.getSlot(1).set(new ItemStack(Items.IRON_INGOT));
		menu.clickMenuButton(player, LabMenu.MIX_BUTTON);
		check(test, menu.busy() && !menu.getSlot(0).mayPickup(player), "should be locked while mixing");
		check(test, !menu.clickMenuButton(player, LabMenu.MIX_BUTTON), "second press should do nothing");
		test.runAfterDelay(5, () -> menu.removed(player));
		test.runAfterDelay(35, () -> {
			check(test, player.getInventory().countItem(Items.SLIME_BALL) == 2 && player.getInventory().countItem(Items.IRON_INGOT) == 1, "ingredients should come back");
			check(test, player.getInventory().countItem(ModContent.MATERIAL) == 0, "and nothing extra");
			test.succeed();
		});
	}

	@GameTest
	public void journalNamesAndSaves(GameTestHelper test) {
		var server = test.getLevel().getServer();
		Journal journal = new Journal();
		Profile a = Profile.parse("bouncy=33"), b = Profile.parse("bouncy=34");
		check(test, journal.record(server, a, "Sam", "1*minecraft:slime_ball+1*minecraft:wool"), "first time should be new");
		check(test, !journal.record(server, a, "Alex", "2*minecraft:slime_ball+2*minecraft:wool"), "second time should not");
		check(test, journal.get(a).recipes().size() == 2 && journal.get(a).inventor().equals("Sam"), "keeps both recipes and the first inventor");
		journal.record(server, b, "Sam", "x");
		check(test, journal.rename(server, a.key(), "  Thunder \u00a7Slime\n ", 0x123456), "rename");
		check(test, journal.get(a).name().equals("Thunder Slime"), "tidied name, was " + journal.get(a).name());
		check(test, !journal.rename(server, b.key(), "thunder slime", -1), "same name twice should be refused");
		check(test, journal.get(b).name().isEmpty(), "refused name should not stick");
		journal.rename(server, b.key(), "x".repeat(60), -1);
		check(test, journal.get(b).name().length() == Journal.LONGEST_NAME, "long names are cut");
		check(test, journal.rename(server, "nonsense", "Hi", -1) && journal.entries().size() == 2, "unknown materials are ignored");
		check(test, ModContent.make(ModContent.BOOTS, a, 1).getHoverName().getString().equals("Thunder Slime Boots"), "boots use his name");
		check(test, Known.color(a) == 0x123456, "his color is used");
		for (Entry entry : journal.entries()) {
			var json = Entry.CODEC.encodeStart(JsonOps.INSTANCE, entry).getOrThrow();
			check(test, Entry.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(entry), "should survive saving");
		}
		test.succeed();
	}

	@GameTest
	public void worldsFromTheFirstVersionStillOpen(GameTestHelper test) {
		var server = test.getLevel().getServer();
		Journal journal = new Journal();
		Profile a = Profile.parse("bouncy=41");
		journal.record(server, a, "Sam", "1*minecraft:slime_ball+1*minecraft:string");
		var old = Entry.CODEC.listOf().encodeStart(JsonOps.INSTANCE, List.copyOf(journal.entries())).getOrThrow();
		Journal opened = Journal.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
		check(test, opened.entries().size() == 1 && opened.get(a).inventor().equals("Sam") && !opened.story().plans(), "old list should load");
		journal.findPlans(server);
		journal.meteorFell(server, POS);
		Journal again = Journal.CODEC.parse(JsonOps.INSTANCE, Journal.CODEC.encodeStart(JsonOps.INSTANCE, journal).getOrThrow()).getOrThrow();
		check(test, again.story().equals(journal.story()) && again.entries().size() == 1, "new format should round-trip, got " + again.story());
		test.succeed();
	}

	@GameTest
	public void rocketPartsNeedTheRightMaterial(GameTestHelper test) {
		ItemStack good = ModContent.make(ModContent.MATERIAL, Profile.parse("floaty=60,heat_proof=90"), 1), bad = ModContent.make(ModContent.MATERIAL, Profile.parse("bouncy=90"), 1), none = ItemStack.EMPTY;
		check(test, craft(test, 3, 3, good, good, good, good, none, good, good, good, good).is(ModContent.HULL_ITEM), "a good material makes a hull");
		check(test, craft(test, 3, 3, bad, bad, bad, bad, none, bad, bad, bad, bad).isEmpty(), "a bouncy hull should not work");
		test.succeed();
	}

	@GameTest
	public void movedShipKeepsItsChestAndLeavesNothingBehind(GameTestHelper test) {
		var level = test.getLevel();
		BlockPos pad = test.absolutePos(new BlockPos(1, 1, 1)).above(40), there = pad.above(30);
		level.setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
		level.setBlockAndUpdate(pad.above(), Blocks.CHEST.defaultBlockState());
		level.setBlockAndUpdate(pad.offset(1, 2, 1), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(pad.offset(1, 3, 1), Blocks.TORCH.defaultBlockState());
		((ChestBlockEntity) level.getBlockEntity(pad.above())).setItem(3, new ItemStack(Items.DIAMOND, 7));
		Ship ship = Ship.scan(level, pad);
		check(test, ship.blocks().size() == 3 && ship.missing().size() == 5, "3 blocks, 5 things missing, got " + ship);
		level.setBlockAndUpdate(there.above(), Blocks.STONE.defaultBlockState());
		check(test, !ship.move(level, level, there), "must not land inside something");
		check(test, level.getBlockState(pad.above()).is(Blocks.CHEST) && level.getBlockState(there.above()).is(Blocks.STONE), "a refused move changes nothing");
		level.setBlockAndUpdate(there.above(), Blocks.AIR.defaultBlockState());
		check(test, ship.move(level, level, there), "should move");
		check(test, ((ChestBlockEntity) level.getBlockEntity(there.above())).getItem(3).getCount() == 7, "diamonds should come along");
		check(test, level.getBlockState(there.offset(1, 3, 1)).is(Blocks.TORCH), "torch should come along");
		check(test, Ship.scan(level, pad).blocks().isEmpty(), "nothing left behind");
		check(test, level.getEntitiesOfClass(ItemEntity.class, ship.box().inflate(3)).isEmpty(), "nothing dropped");
		level.setBlockAndUpdate(pad.offset(4, 1, 0), Blocks.STONE.defaultBlockState());
		for (int x = 0; x <= 5; x++) level.setBlockAndUpdate(pad.offset(x, 1, 0), Blocks.STONE.defaultBlockState());
		check(test, Ship.scan(level, pad).problem().equals("touching"), "too wide should be noticed");
		test.succeed();
	}
}
