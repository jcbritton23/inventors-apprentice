package inventorsapprentice.content;

import inventorsapprentice.rules.Profile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class InventionBlockEntity extends BlockEntity {
	private Profile profile;
	private int worn;
	private long lastUse = Long.MIN_VALUE;

	public InventionBlockEntity(BlockPos pos, BlockState state) {
		super(ModContent.INVENTION_BLOCK_ENTITY, pos, state);
	}

	public Profile profile() {
		return profile;
	}

	/** A tired block keeps its place but has no powers. */
	public boolean tired() {
		return profile == null || worn >= profile.uses();
	}

	/** At most two uses a second, so standing still does not burn through it. */
	boolean ready(long now) {
		if (lastUse != Long.MIN_VALUE && now - lastUse < 10) return false;
		lastUse = now;
		return true;
	}

	/** Counts one use. True exactly when this use wears it out. */
	public boolean wear() {
		if (tired()) return false;
		worn++;
		if (tired()) setChanged();
		else super.setChanged();
		return tired();
	}

	public void refresh() {
		worn = 0;
		setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		String saved = input.getStringOr("profile", "");
		try {
			profile = saved.isEmpty() ? null : Profile.parse(saved);
		} catch (RuntimeException e) {
			profile = null;
		}
		worn = input.getIntOr("worn", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (profile != null) output.putString("profile", profile.key());
		output.putInt("worn", worn);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		profile = components.get(ModContent.PROFILE);
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		if (profile != null) components.set(ModContent.PROFILE, profile);
	}
}
