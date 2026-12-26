package inventorsapprentice.client;

import inventorsapprentice.content.InventionText;
import inventorsapprentice.rules.Rules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The list of what works in the Lab: each power, and pictures of what gives it. */
final class Mixables {
	static final int WIDE = 118, ROW = 16;
	private static final int MOST = 3;

	private Mixables() {
	}

	/** Each power with the things that give it, easiest first. The Moon Lab's list starts with the moon powers. */
	static Map<String, List<ItemStack>> rows(boolean moon) {
		Map<String, List<ItemStack>> rows = new LinkedHashMap<>();
		if (moon) Rules.get().moonTraits().forEach(t -> rows.put(t, new ArrayList<>()));
		Rules.get().traitOrder().forEach(t -> rows.putIfAbsent(t, new ArrayList<>()));
		Rules.get().ingredients().forEach((id, traits) -> {
			String main = traits.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
			List<ItemStack> row = rows.get(main);
			if (row != null && row.size() < MOST) row.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))));
		});
		if (!moon) rows.keySet().removeAll(Rules.get().moonTraits());
		rows.values().removeIf(List::isEmpty);
		return rows;
	}

	/** One power and its pictures. Pointing at a picture shows its name. */
	static void row(GuiGraphicsExtractor graphics, Font font, int x, int y, String trait, List<ItemStack> items, int ink) {
		graphics.text(font, InventionText.trait(trait), x, y + 4, ink, false);
		for (int i = 0; i < items.size(); i++) {
			int at = x + 65 + i * 16;
			graphics.fakeItem(items.get(i), at, y);
			if (graphics.mouseX() >= at && graphics.mouseX() < at + 16 && graphics.mouseY() >= y && graphics.mouseY() < y + 16) {
				graphics.setTooltipForNextFrame(font.split(items.get(i).getHoverName(), 210), graphics.mouseX(), graphics.mouseY());
			}
		}
	}

	static int tall(boolean moon) {
		return 20 + rows(moon).size() * ROW;
	}

	/** The panel beside the Lab. */
	static void panel(GuiGraphicsExtractor graphics, Font font, int x, int y, boolean moon) {
		graphics.fill(x - 1, y - 1, x + WIDE + 1, y + tall(moon) + 1, 0xFF373737);
		graphics.fill(x, y, x + WIDE, y + tall(moon), 0xFFC6C6C6);
		graphics.text(font, Tips.line("mixables"), x + 4, y + 5, 0xFF207030, false);
		int down = y + 17;
		for (Map.Entry<String, List<ItemStack>> e : rows(moon).entrySet()) {
			row(graphics, font, x + 3, down, e.getKey(), e.getValue(), 0xFF404040);
			down += ROW;
		}
	}
}
