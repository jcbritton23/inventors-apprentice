package inventorsapprentice.content;

import inventorsapprentice.journal.Known;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

public class InventionItem extends Item {
	private final String kind;

	public InventionItem(Properties properties, String kind) {
		super(properties);
		this.kind = kind;
	}

	/** Keeps worn boots and swords the color he picked. */
	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		super.inventoryTick(stack, level, owner, slot);
		DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
		if (dyed == null || !stack.has(ModContent.PROFILE)) return;
		int color = Known.color(stack.get(ModContent.PROFILE));
		if ((dyed.rgb() & 0xFFFFFF) != color) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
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
