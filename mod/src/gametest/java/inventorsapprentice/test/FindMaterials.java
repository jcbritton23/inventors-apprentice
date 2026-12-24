package inventorsapprentice.test;

import inventorsapprentice.content.ModContent;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Makes a normal world and counts how much of each new material really appears. */
public class FindMaterials implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
			world.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos spawn = server.getPlayerList().getPlayers().getFirst().blockPosition();
				Map<Block, Integer> near = count(level, spawn);
				System.out.println("[materials] 81 chunks at spawn: " + near);
				var mountain = level.findClosestBiome3d(b -> b.is(BiomeTags.IS_MOUNTAIN), spawn, 6400, 32, 64);
				if (mountain == null) throw new AssertionError("no mountain nearby to check");
				Map<Block, Integer> high = count(level, mountain.getFirst());
				System.out.println("[materials] 81 chunks at a mountain " + (int) Math.sqrt(mountain.getFirst().distSqr(spawn)) + " blocks away: " + high);
				for (Block block : new Block[] {ModContent.FIZZSTONE, ModContent.CHIMESTONE, ModContent.EMBERGLASS}) {
					if (near.get(block) == 0) throw new AssertionError(block + " never appeared");
				}
				for (BlockPos place : new BlockPos[] {spawn, mountain.getFirst()}) {
					int good = 0, hits = 0;
					for (int i = 0; i < 40; i++) {
						BlockPos spot = inventorsapprentice.moon.Meteors.spot(level, place);
						if (spot == null) continue;
						good++;
						if (hits >= 6) continue;
						hits++;
						inventorsapprentice.moon.Meteors.impact(level, spot);
						BlockPos capsule = inventorsapprentice.journal.Journal.of(server).story().meteor().orElseThrow();
						if (!level.getBlockState(capsule).is(inventorsapprentice.moon.MoonContent.CAPSULE)) throw new AssertionError("no capsule at " + capsule);
						int metal = 0;
						for (BlockPos p : BlockPos.betweenClosed(capsule.offset(-3, -5, -3), capsule.offset(3, 3, 3))) if (level.getBlockState(p).is(inventorsapprentice.moon.MoonContent.STARMETAL)) metal++;
						if (metal < 5) throw new AssertionError("only " + metal + " starmetal at " + capsule);
						if (capsule.distManhattan(spot) > 5 || level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, capsule.getX(), capsule.getZ()) != capsule.getY() + 1) throw new AssertionError("buried capsule at " + capsule + " for " + spot);
					}
					System.out.println("[materials] meteorite near " + place + ": " + good + " of 40 tries found a spot, " + hits + " landed");
				}
				int mountains = 0;
				BlockPos c = mountain.getFirst();
				for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
					BlockPos at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, c.offset(x * 16, 0, z * 16));
					if (level.getBiome(at).is(BiomeTags.IS_MOUNTAIN)) mountains++;
				}
				System.out.println("[materials] mountain chunks " + mountains + ", Cloudwool each " + (double) high.get(ModContent.CLOUDWOOL) / Math.max(1, mountains));
				if (high.get(ModContent.CLOUDWOOL) == 0) throw new AssertionError("no Cloudwool on the mountain");
			});
		}
	}

	private static Map<Block, Integer> count(ServerLevel level, BlockPos center) {
		Map<Block, Integer> found = new LinkedHashMap<>();
		for (Block block : new Block[] {ModContent.FIZZSTONE, ModContent.CLOUDWOOL, ModContent.CHIMESTONE, ModContent.EMBERGLASS}) found.put(block, 0);
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				ChunkAccess chunk = level.getChunk((center.getX() >> 4) + x, (center.getZ() >> 4) + z);
				chunk.findBlocks(state -> found.containsKey(state.getBlock()), (pos, state) -> found.merge(state.getBlock(), 1, Integer::sum));
			}
		}
		return found;
	}
}
