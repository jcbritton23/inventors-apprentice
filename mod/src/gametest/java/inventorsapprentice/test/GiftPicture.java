package inventorsapprentice.test;

import com.mojang.blaze3d.platform.InputConstants;
import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Profile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Not a check: builds the scene on the opening screen and takes its picture. */
public class GiftPicture implements FabricClientGameTest {
	private static BlockPos o;

	private static void block(ServerLevel level, BlockPos at, String profile) {
		level.setBlockAndUpdate(at, ModContent.INVENTION_BLOCK.defaultBlockState());
		if (level.getBlockEntity(at) instanceof InventionBlockEntity e) {
			e.applyComponentsFromItemStack(ModContent.make(ModContent.INVENTION_BLOCK_ITEM, Profile.parse(profile), 1));
			e.setChanged();
		}
	}

	private static void inventor(ServerLevel level, BlockPos at, float turn, String look, String sword) {
		ArmorStand kid = new ArmorStand(EntityTypes.ARMOR_STAND, level);
		kid.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		kid.setYRot(turn);
		kid.setShowArms(true);
		kid.setNoBasePlate(true);
		Profile p = Profile.parse(look);
		kid.setItemSlot(EquipmentSlot.HEAD, ModContent.make(ModContent.HELMET, p, 1));
		kid.setItemSlot(EquipmentSlot.CHEST, ModContent.make(ModContent.CHESTPLATE, p, 1));
		kid.setItemSlot(EquipmentSlot.LEGS, ModContent.make(ModContent.LEGGINGS, p, 1));
		kid.setItemSlot(EquipmentSlot.FEET, ModContent.make(ModContent.BOOTS, p, 1));
		kid.setItemSlot(EquipmentSlot.MAINHAND, ModContent.make(ModContent.SWORD, Profile.parse(sword), 1));
		level.addFreshEntity(kid);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("execute in inventors_apprentice:moon run tp @a 300 120 300");
			context.waitTicks(80);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, 300, 285);
				o = new BlockPos(300, y, 285);
				for (int x = -14; x <= 14; x++) for (int z = -5; z <= 16; z++) {
					for (int up = 0; up < 16; up++) level.setBlock(o.offset(x, up, z), Blocks.AIR.defaultBlockState(), 2);
					for (int down = 1; down < 5; down++) level.setBlock(o.offset(x, -down, z), (down == 1 ? MoonContent.MOON_DUST : MoonContent.MOON_ROCK).defaultBlockState(), 2);
				}
				// The rocket, red.
				BlockPos pad = o.offset(6, 0, 0);
				level.setBlockAndUpdate(pad, MoonContent.LAUNCH_PAD.defaultBlockState());
				var shell = ModContent.make(ModContent.SHELL_ITEM, Profile.parse("explosive=70,heat_proof=60"), 1);
				for (int up = 1; up <= 8; up++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
					boolean corner = x != 0 && z != 0, middle = x == 0 && z == 0;
					if (!(up == 1 ? corner : up <= 6 ? !middle : up == 7 ? !corner : middle)) continue;
					BlockPos at = pad.offset(x, up, z);
					if (z == 1 && x == 0 && (up == 4 || up == 5)) {
						level.setBlockAndUpdate(at, MoonContent.parts().get("window") instanceof net.minecraft.world.item.BlockItem b ? b.getBlock().defaultBlockState() : Blocks.GLASS.defaultBlockState());
						continue;
					}
					level.setBlockAndUpdate(at, ModContent.SHELL.defaultBlockState());
					if (level.getBlockEntity(at) instanceof InventionBlockEntity e) {
						e.applyComponentsFromItemStack(shell);
						e.setChanged();
					}
				}
				level.setBlockAndUpdate(pad.above(1), Block("engine"));
				// A tree made of inventions.
				BlockPos tree = o.offset(-6, 0, 0);
				level.setBlockAndUpdate(tree, Blocks.SPRUCE_LOG.defaultBlockState());
				String[] balls = {"explosive=90,glowing=40", "glowing=90", "electric=90,glowing=40", "disco=60,glowing=40"};
				int n = 0;
				int[] wide = {3, 2, 2, 1, 1, 0};
				for (int up = 0; up < wide.length; up++) for (int x = -wide[up]; x <= wide[up]; x++) for (int z = -wide[up]; z <= wide[up]; z++) {
					if (Math.abs(x) + Math.abs(z) > wide[up] + (up == 2 || up == 4 ? 0 : 1) && wide[up] > 0) continue;
					boolean front = z >= 0 && Math.abs(x) + Math.abs(z) >= wide[up];
					block(level, tree.offset(x, up + 1, z), front && (x * 3 + up * 5 + z * 7 + 40) % 4 == 0 ? balls[n++ % balls.length] : "bouncy=90");
				}
				level.setBlockAndUpdate(tree.above(7), Blocks.OCHRE_FROGLIGHT.defaultBlockState());
				// The Lab, presents, and two inventors.
				level.setBlockAndUpdate(o.offset(0, 0, 2), ModContent.LAB.defaultBlockState());
				block(level, o.offset(-3, 0, 4), "explosive=90");
				block(level, o.offset(-8, 0, 5), "electric=90,glowing=30");
				block(level, o.offset(-9, 0, 4), "disco=90");
				inventor(level, o.offset(-1, 0, 4), -12, "electric=90", "glowing=90");
				inventor(level, o.offset(2, 0, 4), 12, "firework=80", "speedy=90");
				player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
				player.teleportTo(o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 14.5);
			});
			context.getInput().lookAt(180.0F, -9.0F);
			context.getInput().pressKey(InputConstants.KEY_F1);
			context.waitTicks(100);
			context.takeScreenshot(TestScreenshotOptions.of("gift").withSize(1920, 1080));
		}
	}

	private static net.minecraft.world.level.block.state.BlockState Block(String part) {
		return net.minecraft.world.level.block.Block.byItem(MoonContent.parts().get(part)).defaultBlockState();
	}
}
