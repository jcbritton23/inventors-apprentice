package inventorsapprentice.test;

import inventorsapprentice.content.InventionBlock;
import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Profile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** Presses the jump key like a person would and measures how high the player really goes. */
public class JumpInRealGame implements FabricClientGameTest {
	private static double highest(ClientGameTestContext context, int ticks) {
		double start = context.computeOnClient(c -> c.player.getY()), top = start;
		for (int i = 0; i < ticks; i++) {
			context.waitTick();
			top = Math.max(top, context.<Double, RuntimeException>computeOnClient(c -> c.player.getY()));
		}
		return top - start;
	}

	private static double jump(ClientGameTestContext context, TestSingleplayerContext world, String boots) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
			player.setItemSlot(EquipmentSlot.FEET, boots == null ? ItemStack.EMPTY : ModContent.make(ModContent.BOOTS, Profile.parse(boots), 1));
		});
		context.waitTicks(20);
		context.getInput().holdKeyFor(options -> options.keyJump, 1);
		double height = highest(context, 60);
		context.waitTicks(100);
		return height;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setGameMode(GameType.SURVIVAL));
			context.waitTicks(40);
			double plain = jump(context, world, null), bouncy = jump(context, world, "bouncy=90"), firework = jump(context, world, "firework=90");
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
				BlockPos pos = player.blockPosition();
				Profile profile = Profile.parse("bouncy=90,disco=60");
				player.level().setBlockAndUpdate(pos, ((InventionBlock) ModContent.INVENTION_BLOCK).stateFor(profile));
				((InventionBlockEntity) player.level().getBlockEntity(pos)).applyComponentsFromItemStack(ModContent.make(ModContent.INVENTION_BLOCK_ITEM, profile, 1));
				player.teleportTo(pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5);
			});
			double trampoline = highest(context, 8);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.teleportTo(player.getX() + 3, player.getY(), player.getZ());
			});
			trampoline = Math.max(trampoline, highest(context, 80));
			float health = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().getHealth());
			System.out.printf("MEASURED plain %.2f, bouncy boots %.2f, firework boots %.2f, bouncy block %.2f, health %.1f%n", plain, bouncy, firework, trampoline, health);
			if (plain > 1.5 || bouncy < plain * 2 || firework < plain * 2 || trampoline < 2 || health < 20) throw new AssertionError("Powers did not work in the real game");
		}
	}
}
