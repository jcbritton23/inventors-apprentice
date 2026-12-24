package inventorsapprentice.content;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

public class InventionBlockItem extends BlockItem {
	private final String kind;

	public InventionBlockItem(Block block, Properties properties, String kind) {
		super(block, properties);
		this.kind = kind;
	}

	@Override
	public Component getName(ItemStack stack) {
		return InventionText.name(stack.get(ModContent.PROFILE), kind);
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		InventionText.describe(stack.get(ModContent.PROFILE), lines);
	}
}
