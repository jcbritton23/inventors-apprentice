package inventorsapprentice.moon;

import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Hull, engine, fuel tank, window, or plain shell, in the color of the material it was made from. */
public class RocketPartBlock extends Block implements EntityBlock {
	public RocketPartBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new InventionBlockEntity(pos, state);
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		ItemStack stack = super.getCloneItemStack(level, pos, state, includeData);
		if (level.getBlockEntity(pos) instanceof InventionBlockEntity entity && entity.profile() != null) stack.set(ModContent.PROFILE, entity.profile());
		return stack;
	}
}
