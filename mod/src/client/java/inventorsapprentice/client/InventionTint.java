package inventorsapprentice.client;

import com.mojang.serialization.MapCodec;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Known;
import inventorsapprentice.rules.Profile;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Colors an invention's icon by what it is made of. */
public record InventionTint() implements ItemTintSource {
	public static final MapCodec<InventionTint> MAP_CODEC = MapCodec.unit(new InventionTint());

	@Override
	public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
		return color(stack.get(ModContent.PROFILE));
	}

	static int color(Profile profile) {
		return 0xFF000000 | (profile == null ? 0xFFFFFF : Known.color(profile));
	}

	@Override
	public MapCodec<InventionTint> type() {
		return MAP_CODEC;
	}
}
