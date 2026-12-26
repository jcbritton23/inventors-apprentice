package inventorsapprentice.moon;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class LaunchPadBlock extends Block {
	public LaunchPadBlock(Properties properties) {
		super(properties);
	}

	/** Blocks go on top, so he can just start building. Rocket parts open the screen, since that's where the quick rocket is. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean building = hit.getDirection() == Direction.UP && stack.getItem() instanceof BlockItem && !stack.is(MoonContent.LAUNCH_PAD_ITEM)
				&& !MoonContent.parts().containsValue(stack.getItem());
		return building ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer user) Launches.show(user, pos);
		return InteractionResult.SUCCESS;
	}
}
