package inventorsapprentice.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Normal crafting with invented materials. Every piece must be the same material. */
public class InventionRecipe extends CustomRecipe {
	public static final MapCodec<InventionRecipe> MAP_CODEC = Codec.STRING.fieldOf("shape").xmap(InventionRecipe::new, r -> r.shape);
	public static final RecipeSerializer<InventionRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC,
			ByteBufCodecs.STRING_UTF8.map(InventionRecipe::new, (InventionRecipe r) -> r.shape).cast());

	private final String shape;

	public InventionRecipe(String shape) {
		this.shape = shape;
	}

	/** M is the material, S a stick, R redstone, F a Flipstone, and a space is empty. */
	private String pattern(CraftingInput input) {
		return switch (shape) {
			case "block" -> input.width() == 2 && input.height() == 2 ? "MMMM" : null;
			case "boots" -> input.width() == 3 && input.height() == 2 ? "M MM M" : null;
			case "sword" -> input.width() == 1 && input.height() == 3 ? "MMS" : null;
			// The same shapes as iron, so he already knows them.
			case "pickaxe" -> input.width() == 3 && input.height() == 3 ? "MMM S  S " : null;
			case "axe" -> input.width() == 2 && input.height() == 3 ? "MMMS S" : null;
			case "axe_left" -> input.width() == 2 && input.height() == 3 ? "MMSMS " : null;
			case "shovel" -> input.width() == 1 && input.height() == 3 ? "MSS" : null;
			case "helmet" -> input.width() == 3 && input.height() == 2 ? "MMMM M" : null;
			case "chestplate" -> input.width() == 3 && input.height() == 3 ? "M MMMMMMM" : null;
			case "cloak" -> input.width() == 3 && input.height() == 3 ? "MFMMMMMMM" : null;
			case "leggings" -> input.width() == 3 && input.height() == 3 ? "MMMM MM M" : null;
			case "hull" -> input.width() == 3 && input.height() == 3 ? "MMMM MMMM" : null;
			case "engine" -> input.width() == 3 && input.height() == 3 ? "MMMMRMM M" : null;
			case "fuel_tank" -> input.width() == 2 && input.height() == 3 ? "MMMMMM" : null;
			case "window" -> input.width() == 3 && input.height() == 3 ? " M MMM M " : null;
			default -> null;
		};
	}

	private Profile find(CraftingInput input) {
		String pattern = pattern(input);
		if (pattern == null) return null;
		Profile found = null;
		for (int i = 0; i < pattern.length(); i++) {
			ItemStack stack = input.getItem(i);
			switch (pattern.charAt(i)) {
				case 'M' -> {
					Profile profile = stack.is(ModContent.MATERIAL) ? stack.get(ModContent.PROFILE) : null;
					if (profile == null || found != null && !found.equals(profile)) return null;
					found = profile;
				}
				case 'S' -> {
					if (!stack.is(Items.STICK)) return null;
				}
				case 'F' -> {
					if (!stack.is(MoonContent.FLIPSTONE.asItem())) return null;
				}
				case 'R' -> {
					if (!stack.is(Items.REDSTONE)) return null;
				}
				default -> {
					if (!stack.isEmpty()) return null;
				}
			}
		}
		return found != null && Rules.get().rocket().containsKey(shape) && !MoonContent.qualifies(found, shape) ? null : found;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return find(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		Profile profile = find(input);
		if (profile == null) return ItemStack.EMPTY;
		return switch (shape) {
			case "block" -> ModContent.make(ModContent.INVENTION_BLOCK_ITEM, profile, 4);
			case "boots" -> ModContent.make(ModContent.BOOTS, profile, 1);
			case "sword" -> ModContent.make(ModContent.SWORD, profile, 1);
			case "pickaxe", "axe", "axe_left", "shovel", "helmet", "chestplate", "leggings", "cloak" -> ModContent.make(ModContent.GEAR.get(shape), profile, 1);
			default -> ModContent.make(MoonContent.parts().get(shape), profile, 1);
		};
	}

	@Override
	public RecipeSerializer<InventionRecipe> getSerializer() {
		return SERIALIZER;
	}
}
