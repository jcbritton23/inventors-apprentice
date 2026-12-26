package inventorsapprentice.client;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.rules.Profile;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Short pages on how everything works, opened from the Journal. */
public class HelpScreen extends Screen {
	private static final List<String> PAGES = List.of("start", "lab", "mix", "what", "name", "craft", "more", "secrets", "moon", "there", "moon_lab", "gate", "cloak");
	private static final int WIDE = 260, TALL = 196, INK = 0xFF3A2A1C, FAINT = 0xFF8A7558;
	private int page;

	public HelpScreen() {
		super(Tips.line("title"));
	}

	private int left() {
		return (width - WIDE) / 2;
	}

	private int top() {
		return (height - TALL) / 2;
	}

	@Override
	protected void init() {
		int y = top() + TALL - 26;
		Button back = addRenderableWidget(Button.builder(Tips.line("back"), b -> turn(-1)).bounds(left() + 8, y, 50, 20).build());
		back.active = page > 0;
		Button next = addRenderableWidget(Button.builder(Tips.line("next"), b -> turn(1)).bounds(left() + 62, y, 50, 20).build());
		next.active = page < PAGES.size() - 1;
		addRenderableWidget(Button.builder(Tips.line(Tips.on() ? "tips_on" : "tips_off"), b -> {
			Tips.toggle();
			rebuildWidgets();
		}).bounds(left() + 116, y, 60, 20).build());
		addRenderableWidget(Button.builder(Tips.line("journal"), b -> minecraft.gui.setScreen(new JournalScreen())).bounds(left() + 180, y, 72, 20).build());
	}

	private void turn(int by) {
		page = Math.clamp(page + by, 0, PAGES.size() - 1);
		rebuildWidgets();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.fill(left() - 4, top() - 4, left() + WIDE + 4, top() + TALL + 4, 0xFF5A3A24);
		graphics.fill(left(), top(), left() + WIDE, top() + TALL, 0xFFEFE3C4);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		String name = PAGES.get(page);
		graphics.text(font, Tips.line(name), left() + 12, top() + 12, INK, false);
		String count = page + 1 + " / " + PAGES.size();
		graphics.text(font, count, left() + WIDE - 12 - font.width(count), top() + 12, FAINT, false);
		int y = top() + 30;
		for (var part : font.split(Tips.line(name + ".text"), WIDE - 24)) {
			graphics.text(font, part, left() + 12, y, INK, false);
			y += 11;
		}
		y = top() + TALL - 92;
		ItemStack stone = new ItemStack(Items.COBBLESTONE), dust = new ItemStack(Items.REDSTONE), iron = new ItemStack(Items.IRON_INGOT);
		Profile profile = Profile.parse("bouncy=90");
		ItemStack m = ModContent.make(ModContent.MATERIAL, profile, 1), no = ItemStack.EMPTY;
		ItemStack flip = new ItemStack(MoonContent.FLIPSTONE), blink = new ItemStack(MoonContent.BLINKSTONE), snooze = new ItemStack(MoonContent.SNOOZESTONE), rock = new ItemStack(MoonContent.MOON_ROCK), metal = new ItemStack(MoonContent.STARMETAL);
		switch (name) {
			case "what" -> {
				int row = 0;
				for (Map.Entry<String, List<ItemStack>> e : Mixables.rows(false).entrySet()) {
					Mixables.row(graphics, font, left() + 12 + row / 5 * 122, top() + 78 + row % 5 * 18, e.getKey(), e.getValue(), INK);
					row++;
				}
			}
			case "lab" -> listed(graphics, new ItemStack(ModContent.LAB_ITEM), no, new ItemStack(Items.TORCH), no, stone, new ItemStack(Items.CRAFTING_TABLE), stone, stone, stone, stone);
			case "craft" -> {
				grid(graphics, left() + 8, y, ModContent.make(ModContent.INVENTION_BLOCK_ITEM, profile, 1), m, m, no, m, m, no, no, no, no);
				grid(graphics, left() + 90, y, ModContent.make(ModContent.BOOTS, profile, 1), m, no, m, m, no, m, no, no, no);
				grid(graphics, left() + 172, y, ModContent.make(ModContent.SWORD, profile, 1), no, m, no, no, m, no, no, new ItemStack(Items.STICK), no);
			}
			case "more" -> {
				ItemStack stick = new ItemStack(Items.STICK);
				grid(graphics, left() + 30, y, ModContent.make(ModContent.PICKAXE, profile, 1), m, m, m, no, stick, no, no, stick, no);
				grid(graphics, left() + 142, y, ModContent.make(ModContent.CHESTPLATE, profile, 1), m, no, m, m, m, m, m, m, m);
			}
			case "there" -> {
				int down = top() + 72;
				for (Item kind : List.of(MoonContent.FLIPSTONE.asItem(), MoonContent.BLINKSTONE.asItem(), MoonContent.SNOOZESTONE.asItem(), MoonContent.STARMETAL.asItem(), MoonContent.MOON_ROCK.asItem())) {
					ItemStack stack = new ItemStack(kind);
					graphics.fakeItem(stack, left() + 12, down);
					graphics.text(font, Component.empty().append(stack.getHoverName()).append(Tips.line("stone." + BuiltInRegistries.ITEM.getKey(kind).getPath())), left() + 33, down + 4, INK, false);
					down += 18;
				}
			}
			case "moon_lab" -> listed(graphics, new ItemStack(MoonContent.MOON_LAB), flip, blink, snooze, rock, new ItemStack(ModContent.LAB_ITEM), rock, rock, rock, rock);
			case "gate" -> listed(graphics, new ItemStack(MoonContent.MOON_GATE, 2), metal, flip, metal, blink, snooze, blink, rock, rock, rock);
			case "cloak" -> listed(graphics, ModContent.make(ModContent.CLOAK, profile, 1), m, new ItemStack(MoonContent.FLIPSTONE), m, m, m, m, m, m, m);
			case "moon" -> listed(graphics, new ItemStack(MoonContent.LAUNCH_PAD_ITEM), iron, iron, iron, stone, dust, stone, stone, stone, stone);
			default -> {
			}
		}
	}

	/** A recipe with a list beside it that names every item and how many it takes. */
	private void listed(GuiGraphicsExtractor graphics, ItemStack made, ItemStack... items) {
		grid(graphics, left() + 12, top() + TALL - 92, made, items);
		Map<Item, Integer> counts = new LinkedHashMap<>();
		for (ItemStack item : items) if (!item.isEmpty()) counts.merge(item.getItem(), 1, Integer::sum);
		int y = top() + TALL - 32 - 17 * Math.max(3, counts.size());
		for (Map.Entry<Item, Integer> e : counts.entrySet()) {
			ItemStack shown = Stream.of(items).filter(i -> i.is(e.getKey())).findFirst().orElseThrow();
			graphics.fakeItem(shown, left() + 108, y);
			graphics.text(font, Component.literal(e.getValue() + " ").append(shown.is(ModContent.MATERIAL) ? Tips.line("yours") : shown.getHoverName()), left() + 128, y + 4, INK, false);
			y += 17;
		}
	}

	private void grid(GuiGraphicsExtractor graphics, int x, int y, ItemStack made, ItemStack... items) {
		for (int i = 0; i < 9; i++) {
			int sx = x + i % 3 * 18, sy = y + i / 3 * 18;
			graphics.fill(sx, sy, sx + 17, sy + 17, 0xFFCDB98F);
			if (!items[i].isEmpty()) graphics.fakeItem(items[i], sx, sy);
		}
		graphics.text(font, ">", x + 57, y + 22, INK, false);
		graphics.fakeItem(made, x + 64, y + 18);
	}
}
