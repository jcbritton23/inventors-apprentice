package inventorsapprentice.test;

import inventorsapprentice.content.InventionBlock;
import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.power.Boots;
import inventorsapprentice.power.Powers;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public class PowerTests {
	private static final BlockPos POS = new BlockPos(2, 1, 2);

	private static void check(GameTestHelper test, boolean ok, String message) {
		if (!ok) throw test.assertionException(Component.literal(message));
	}

	private static InventionBlockEntity place(GameTestHelper test, Profile profile) {
		test.setBlock(POS, ((InventionBlock) ModContent.INVENTION_BLOCK).stateFor(profile));
		InventionBlockEntity entity = test.getBlockEntity(POS, InventionBlockEntity.class);
		entity.applyComponentsFromItemStack(ModContent.make(ModContent.INVENTION_BLOCK_ITEM, profile, 1));
		return entity;
	}

	/** Every trait, at every strength, in every form, with every finale, while a cow watches. */
	@GameTest(maxTicks = 200, padding = 24)
	public void everyPowerRunsAndHurtsNoAnimals(GameTestHelper test) {
		ServerPlayer player = test.makeMockServerPlayerInLevel();
		player.snapTo(test.absoluteVec(net.minecraft.world.phys.Vec3.atBottomCenterOf(POS.above())));
		LivingEntity cow = test.spawnWithNoFreeWill(EntityTypes.COW, POS.offset(1, 1, 0));
		float health = cow.getHealth();
		for (String trait : Rules.get().traitOrder()) {
			for (int points : new int[] {20, 50, 80}) {
				Profile profile = new Profile(trait.equals("echo") ? Map.of(trait, points) : Map.of(trait, points, "echo", 60));
				InventionBlockEntity block = place(test, profile);
				check(test, block.profile().equals(profile), trait + " block");
				LivingEntity zombie = test.spawnWithNoFreeWill(EntityTypes.ZOMBIE, POS.offset(0, 1, 1));
				Powers.block(test.getLevel(), test.absolutePos(POS), player, profile);
				Powers.jump(test.getLevel(), player, profile);
				Powers.land(test.getLevel(), player, profile, 5);
				Powers.wearing(test.getLevel(), player, profile);
				Powers.hit(test.getLevel(), zombie, player, profile);
				inventorsapprentice.power.Digging.dig(test.getLevel(), player, test.absolutePos(POS.above(3)), Blocks.STONE.defaultBlockState(), true, profile);
				player.setItemSlot(EquipmentSlot.CHEST, ModContent.make(ModContent.CHESTPLATE, profile, 1));
				inventorsapprentice.power.Armor.hitBack(player, zombie, EquipmentSlot.CHEST);
				Powers.finale(test.getLevel(), player.position(), player, profile);
				zombie.discard();
			}
		}
		test.setBlock(POS, Blocks.STONE);
		test.runAfterDelay(150, () -> {
			check(test, cow.isAlive() && cow.getHealth() == health, "the cow should be fine");
			test.assertBlockPresent(Blocks.STONE, POS);
			test.succeed();
		});
	}

	@GameTest
	public void bouncyBlockLaunches(GameTestHelper test) {
		place(test, Profile.parse("bouncy=90"));
		LivingEntity cow = test.spawnWithNoFreeWill(EntityTypes.COW, POS.above());
		InventionBlock.use(test.getLevel(), test.absolutePos(POS), cow);
		check(test, cow.getDeltaMovement().y > 1, "should launch, speed was " + cow.getDeltaMovement().y);
		test.succeed();
	}

	@GameTest
	public void electricZapsMonstersOnly(GameTestHelper test) {
		ServerPlayer player = test.makeMockServerPlayerInLevel();
		LivingEntity zombie = test.spawnWithNoFreeWill(EntityTypes.ZOMBIE, POS.offset(1, 1, 0));
		LivingEntity cow = test.spawnWithNoFreeWill(EntityTypes.COW, POS.offset(0, 1, 1));
		Powers.block(test.getLevel(), test.absolutePos(POS), player, Profile.parse("electric=90"));
		check(test, zombie.getHealth() < zombie.getMaxHealth(), "zombie should be zapped");
		check(test, cow.getHealth() == cow.getMaxHealth(), "cow should not");
		test.succeed();
	}

	@GameTest
	public void wornOutBlockStaysAndWakesUp(GameTestHelper test) {
		Profile profile = Profile.parse("bouncy=90,electric=90");
		InventionBlockEntity block = place(test, profile);
		int count = 0;
		while (!block.wear()) count++;
		check(test, count + 1 == profile.uses(), "should last " + profile.uses() + ", lasted " + (count + 1));
		check(test, block.tired(), "should be tired");
		test.assertBlockPresent(ModContent.INVENTION_BLOCK, POS);
		LivingEntity cow = test.spawnWithNoFreeWill(EntityTypes.COW, POS.above());
		InventionBlock.use(test.getLevel(), test.absolutePos(POS), cow);
		check(test, cow.getDeltaMovement().y <= 0.1, "a tired block should do nothing");
		block.refresh();
		check(test, !block.tired(), "should wake up");
		test.succeed();
	}

	@GameTest
	public void bootsWearOutWithAFinale(GameTestHelper test) {
		ServerPlayer player = test.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		Profile profile = Profile.parse("bouncy=100,electric=80");
		player.setItemSlot(EquipmentSlot.FEET, ModContent.make(ModContent.BOOTS, profile, 1));
		int jumps = 0;
		while (!player.getItemBySlot(EquipmentSlot.FEET).isEmpty() && jumps < 1000) {
			Boots.use(player, profile);
			jumps++;
		}
		check(test, jumps == profile.uses(), "should last " + profile.uses() + " jumps, lasted " + jumps);
		test.succeed();
	}

	@GameTest
	public void speedySwordSwingsFaster(GameTestHelper test) {
		ItemStack slow = ModContent.make(ModContent.SWORD, Profile.parse("bouncy=60"), 1), fast = ModContent.make(ModContent.SWORD, Profile.parse("speedy=90"), 1);
		check(test, !slow.getComponents().equals(fast.getComponents()), "swords should differ");
		test.succeed();
	}

	private static ServerPlayer standing(GameTestHelper test, int x, int z) {
		ServerPlayer player = test.makeMockServerPlayerInLevel();
		player.snapTo(test.absoluteVec(new net.minecraft.world.phys.Vec3(x + 0.5, 2, z + 0.5)));
		return player;
	}

	@GameTest(maxTicks = 100, padding = 8)
	public void sizesChangeAndWearOff(GameTestHelper test) {
		test.setBlock(POS, Blocks.STONE);
		LivingEntity cow = test.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(2, 2, 2));
		Powers.block(test.getLevel(), test.absolutePos(POS), cow, Profile.parse("shrinky=90"));
		check(test, cow.getScale() < 0.5, "should be tiny, was " + cow.getScale());
		Powers.finale(test.getLevel(), cow.position(), cow, Profile.parse("shrinky=90"));
		BlockPos roof = cow.blockPosition().above();
		test.getLevel().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
		// The finale lasts 100 ticks, so ask for a short one instead.
		inventorsapprentice.power.MoonPowers.size(cow, 0.3, 5);
		test.runAfterDelay(20, () -> {
			check(test, cow.getScale() < 0.5, "must not grow with a stone over its head, was " + cow.getScale());
			test.getLevel().removeBlock(roof, false);
		});
		test.runAfterDelay(40, () -> {
			check(test, cow.getScale() == 1, "should be back to normal, was " + cow.getScale());
			check(test, cow.getHealth() == cow.getMaxHealth(), "and unhurt");
			test.succeed();
		});
	}

	@GameTest(maxTicks = 100, padding = 8)
	public void gravityFlipsAndComesBack(GameTestHelper test) {
		LivingEntity cow = test.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(2, 2, 2));
		Powers.block(test.getLevel(), test.absolutePos(POS), cow, Profile.parse("flippy=90"));
		var gravity = net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY;
		check(test, cow.getAttributeValue(gravity) < 0, "gravity should be upside down, was " + cow.getAttributeValue(gravity));
		test.runAfterDelay(60, () -> {
			check(test, cow.getAttributeValue(gravity) > 0.07, "gravity should be back, was " + cow.getAttributeValue(gravity));
			test.succeed();
		});
	}

	@GameTest(padding = 8)
	public void phasingGoesThroughWallsButNotBedrock(GameTestHelper test) {
		for (int y = 2; y <= 4; y++) for (int x = 0; x <= 4; x++) test.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
		ServerPlayer player = standing(test, 2, 2);
		player.setYRot(0);
		player.setShiftKeyDown(true);
		double start = player.getZ();
		boolean south = player.getDirection() == net.minecraft.core.Direction.SOUTH;
		Powers.jump(test.getLevel(), player, Profile.parse("phasing=90"));
		check(test, south && player.getZ() - start > 2, "should come out the far side, moved " + (player.getZ() - start));
		check(test, test.getLevel().noCollision(player, player.getBoundingBox()), "and not be stuck");
		for (int y = 2; y <= 4; y++) for (int x = 0; x <= 4; x++) test.setBlock(new BlockPos(x, y, 4), Blocks.BEDROCK);
		player.snapTo(test.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 2.5)));
		player.setYRot(0);
		Powers.jump(test.getLevel(), player, Profile.parse("phasing=90"));
		check(test, Math.abs(player.getZ() - start) < 0.1, "bedrock should stop him, moved " + (player.getZ() - start));
		test.succeed();
	}

	@GameTest(padding = 12)
	public void phasingBlocksAreConnected(GameTestHelper test) {
		Profile profile = Profile.parse("phasing=90");
		place(test, profile);
		BlockPos other = POS.offset(4, 0, 4);
		test.setBlock(other, ((InventionBlock) ModContent.INVENTION_BLOCK).stateFor(profile));
		test.getBlockEntity(other, InventionBlockEntity.class).applyComponentsFromItemStack(ModContent.make(ModContent.INVENTION_BLOCK_ITEM, profile, 1));
		ServerPlayer player = standing(test, POS.getX(), POS.getZ());
		Powers.block(test.getLevel(), test.absolutePos(POS), player, profile);
		check(test, player.blockPosition().equals(test.absolutePos(other).above()), "should pop out of the other block, is at " + test.relativePos(player.blockPosition()));
		Powers.block(test.getLevel(), test.absolutePos(other), player, profile);
		check(test, player.blockPosition().equals(test.absolutePos(other).above()), "should have to step off first");
		test.succeed();
	}

	@GameTest(padding = 8)
	public void cluckySwordMakesChickens(GameTestHelper test) {
		ServerPlayer player = standing(test, 2, 2);
		LivingEntity zombie = test.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 2, 2)), cow = test.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(1, 2, 2));
		Profile profile = Profile.parse("clucky=90");
		Powers.hit(test.getLevel(), zombie, player, profile);
		cow.setHealth(2);
		Powers.hit(test.getLevel(), cow, player, profile);
		test.runAfterDelay(5, () -> {
			check(test, zombie.isAlive(), "a healthy zombie stays a zombie");
			zombie.setHealth(8);
			Powers.hit(test.getLevel(), zombie, player, profile);
		});
		test.runAfterDelay(10, () -> {
			check(test, zombie.isRemoved(), "a weak zombie should be gone");
			check(test, cow.isAlive() && !cow.isRemoved(), "animals never change");
			test.assertEntityPresent(EntityTypes.CHICKEN);
			test.succeed();
		});
	}

	/** Someone in survival, facing a wall of stone with one odd block in it. */
	private static ServerPlayer digger(GameTestHelper test, String profile) {
		for (int x = 0; x <= 4; x++) for (int y = 2; y <= 6; y++) for (int z = 4; z <= 6; z++) test.setBlock(new BlockPos(x, y, z), Blocks.STONE);
		ServerPlayer player = standing(test, 2, 1);
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.setYRot(0);
		player.setXRot(0);
		player.setItemSlot(EquipmentSlot.MAINHAND, ModContent.make(ModContent.PICKAXE, Profile.parse(profile), 1));
		return player;
	}

	private static int stone(GameTestHelper test) {
		int left = 0;
		for (int x = 0; x <= 4; x++) for (int y = 2; y <= 6; y++) for (int z = 4; z <= 6; z++) if (test.getBlockState(new BlockPos(x, y, z)).is(Blocks.STONE)) left++;
		return left;
	}

	@GameTest(maxTicks = 60, padding = 8)
	public void explosivePickaxeDigsNineButNotChests(GameTestHelper test) {
		ServerPlayer player = digger(test, "explosive=90");
		test.setBlock(new BlockPos(1, 4, 4), Blocks.CHEST);
		player.gameMode.destroyBlock(test.absolutePos(new BlockPos(2, 4, 4)));
		test.runAfterDelay(5, () -> {
			check(test, stone(test) == 74 - 8, "should dig 8 of 9, dug " + (74 - stone(test)));
			test.assertBlockPresent(Blocks.CHEST, new BlockPos(1, 4, 4));
			check(test, player.getMainHandItem().getDamageValue() == 1, "extras should be free, cost " + player.getMainHandItem().getDamageValue());
			player.setShiftKeyDown(true);
			player.gameMode.destroyBlock(test.absolutePos(new BlockPos(2, 4, 5)));
		});
		test.runAfterDelay(10, () -> {
			check(test, stone(test) == 74 - 9, "sneaking should dig one, dug " + (74 - 8 - stone(test)));
			test.succeed();
		});
	}

	@GameTest(maxTicks = 60, padding = 8)
	public void hotPickaxeCooksAndElectricDigsVeins(GameTestHelper test) {
		ServerPlayer player = digger(test, "heat_proof=90,electric=90");
		for (int x = 1; x <= 3; x++) test.setBlock(new BlockPos(x, 4, 4), Blocks.IRON_ORE);
		player.gameMode.destroyBlock(test.absolutePos(new BlockPos(1, 4, 4)));
		test.runAfterDelay(10, () -> {
			check(test, stone(test) == 72, "should leave the stone alone, left " + stone(test));
			test.assertBlockPresent(Blocks.AIR, new BlockPos(3, 4, 4));
			int ingots = test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(test.absolutePos(POS)).inflate(8)).stream()
					.filter(e -> e.getItem().is(net.minecraft.world.item.Items.IRON_INGOT)).mapToInt(e -> e.getItem().getCount()).sum();
			check(test, ingots == 3, "should drop 3 cooked iron, got " + ingots);
			test.succeed();
		});
	}

	@GameTest(maxTicks = 80, padding = 8)
	public void bouncyArmorLaunchesWhateverHits(GameTestHelper test) {
		ServerPlayer player = standing(test, 2, 2);
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		LivingEntity zombie = test.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 2, 2));
		var sources = test.getLevel().damageSources();
		float[] health = new float[1];
		// Waits between hits, because Minecraft ignores a second one right after the first.
		test.runAfterDelay(2, () -> {
			player.hurtServer(test.getLevel(), sources.inFire(), 2);
			health[0] = player.getHealth();
			check(test, health[0] < player.getMaxHealth(), "fire should hurt without the armor");
			player.setItemSlot(EquipmentSlot.CHEST, ModContent.make(ModContent.CHESTPLATE, Profile.parse("bouncy=90,heat_proof=60"), 1));
		});
		test.runAfterDelay(30, () -> {
			health[0] = player.getHealth();
			player.hurtServer(test.getLevel(), sources.inFire(), 2);
			check(test, player.getHealth() == health[0], "fire should not hurt with it");
			player.hurtServer(test.getLevel(), sources.mobAttack(zombie), 4);
			check(test, player.getHealth() < health[0], "the zombie should hurt him");
			check(test, zombie.getDeltaMovement().y > 0.8, "zombie should be launched, speed " + zombie.getDeltaMovement().y);
			check(test, player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() == 1, "costs one use, cost " + player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue());
			test.succeed();
		});
	}

	@GameTest(padding = 8)
	public void blocksMixWithWhatTheyTouch(GameTestHelper test) {
		Profile electric = Profile.parse("electric=80");
		place(test, electric);
		java.util.function.Supplier<Map<String, inventorsapprentice.power.Touching.Extra>> now = () -> inventorsapprentice.power.Touching.extras(test.getLevel(), test.absolutePos(POS), electric);
		for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) test.setBlock(POS.relative(side), Blocks.AIR);
		check(test, now.get().isEmpty(), "alone it is just itself, got " + now.get());
		test.setBlock(POS.east(), Blocks.DIRT);
		check(test, now.get().isEmpty(), "dirt does nothing, got " + now.get());
		// Beside each of these: the Lab's bonus for that mix if there is one, or else what the neighbor has to lend.
		Map<net.minecraft.world.level.block.Block, String[]> beside = Map.of(Blocks.LAVA, new String[] {"explosive=60", "explosive"}, Blocks.SLIME_BLOCK, new String[] {"bouncy=90", "bouncy"},
				Blocks.WATER, new String[] {"slippery=60", "slippery"}, Blocks.GLOWSTONE, new String[] {"glowing=90", ""});
		beside.forEach((block, has) -> {
			test.setBlock(POS.east(), block);
			String bonus = inventorsapprentice.rules.Mixer.mix(electric, 1, Profile.parse(has[0]), 1).bonus();
			java.util.Set<String> want = !bonus.isEmpty() ? java.util.Set.of(bonus) : has[1].isEmpty() ? java.util.Set.of() : java.util.Set.of(has[1]);
			check(test, now.get().keySet().equals(want) && now.get().values().stream().allMatch(e -> e.bonus() == !bonus.isEmpty()), block + " should give " + want + ", got " + now.get());
		});
		test.setBlock(POS.east(), Blocks.AIR);
		test.succeed();
	}
}
