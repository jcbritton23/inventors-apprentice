package inventorsapprentice.client;

import inventorsapprentice.content.InventionText;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Clues;
import inventorsapprentice.journal.Entry;
import inventorsapprentice.journal.Known;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.ArrayList;
import inventorsapprentice.lab.LabMenu;
import inventorsapprentice.moon.Launches;
import inventorsapprentice.moon.Meteors;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.moon.Ship;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Everything invented in this world: names, traits, and how to make each one again. */
public class JournalScreen extends Screen {
	private static final int WIDE = 340, TALL = 216, ROWS = 7, PAPER = 0xFFEFE3C4, INK = 0xFF3A2A1C, FAINT = 0xFF8A7558, SECRET = 0xFF9020B0, DONE = 0xFF207030;
	private int page;
	private enum View { INVENTIONS, ROCKET, SHIP }
	private View view = View.INVENTIONS;
	private String chosen = "";
	private NameTag tag;
	private List<Entry> shown = List.of();
	private final List<Button> rows = new ArrayList<>();

	public JournalScreen() {
		super(line("journal"));
	}

	private static Component line(String key, Object... values) {
		return Component.translatable("lab.inventors_apprentice." + key, values);
	}

	private int left() {
		return (width - WIDE) / 2;
	}

	private int top() {
		return (height - TALL) / 2;
	}

	private Entry chosen() {
		return Known.all().stream().filter(e -> e.key().equals(chosen)).findFirst().orElse(null);
	}

	@Override
	protected void init() {
		boolean creative = minecraft.player != null && minecraft.player.hasInfiniteMaterials();
		if (view != View.INVENTIONS) go(PadScreen.line("inventions"), View.INVENTIONS, left() + WIDE - 76, top() + 4, 70);
		else if (Known.story().plans() || creative) go(PadScreen.line("rocket"), View.ROCKET, left() + WIDE - 76, top() + 4, 70);
		if (view == View.ROCKET) go(PadScreen.line("fly_next"), View.SHIP, left() + WIDE - 216, top() + 4, 92);
		if (view == View.SHIP) go(PadScreen.line("parts"), View.ROCKET, left() + WIDE - 216, top() + 4, 92);
		addRenderableWidget(Button.builder(Tips.line("help"), b -> minecraft.gui.setScreen(new HelpScreen())).bounds(left() + WIDE - 120, top() + 4, 40, 18).build());
		if (view == View.INVENTIONS && minecraft.player != null && MoonContent.onMoon(minecraft.player)) {
			addRenderableWidget(Button.builder(PadScreen.line("call_home"), b -> {
				ClientPlayNetworking.send(new Launches.Press(BlockPos.ZERO, Launches.CALL_HOME));
				onClose();
			}).bounds(left() + WIDE - 194, top() + 4, 70, 18).build());
		}
		List<Entry> all = Known.all();
		shown = all;
		rows.clear();
		if (view != View.INVENTIONS) all = List.of();
		if (chosen.isEmpty() && !all.isEmpty()) chosen = all.getFirst().key();
		int pages = Math.max(1, (all.size() + ROWS - 1) / ROWS);
		page = Math.clamp(page, 0, pages - 1);
		for (int i = 0; i < ROWS && page * ROWS + i < all.size(); i++) {
			Entry entry = all.get(page * ROWS + i);
			rows.add(addRenderableWidget(Button.builder(InventionText.name(entry.profile(), "Material"), b -> {
				chosen = entry.key();
				rebuildWidgets();
			}).bounds(left() + 28, top() + 26 + i * 22, 118, 20).build()));
		}
		if (pages > 1) {
			addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1)).bounds(left() + 28, top() + 184, 20, 20).build());
			addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1)).bounds(left() + 126, top() + 184, 20, 20).build());
		}
		tag = new NameTag(font, left() + 158, top() + 27);
		tag.widgets().forEach(this::addRenderableWidget);
		tag.show(view != View.INVENTIONS ? null : chosen());
		if (view != View.INVENTIONS) tag.widgets().forEach(this::removeWidget);
	}

	private void go(Component label, View to, int x, int y, int wide) {
		addRenderableWidget(Button.builder(label, b -> {
			tag.flush();
			view = to;
			rebuildWidgets();
		}).bounds(x, y, wide, 18).build());
	}

	private void turn(int by) {
		page += by;
		rebuildWidgets();
	}

	@Override
	public void tick() {
		super.tick();
		tag.tick();
		List<Entry> now = Known.all();
		if (view != View.INVENTIONS || now.equals(shown)) return;
		shown = now;
		for (int i = 0; i < rows.size(); i++) rows.get(i).setMessage(InventionText.name(now.get(page * ROWS + i).profile(), "Material"));
	}

	/** Enter finishes the name. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!tag.isDone(event, getFocused())) return super.keyPressed(event);
		setFocused(tag.finish() ? null : tag.box);
		return true;
	}

	@Override
	public void removed() {
		tag.flush();
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.fill(left() - 4, top() - 4, left() + WIDE + 4, top() + TALL + 4, 0xFF5A3A24);
		graphics.fill(left(), top(), left() + WIDE, top() + TALL, PAPER);
		if (view == View.INVENTIONS) graphics.fill(left() + 151, top() + 6, left() + 152, top() + TALL - 6, 0xFFCDB98F);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		if (view == View.SHIP) {
			drawShip(graphics);
			return;
		}
		if (view != View.INVENTIONS) {
			drawRocket(graphics);
			return;
		}
		List<Entry> all = Known.all();
		graphics.text(font, title, left() + 8, top() + 10, INK, false);
		if (all.isEmpty()) graphics.text(font, line("none"), left() + 8, top() + 32, FAINT, false);
		for (int i = 0; i < ROWS && page * ROWS + i < all.size(); i++) {
			graphics.fakeItem(ModContent.make(ModContent.MATERIAL, all.get(page * ROWS + i).profile(), 1), left() + 8, top() + 28 + i * 22);
		}
		graphics.text(font, line("count", all.size()), left() + 54, top() + 190, FAINT, false);
		tag.drawPaint(graphics);
		int x = left() + 158, y = top() + 52;
		Entry entry = chosen();
		if (entry != null) {
			Profile profile = entry.profile();
			Forms.row(graphics, font, left() + WIDE - 72, top() + 50, profile);
			for (String trait : profile.traits().keySet()) {
				boolean bonus = Rules.get().bonusTraits().contains(trait) || Rules.get().moonTraits().contains(trait);
				graphics.text(font, InventionText.trait(trait).append(" " + profile.level(trait)), x, y, bonus ? SECRET : INK, false);
				if (graphics.mouseX() >= x && graphics.mouseX() < x + 105 && graphics.mouseY() >= y - 1 && graphics.mouseY() < y + 10) {
					graphics.setTooltipForNextFrame(font.split(Component.translatable("about.inventors_apprentice." + trait), 210), graphics.mouseX(), graphics.mouseY());
				}
				y += 11;
			}
			graphics.text(font, line("uses", profile.uses()), x, y, INK, false);
			y += 11;
			if (!profile.quirk().isEmpty()) {
				graphics.text(font, line("quirk", profile.quirk()), x, y, SECRET, false);
				y += 11;
			}
			y += 4;
			graphics.text(font, line("how"), x, y, FAINT, false);
			y += 11;
			for (String recipe : entry.recipes().stream().limit(3).toList()) {
				for (var part : font.split(recipe(recipe), 174)) {
					if (y > top() + 138) break;
					graphics.text(font, part, x, y, INK, false);
					y += 10;
				}
			}
			graphics.text(font, line("hover"), x, top() + 160, FAINT, false);
			graphics.text(font, line("by", entry.inventor()), x, top() + 171, FAINT, false);
		}
		if (!Known.story().plans()) {
			Known.story().meteor().ifPresent(pos -> graphics.text(font, PadScreen.line("look", pos.getX(), pos.getZ()), left() + 158, top() + 148, 0xFFB05010, false));
			if (Known.story().meteor().isEmpty()) graphics.text(font, PadScreen.line(all.size() < Meteors.INVENTIONS ? "soon" : "go_out_short", Meteors.INVENTIONS), left() + 158, top() + 148, 0xFFB05010, false);
		}
		if (tag.taken()) {
			Component taken = line("taken");
			int at = left() + 158, under = top() + 48;
			graphics.nextStratum();
			graphics.fill(at - 2, under, at + font.width(taken) + 6, under + 14, 0xF0204030);
			graphics.text(font, taken, at + 2, under + 3, 0xFFFFE070, false);
		}
	}

	/** From four finished parts to the moon, with the two things he still has to craft. */
	private void drawShip(GuiGraphicsExtractor graphics) {
		graphics.text(font, PadScreen.line("fly"), left() + 8, top() + 10, INK, false);
		int y = top() + 30;
		for (String step : List.of("1", "2", "3", "own")) {
			for (var text : font.split(PadScreen.line("fly." + step, Ship.REACH * 2 + 1, Ship.TALL), WIDE - 24)) {
				graphics.text(font, text, left() + 12, y, step.equals("own") ? 0xFF207030 : INK, false);
				y += 10;
			}
			y += 5;
		}
		y = top() + TALL - 72;
		graphics.text(font, Component.translatable("block.inventors_apprentice.launch_pad"), left() + 12, y, FAINT, false);
		PadScreen.padRecipe(graphics, left() + 12, y + 11);
		graphics.text(font, Component.translatable("block.inventors_apprentice.seat"), left() + 172, y, FAINT, false);
		PadScreen.seatRecipe(graphics, left() + 172, y + 11);
		graphics.text(font, PadScreen.line("own_only"), left() + 232, y + 32, FAINT, false);
	}

	private int held(Profile profile) {
		int found = 0;
		for (int i = 0; i < minecraft.player.getInventory().getContainerSize(); i++) {
			ItemStack stack = minecraft.player.getInventory().getItem(i);
			if (stack.is(ModContent.MATERIAL) && profile.equals(stack.get(ModContent.PROFILE))) found += stack.getCount();
		}
		return found;
	}

	private String name(Profile profile, int room) {
		String name = InventionText.name(profile, "Material").getString();
		return font.width(name) <= room ? name : font.plainSubstrByWidth(name, room - 6) + "...";
	}

	/** Every step for every part, checked off as he goes, counting what he carries. */
	private void drawRocket(GuiGraphicsExtractor graphics) {
		graphics.text(font, PadScreen.line("parts"), left() + 8, top() + 10, INK, false);
		boolean all = Clues.PARTS.stream().allMatch(part -> minecraft.player.getInventory().countItem(MoonContent.parts().get(part)) > 0);
		graphics.text(font, PadScreen.line(all ? "all_done" : "two_steps"), left() + 8, top() + 26, all ? DONE : INK, false);
		int y = top() + 40;
		for (String part : Clues.PARTS) {
			boolean finished = minecraft.player.getInventory().countItem(MoonContent.parts().get(part)) > 0;
			Profile ready = Clues.ready(Known.all(), part, this::held);
			for (int i = 0; i < 9; i++) {
				char c = Clues.SHAPES.get(part).charAt(i);
				int x = left() + 10 + i % 3 * 12, at = y + i / 3 * 12;
				graphics.fill(x, at, x + 11, at + 11, c == 'M' ? finished ? 0xFF6FA860 : ready != null ? 0xFF000000 | Known.color(ready) : 0xFFB8A078 : c == 'R' ? 0xFFC02020 : 0xFFDDCDA6);
			}
			MutableComponent needs = Component.empty().append(PadScreen.line(part)).append(": ");
			Rules.get().rocket().get(part).forEach((trait, level) -> {
				if (needs.getSiblings().size() > 2) needs.append(", ");
				needs.append(InventionText.trait(trait).append(" " + level));
			});
			int x = left() + 54, at = y + 1;
			graphics.text(font, needs, x, at, INK, false);
			if (finished) graphics.text(font, PadScreen.line("part_done"), x, at + 11, DONE, false);
			else if (ready != null) {
				graphics.text(font, PadScreen.line("have", held(ready), name(ready, 170)), x, at + 11, DONE, false);
				graphics.text(font, PadScreen.line("craft_it", Clues.pieces(part)), x, at + 21, DONE, false);
			}
			else {
				List<Clues.Step> steps = Clues.steps(Known.all(), part, this::held);
				for (int i = 0; i < steps.size(); i++) {
					Clues.Step step = steps.get(i);
					at += 10;
					Component text;
					if (steps.size() == 1) text = PadScreen.line("step.only", step.first().getHoverName(), step.second().getHoverName());
					else if (!step.join()) text = PadScreen.line("step.mix", i + 1, step.first().getHoverName(), step.second().getHoverName());
					else text = PadScreen.line("step.join", step.need());
					if (step.made() != null) text = text.copy().append(step.done() ? PadScreen.line("step.done", name(step.made(), 76)) : PadScreen.line("step.more", step.have(), step.need()));
					graphics.text(font, text, x, at, step.done() ? DONE : 0xFFA04800, false);
				}
			}
			y += 41;
		}
		graphics.text(font, PadScreen.line("redstone"), left() + 8, top() + TALL - 11, FAINT, false);
	}

	/** Turns "2*minecraft:redstone+1*@bouncy=60" into "2 Redstone Dust + 1 Bouncy Material". */
	private static Component recipe(String recipe) {
		MutableComponent text = Component.empty();
		boolean moon = recipe.startsWith(LabMenu.MOON_RECIPE);
		if (moon) recipe = recipe.substring(LabMenu.MOON_RECIPE.length());
		for (String part : recipe.split("\\+")) {
			int star = part.indexOf('*');
			String id = part.substring(star + 1);
			if (!text.getSiblings().isEmpty()) text.append(" + ");
			text.append(part.substring(0, star) + " ");
			text.append(id.startsWith("@") ? InventionText.name(Profile.parse(id.substring(1)), "Material")
					: BuiltInRegistries.ITEM.getValue(Identifier.parse(id)).getDefaultInstance().getHoverName());
		}
		return moon ? text.append(" (").append(Component.translatable("block.inventors_apprentice.moon_lab")).append(")") : text;
	}
}
