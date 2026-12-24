package inventorsapprentice.moon;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** Gray hills with craters. The ground height is a plain function of x and z, so it is cheap and always the same. */
public class MoonGenerator extends ChunkGenerator {
	public static final MapCodec<MoonGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, i.stable(MoonGenerator::new)));
	private static final SimplexNoise HILLS = new SimplexNoise(RandomSource.create(1969));
	private final Holder<Biome> biome;

	public MoonGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	/** The y of the top block. */
	public static int height(int x, int z) {
		double y = 70 + HILLS.get(x / 110.0, z / 110.0) * 6 + HILLS.get(x / 28.0 + 500, z / 28.0) * 1.2;
		return (int) Math.round(y + craters(x, z, 56, 5, 14, 7) + craters(x, z, 190, 24, 42, 13));
	}

	/** At most one crater in each square of the grid: a bowl with a raised rim. */
	private static double craters(int x, int z, int grid, int smallest, int biggest, int salt) {
		double change = 0;
		int gx = Math.floorDiv(x, grid), gz = Math.floorDiv(z, grid);
		for (int cx = gx - 1; cx <= gx + 1; cx++) {
			for (int cz = gz - 1; cz <= gz + 1; cz++) {
				long h = (cx * 341873128712L + cz * 132897987541L + salt) * 0x9E3779B97F4A7C15L;
				h ^= h >>> 32;
				if ((h & 3) == 0) continue;
				double r = smallest + (h >>> 8 & 255) / 255.0 * (biggest - smallest);
				double far = Math.hypot(x - (cx + (h >>> 16 & 255) / 255.0) * grid, z - (cz + (h >>> 24 & 255) / 255.0) * grid) / r;
				if (far < 1) change += r * 0.32 * (far * far - 1) + r * 0.08 * far * far;
				else if (far < 1.5) change += r * 0.08 * (1.5 - far) * 2;
			}
		}
		return change;
	}

	private static BlockState at(int y, int top) {
		return y == 0 ? Blocks.BEDROCK.defaultBlockState() : y > top - 3 ? MoonContent.MOON_DUST.defaultBlockState() : MoonContent.MOON_ROCK.defaultBlockState();
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random, StructureManager structures, WorldGenRegion region, Set<Holder<Biome>> biomes) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int top = height(chunk.getPos().getMinBlockX() + x, chunk.getPos().getMinBlockZ() + z);
				for (int y = 0; y <= top; y++) chunk.setBlockState(pos.set(x, y, z), at(y, top));
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		int top = height(x, z);
		NoiseColumn column = new NoiseColumn(0, top + 1);
		for (int y = 0; y <= top; y++) column.setSolid(y);
		return column;
	}

	@Override
	public void addDebugScreenInfo(BiConsumer<String, String> add, RandomState random, BlockPos feet, SamplerContext context) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public int getGenDepth() {
		return 256;
	}

	@Override
	public int getSeaLevel() {
		return -63;
	}
}
