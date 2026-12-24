package inventorsapprentice.moon;

import inventorsapprentice.journal.Journal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Sits in the crater. Open it or break it: either way he gets the rocket plans and a little fuel. */
public class CapsuleBlock extends Block {
	public CapsuleBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			level.removeBlock(pos, false);
			open(server, pos);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel server) open(server, pos);
		return super.playerWillDestroy(level, pos, state, player);
	}

	private static void open(ServerLevel level, BlockPos pos) {
		Block.popResource(level, pos, new ItemStack(Items.GUNPOWDER, 4));
		level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 50, 0.2, 0.2, 0.2, 0.2);
		level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1, 1.5F);
		Journal.of(level.getServer()).findPlans(level.getServer());
		level.getPlayers(p -> p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) < 1024).forEach(p -> Launches.title(p, net.minecraft.network.chat.Component.translatable("moon.inventors_apprentice.plans"), 60));
	}
}
