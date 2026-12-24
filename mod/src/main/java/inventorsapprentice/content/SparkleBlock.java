package inventorsapprentice.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A found material that gives itself away with sparkles and a sound, and pops when mined. */
public class SparkleBlock extends Block {
	private final SimpleParticleType particle;
	private final SoundEvent hum;
	private final SoundEvent pop;
	private final float pitch;

	public SparkleBlock(Properties properties, SimpleParticleType particle, SoundEvent hum, SoundEvent pop, float pitch) {
		super(properties);
		this.particle = particle;
		this.hum = hum;
		this.pop = pop;
		this.pitch = pitch;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(particle, pos.getX() - 0.1 + random.nextDouble() * 1.2, pos.getY() - 0.1 + random.nextDouble() * 1.2, pos.getZ() - 0.1 + random.nextDouble() * 1.2, 0, 0.02, 0);
		}
		if (random.nextInt(12) == 0) level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, hum, SoundSource.BLOCKS, 0.6F, pitch + random.nextFloat() * 0.3F, false);
	}

	@Override
	public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
		super.destroy(level, pos, state);
		if (!level.isClientSide()) level.playSound(null, pos, pop, SoundSource.BLOCKS, 1, pitch);
	}
}
