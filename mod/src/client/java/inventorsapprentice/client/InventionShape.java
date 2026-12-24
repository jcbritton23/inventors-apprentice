package inventorsapprentice.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Profile;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Picks an invention's shape from what it is made of, so new things look new and the same thing always looks the same. */
public record InventionShape() implements SelectItemModelProperty<String> {
	/** The first one is the plain lump, which the item model falls back to. */
	static final List<String> SHAPES = List.of("lump", "crystal", "ingot", "star", "donut", "gear", "egg", "drop", "cube", "bolt", "heart", "mushroom");
	public static final Type<InventionShape, String> TYPE = Type.create(MapCodec.unit(new InventionShape()), Codec.STRING);

	static String of(Profile profile) {
		return profile == null ? SHAPES.getFirst() : SHAPES.get(Math.floorMod(profile.key().hashCode(), SHAPES.size()));
	}

	@Override
	public String get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
		return of(stack.get(ModContent.PROFILE));
	}

	@Override
	public Type<InventionShape, String> type() {
		return TYPE;
	}

	@Override
	public Codec<String> valueCodec() {
		return Codec.STRING;
	}
}
