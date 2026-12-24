package inventorsapprentice.content;

import inventorsapprentice.power.Digging;
import inventorsapprentice.power.Powers;
import inventorsapprentice.rules.Profile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Pickaxe, axe, or shovel. The powers themselves are in Digging. */
public class InventionTool extends InventionItem {
	public InventionTool(Properties properties, String kind) {
		super(properties, kind);
	}

	/** Extra blocks dug by a power are free. */
	@Override
	public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
		if (Digging.extra()) return true;
		Profile profile = stack.get(ModContent.PROFILE);
		boolean last = stack.getDamageValue() + 1 >= stack.getMaxDamage() && !owner.hasInfiniteMaterials();
		boolean used = super.mineBlock(stack, level, state, pos, owner);
		if (last && stack.isEmpty() && profile != null && level instanceof ServerLevel server) Powers.finale(server, Vec3.atCenterOf(pos), owner, profile);
		return used;
	}
}
