package inventorsapprentice.content;

import inventorsapprentice.rules.Profile;
import inventorsapprentice.power.Powers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** One block type for every invention. What it is made of lives in its block entity. */
public class InventionBlock extends Block implements EntityBlock {
	public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
	public static final BooleanProperty CLEAR = BooleanProperty.create("clear");

	public InventionBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIGHT, 0).setValue(CLEAR, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIGHT, CLEAR);
	}

	public BlockState stateFor(Profile profile) {
		if (profile == null) return defaultBlockState();
		return defaultBlockState().setValue(LIGHT, profile.level("glowing") * 5).setValue(CLEAR, profile.level("see_through") > 0);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return stateFor(context.getItemInHand().get(ModContent.PROFILE));
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		super.stepOn(level, pos, state, entity);
		if (level instanceof ServerLevel server && entity instanceof LivingEntity who && !entity.isSteppingCarefully()) use(server, pos, who);
	}

	/** Does its powers once. Only players wear it out. */
	public static void use(ServerLevel level, BlockPos pos, LivingEntity who) {
		if (!(level.getBlockEntity(pos) instanceof InventionBlockEntity entity) || entity.tired() || !entity.ready(level.getGameTime())) return;
		Powers.block(level, pos, who, entity.profile());
		if (who instanceof Player && entity.wear()) Powers.finale(level, Vec3.atCenterOf(pos).add(0, 1, 0), who, entity.profile());
	}

	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double distance) {
		boolean soft = level.getBlockEntity(pos) instanceof InventionBlockEntity block && !block.tired()
				&& (block.profile().level("bouncy") > 0 || block.profile().level("floaty") > 0);
		if (!soft) super.fallOn(level, state, pos, entity, distance);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		boolean open = context.isDescending() && level.getBlockEntity(pos) instanceof InventionBlockEntity block && !block.tired() && block.profile().level("ghostly") > 0;
		return open ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
	}

	@Override
	protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
		int tough = level.getBlockEntity(pos) instanceof InventionBlockEntity block && block.profile() != null ? block.profile().level("tough") : 0;
		return super.getDestroyProgress(state, player, level, pos) / (1 + tough * 2);
	}

	/** Tapping a tired block with more of the same material wakes it up. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModContent.MATERIAL) && level.getBlockEntity(pos) instanceof InventionBlockEntity block && block.tired()
				&& block.profile() != null && block.profile().equals(stack.get(ModContent.PROFILE))) {
			if (!level.isClientSide()) {
				block.refresh();
				stack.consume(1, player);
			}
			return InteractionResult.SUCCESS;
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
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
