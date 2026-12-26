package inventorsapprentice.test;

import com.mojang.blaze3d.platform.InputConstants;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Profile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Puts on a Moon Cloak on Earth, jumps with the real key, falls from high up, and takes it off again. */
public class CloakJump implements FabricClientGameTest {
	private static double jump(ClientGameTestContext context, String picture) {
		double start = context.computeOnClient(client -> client.player.getY()), best = 0;
		context.getInput().holdKey(InputConstants.KEY_SPACE);
		context.waitTicks(2);
		context.getInput().releaseKey(InputConstants.KEY_SPACE);
		for (int tick = 0; tick < 70; tick++) {
			context.waitTick();
			double now = context.computeOnClient(client -> client.player.getY()) - start;
			if (now > best) best = now;
			if (tick == 14 && picture != null) context.takeScreenshot(picture);
		}
		return best;
	}

	private static void wear(TestSingleplayerContext world, ItemStack stack) {
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.CHEST, stack));
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("gamemode survival @a");
			context.waitTicks(40);
			double before = jump(context, null);
			wear(world, ModContent.make(ModContent.CLOAK, Profile.parse("bouncy=70"), 1));
			context.waitTicks(20);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			context.waitTicks(5);
			context.takeScreenshot("cloak_1_worn");
			double with = jump(context, "cloak_2_jump");
			world.getServer().runCommand("execute as @a at @s run tp @s ~ ~25 ~");
			context.waitTicks(200);
			float health = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().getHealth());
			if (health < 20) throw new AssertionError("The fall hurt him: " + health);
			wear(world, ItemStack.EMPTY);
			context.waitTicks(20);
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			double after = jump(context, null);
			System.out.println("[cloak] jumps: before " + before + ", with it " + with + ", after " + after);
			if (before > 1.5 || with < 3 || after > 1.5) throw new AssertionError("Jumps were wrong");
		}
	}
}
