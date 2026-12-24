package inventorsapprentice.client;

import inventorsapprentice.content.InventionText;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Profile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The three things any material can be crafted into, and what each one would do. */
final class Forms {
	static final List<String> ALL = List.of("block", "boots", "sword", "tool", "armor");
	private static final List<String> SHAPES = List.of("MM MM    ", "M MM M   ", " M  M  S ");
	static final int WIDE = 118;

	private Forms() {
	}

	private static ItemStack stack(int form, Profile profile) {
		return ModContent.make(form == 0 ? ModContent.INVENTION_BLOCK_ITEM : form == 1 ? ModContent.BOOTS : form == 2 ? ModContent.SWORD : form == 3 ? ModContent.PICKAXE : ModContent.CHESTPLATE, profile, 1);
	}

	static MutableComponent name(String form) {
		return Component.translatable("form.inventors_apprentice." + form);
	}

	/** A panel beside the Lab: how to craft each one, and what it does. */
	static void panel(GuiGraphicsExtractor graphics, Font font, int x, int y, Profile profile, int color) {
		List<List<FormattedCharSequence>> texts = new ArrayList<>();
		List<FormattedCharSequence> also = font.split(Component.translatable("lab.inventors_apprentice.also"), WIDE - 12);
		int tall = 20 + also.size() * 10;
		for (String form : ALL.subList(0, 3)) {
			List<FormattedCharSequence> lines = new ArrayList<>();
			InventionText.uses(profile, form).forEach(use -> lines.addAll(font.split(use, WIDE - 12)));
			texts.add(lines.subList(0, Math.min(4, lines.size())));
			tall += 24 + texts.getLast().size() * 10;
		}
		graphics.fill(x - 1, y - 1, x + WIDE + 1, y + tall + 1, 0xFF373737);
		graphics.fill(x, y, x + WIDE, y + tall, 0xFFEFE3C4);
		graphics.text(font, Component.translatable("lab.inventors_apprentice.make"), x + 6, y + 5, 0xFF3A2A1C, false);
		y += 18;
		for (int i = 0; i < 3; i++) {
			for (int c = 0; c < 9; c++) {
				char what = SHAPES.get(i).charAt(c);
				int cx = x + 6 + c % 3 * 6, cy = y + c / 3 * 6;
				graphics.fill(cx, cy, cx + 5, cy + 5, what == 'M' ? 0xFF000000 | color : what == 'S' ? 0xFF8A5A2C : 0xFFD5C49C);
			}
			graphics.fakeItem(stack(i, profile), x + 28, y);
			graphics.text(font, name(ALL.get(i)), x + 48, y + 5, 0xFF3A2A1C, false);
			y += 20;
			for (FormattedCharSequence line : texts.get(i)) {
				graphics.text(font, line, x + 6, y, 0xFF6A5540, false);
				y += 10;
			}
			y += 4;
		}
		for (FormattedCharSequence line : also) {
			graphics.text(font, line, x + 6, y, 0xFF207030, false);
			y += 10;
		}
	}

	/** A small picture of each. Pointing at one tells how to craft it and what it does. */
	static void row(GuiGraphicsExtractor graphics, Font font, int x, int y, Profile profile) {
		for (int i = 0; i < ALL.size(); i++) {
			int ix = x + i % 3 * 20, iy = y + i / 3 * 19;
			graphics.fakeItem(stack(i, profile), ix, iy);
			if (graphics.mouseX() < ix || graphics.mouseX() >= ix + 18 || graphics.mouseY() < iy || graphics.mouseY() >= iy + 18) continue;
			List<FormattedCharSequence> lines = new ArrayList<>(font.split(name(ALL.get(i)).append(": ").append(Component.translatable("form.inventors_apprentice." + ALL.get(i) + ".how")), 210));
			InventionText.uses(profile, ALL.get(i)).forEach(use -> lines.addAll(font.split(use.withStyle(ChatFormatting.GRAY), 210)));
			graphics.setTooltipForNextFrame(lines, graphics.mouseX(), graphics.mouseY());
		}
	}
}
