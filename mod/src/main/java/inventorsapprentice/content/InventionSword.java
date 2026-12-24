package inventorsapprentice.content;

import inventorsapprentice.power.Powers;
import inventorsapprentice.rules.Profile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public class InventionSword extends InventionItem {
	public InventionSword(Properties properties) {
		super(properties, "Sword");
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.hurtEnemy(stack, target, attacker);
		Profile profile = stack.get(ModContent.PROFILE);
		if (profile == null || !(target.level() instanceof ServerLevel level)) return;
		Powers.hit(level, target, attacker, profile);
		if (stack.getDamageValue() + 1 >= stack.getMaxDamage() && !attacker.hasInfiniteMaterials()) Powers.finale(level, target.position(), attacker, profile);
	}
}
