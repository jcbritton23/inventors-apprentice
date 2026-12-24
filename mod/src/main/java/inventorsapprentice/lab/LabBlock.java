package inventorsapprentice.lab;

import inventorsapprentice.moon.MoonContent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class LabBlock extends Block {
	private final boolean moon;

	public LabBlock(Properties properties, boolean moon) {
		super(properties);
		this.moon = moon;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (moon && level.dimension() != MoonContent.MOON) {
			if (player instanceof ServerPlayer user) user.sendOverlayMessage(Component.translatable("lab.inventors_apprentice.moon_only"));
			return InteractionResult.SUCCESS;
		}
		if (!level.isClientSide()) player.openMenu(state.getMenuProvider(level, pos));
		return InteractionResult.SUCCESS;
	}

	@Override
	protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
		return new SimpleMenuProvider((id, inventory, player) -> new LabMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
				Component.translatable("block.inventors_apprentice." + (moon ? "moon_lab" : "lab")));
	}
}
