package inventorsapprentice.test;

import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Profile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Not in the normal list: does an update keep his world? Run it once with the old version and once with the new one, with KEEP_WORLD naming a folder.
 * The first run fills a world and copies it there. The second opens that copy and compares everything.
 */
public class KeepWorld implements FabricClientGameTest {
	private static void copy(Path from, Path to) {
		try (var all = Files.walk(from)) {
			for (Path p : all.toList()) {
				Path at = to.resolve(from.relativize(p).toString());
				if (Files.isDirectory(p)) Files.createDirectories(at);
				else if (!p.endsWith("session.lock")) Files.copy(p, at);
			}
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private static void clear(Path folder) {
		try (var all = Files.walk(folder)) {
			for (Path p : all.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void fill(MinecraftServer server) {
		ServerPlayer player = player(server);
		Journal journal = Journal.of(server);
		String[] keys = {"tough=90", "explosive=90", "tough=80,explosive=50,frosty=50", "heat_proof=90", "floaty=90", "bouncy=70", "glowing=90"};
		String[] names = {"Bob", "Boom", "Captain Waffle", "", "Cloud Pants", "Boingo", "Sun Goop"};
		for (int i = 0; i < keys.length; i++) {
			journal.record(server, Profile.parse(keys[i]), "Tester", "1*minecraft:cobblestone+1*minecraft:cobblestone");
			if (!names[i].isEmpty()) journal.rename(server, keys[i], names[i], i % 2 == 0 ? 0xE84040 : -1);
		}
		BlockPos at = new BlockPos(0, player.blockPosition().getY(), 6);
		journal.meteorFell(server, at.offset(40, 0, 0));
		journal.findPlans(server);
		journal.visitMoon(server);
		player.getInventory().clearContent();
		int slot = 0;
		for (String key : keys) player.getInventory().setItem(slot++, ModContent.make(ModContent.MATERIAL, Profile.parse(key), 5 + slot));
		player.getInventory().setItem(slot++, ModContent.make(ModContent.SWORD, Profile.parse(keys[2]), 1));
		ItemStack boots = ModContent.make(ModContent.BOOTS, Profile.parse(keys[5]), 1);
		boots.setDamageValue(7);
		player.getInventory().setItem(slot++, boots);
		for (var part : MoonContent.parts().entrySet()) player.getInventory().setItem(slot++, ModContent.make(part.getValue(), Profile.parse(keys[2]), 1));
		var level = player.level();
		level.setBlockAndUpdate(at, ModContent.LAB.defaultBlockState());
		level.setBlockAndUpdate(at.offset(1, 0, 0), ModContent.INVENTION_BLOCK.defaultBlockState());
		InventionBlockEntity made = (InventionBlockEntity) level.getBlockEntity(at.offset(1, 0, 0));
		made.applyComponentsFromItemStack(ModContent.make(ModContent.INVENTION_BLOCK_ITEM, Profile.parse(keys[5]), 1));
		made.setChanged();
		level.setBlockAndUpdate(at.offset(2, 0, 0), Blocks.CHEST.defaultBlockState());
		((ChestBlockEntity) level.getBlockEntity(at.offset(2, 0, 0))).setItem(3, ModContent.make(ModContent.MATERIAL, Profile.parse(keys[6]), 33));
		((ChestBlockEntity) level.getBlockEntity(at.offset(2, 0, 0))).setItem(4, new ItemStack(Items.DIAMOND, 9));
		level.setBlockAndUpdate(at.offset(6, 0, 0), MoonContent.LAUNCH_PAD.defaultBlockState());
		for (int up = 1; up < 4; up++) level.setBlockAndUpdate(at.offset(6, up, 0), Blocks.OAK_PLANKS.defaultBlockState());
		level.setBlockAndUpdate(at.offset(7, 1, 0), Block.byItem(MoonContent.parts().get("engine")).defaultBlockState());
		level.setBlockAndUpdate(at.offset(7, 2, 0), MoonContent.SEAT.defaultBlockState());
	}

	private static List<String> describe(MinecraftServer server) {
		List<String> all = new ArrayList<>();
		ServerPlayer player = player(server);
		Journal journal = Journal.of(server);
		journal.entries().forEach(e -> all.add("journal " + e));
		all.add("story " + journal.story());
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty()) all.add("item " + i + " " + stack + " " + stack.getHoverName().getString() + " " + stack.get(ModContent.PROFILE) + " damage " + stack.getDamageValue() + "/" + stack.getMaxDamage());
		}
		int y = journal.story().meteor().orElseThrow().getY();
		for (int x = 0; x <= 8; x++) for (int up = 0; up < 4; up++) {
			BlockPos at = new BlockPos(x, y + up, 6);
			if (player.level().getBlockState(at).isAir()) continue;
			var inside = player.level().getBlockEntity(at);
			all.add("block " + at + " " + player.level().getBlockState(at) + (inside == null ? "" : " " + inside.saveWithFullMetadata(server.registryAccess())));
		}
		return all;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		Path kept = Path.of(System.getenv("KEEP_WORLD")), list = kept.resolveSibling(kept.getFileName() + ".txt");
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(20);
			if (!Files.exists(kept)) world.getServer().runOnServer(KeepWorld::fill);
			context.waitTicks(20);
			if (!Files.exists(kept)) {
				List<String> now = world.getServer().computeOnServer(KeepWorld::describe);
				try {
					Files.write(list, now);
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			}
			save = world.getWorldSave();
		}
		if (!Files.exists(kept)) {
			copy(save.getSaveDirectory(), kept);
			System.out.println("[keep] saved the old world");
			return;
		}
		clear(save.getSaveDirectory());
		copy(kept, save.getSaveDirectory());
		try (TestSingleplayerContext world = save.open()) {
			context.waitTicks(40);
			List<String> now = world.getServer().computeOnServer(KeepWorld::describe), before;
			try {
				before = Files.readAllLines(list);
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
			if (!now.equals(before)) {
				for (int i = 0; i < Math.max(now.size(), before.size()); i++) {
					String a = i < before.size() ? before.get(i) : "", b = i < now.size() ? now.get(i) : "";
					if (!a.equals(b)) System.out.println("[keep] BEFORE " + a + "\n[keep] AFTER  " + b);
				}
				throw new AssertionError("The update changed his world");
			}
			System.out.println("[keep] all " + now.size() + " things are the same after the update");
			context.takeScreenshot("keep_world");
		}
	}
}
