package inventorsapprentice.client;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Known;
import inventorsapprentice.lab.LabMenu;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

public class LabScreen extends AbstractContainerScreen<LabMenu> {
	private static final int PANEL = 0xFFC6C6C6, DARK = 0xFF373737, SLOT = 0xFF8B8B8B, TEXT = 0xFF404040;
	private Button mix;
	private NameTag tag;
	/** The last new material the name box was opened for, so it only grabs the keyboard once. */
	private Profile asked;
	/** What he just made, so the crafting panel stays up after he takes it. */
	private Profile last;
	/** True right after Enter put his invention in his items. */
	private boolean kept;

	public LabScreen(LabMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	private static Component line(String key) {
		return Component.translatable("lab.inventors_apprentice." + key);
	}

	@Override
	protected void init() {
		super.init();
		Tips.clear();
		mix = addRenderableWidget(Button.builder(line("mix"), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, LabMenu.MIX_BUTTON))
				.bounds(leftPos + 86, topPos + 28, 40, 20).build());
		tag = new NameTag(font, leftPos + 1, topPos - 24);
		tag.widgets().forEach(this::addRenderableWidget);
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		tag.show(Known.get(menu.made().get(ModContent.PROFILE)));
		tag.tick();
		Profile made = menu.made().get(ModContent.PROFILE);
		if (made != null) last = made;
		if (made != null || !menu.input(0).isEmpty() || !menu.input(1).isEmpty()) kept = false;
		if (made == null && !(menu.input(0).isEmpty() && menu.input(1).isEmpty())) last = null;
		if (made == null) {
			if (getFocused() == tag.box) setFocused(null);
			asked = null;
		} else if (!made.equals(asked) && !menu.busy() && menu.isNew() && Known.get(made) != null) {
			asked = made;
			if (tag.unnamed()) setFocused(tag.box);
		}
		mix.active = !menu.busy() && (menu.status() == LabMenu.READY || menu.status() == LabMenu.TOO_MUCH);
	}

	/** Enter saves the name and puts the invention in his items, ready for the next mix. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (tag.isDone(event, getFocused())) {
			if (!tag.finish()) {
				setFocused(tag.box);
				return true;
			}
			setFocused(null);
			last = menu.made().get(ModContent.PROFILE);
			minecraft.gameMode.handleContainerInput(menu.containerId, LabMenu.OUTPUT, 0, ContainerInput.QUICK_MOVE, minecraft.player);
			kept = menu.made().isEmpty();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		tag.flush();
		super.removed();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.fill(leftPos - 1, topPos - 1, leftPos + imageWidth + 1, topPos + imageHeight + 1, DARK);
		graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, menu.moon() ? 0xFFB4B8DC : PANEL);
		for (Slot slot : menu.slots) {
			graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, DARK);
			graphics.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 17, topPos + slot.y + 17, SLOT);
		}
		int limit = Rules.get().meltdownAbove();
		int filled = Math.min(100, menu.power() * 100 / limit);
		int color = menu.status() == LabMenu.TOO_MUCH ? 0xFFE03030 : menu.power() > limit * 3 / 4 ? 0xFFF0A020 : 0xFF40B860;
		graphics.fill(leftPos + 58, topPos + 18, leftPos + 160, topPos + 25, DARK);
		graphics.fill(leftPos + 59, topPos + 19, leftPos + 59 + filled, topPos + 24, color);
	}

	/** What works in the Lab is listed on the left, when there is room and tips are on. Help has the same list. */
	private boolean listFits() {
		return Tips.on() && listLeft() >= 2;
	}

	private int listLeft() {
		return leftPos - Mixables.WIDE - 5;
	}

	private int listTop() {
		return Math.max(3, topPos + (imageHeight - Mixables.tall(menu.moon())) / 2);
	}

	/** The naming strip sits above the panel, so clicking it must not throw the item he is holding. */
	@Override
	protected boolean hasClickedOutside(double x, double y) {
		if (listFits() && x >= listLeft() && x < listLeft() + Mixables.WIDE && y >= listTop() && y < listTop() + Mixables.tall(menu.moon())) return false;
		return super.hasClickedOutside(x, y) && tag.widgets().stream().noneMatch(w -> w.isMouseOver(x, y));
	}

	/** The two ingredients circle the result slot while it mixes. */
	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		tag.drawPaint(graphics);
		Profile now = menu.busy() ? null : menu.made().get(ModContent.PROFILE);
		Profile show = menu.busy() ? null : now != null ? now : last;
		int side = leftPos + imageWidth + 6;
		if (listFits()) Mixables.panel(graphics, font, listLeft(), listTop(), menu.moon());
		if (show != null && side + Forms.WIDE < width) Forms.panel(graphics, font, side, topPos, show, Known.color(show));
		if (now != null) {
			if (tag.taken() || menu.isNew() && (tag.unnamed() || getFocused() == tag.box)) {
				Component ask = line(tag.taken() ? "taken" : "ask");
				int wide = font.width(ask), x = Math.max(6, leftPos + (imageWidth - wide) / 2), y = topPos - 36;
				graphics.fill(x - 5, y - 1, x + wide + 5, y + 10, 0xF0204030);
				graphics.text(font, ask, x, y + 1, 0xFFFFE070, false);
				int glow = 0xFF000000 | (System.currentTimeMillis() / 400 % 2 == 0 ? 0xFFE070 : 0xFF9030);
				int l = tag.box.getX() - 2, t = tag.box.getY() - 2, r = l + tag.box.getWidth() + 4, b = t + tag.box.getHeight() + 4;
				graphics.fill(l, t, r, t + 2, glow);
				graphics.fill(l, b - 2, r, b, glow);
				graphics.fill(l, t, l + 2, b, glow);
				graphics.fill(r - 2, t, r, b, glow);
			}
		}
		if (Tips.guideLab()) {
			boolean made = menu.made().has(ModContent.PROFILE);
			String step = menu.busy() ? "" : made ? "step3" : menu.status() == LabMenu.READY ? "step2" : menu.status() == LabMenu.EMPTY ? Known.all().isEmpty() ? "step0" : menu.lastResult() == LabMenu.NOTHING ? "step1" : "step4" : "";
			if (!step.isEmpty()) {
				Component tip = Tips.line(step);
				int wide = font.width(tip), x = leftPos + (imageWidth - wide) / 2, y = topPos + imageHeight + 6;
				graphics.fill(x - 5, y - 4, x + wide + 5, y + 12, 0xE0204030);
				graphics.text(font, tip, x, y, 0xFFB8FFC8, false);
			}
		}
		if (!menu.busy()) return;
		double turn = System.currentTimeMillis() / 90.0;
		for (int i = 0; i < 2; i++) {
			double angle = turn + i * Math.PI;
			graphics.fakeItem(menu.input(i), leftPos + 134 + (int) (Math.cos(angle) * 14), topPos + 30 + (int) (Math.sin(angle) * 14));
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		super.extractLabels(graphics);
		graphics.text(font, line("power"), 26, 18, TEXT, false);
		graphics.text(font, "+", 49, 34, TEXT, false);
		boolean justMixed = menu.status() == LabMenu.EMPTY && menu.lastResult() != LabMenu.NOTHING;
		Component message = menu.busy() ? line("mixing") : kept ? line("kept") : justMixed && !menu.isNew() && menu.lastResult() == LabMenu.MADE ? line("again") : justMixed && menu.lastResult() == LabMenu.BONUS ? Component.translatable("lab.inventors_apprentice.bonus", inventorsapprentice.content.InventionText.trait(menu.bonus())) : justMixed ? line("result" + menu.lastResult()) : line("status" + menu.status());
		int color = kept ? 0xFF207030 : menu.status() == LabMenu.TOO_MUCH ? 0xFFB01010 : justMixed && menu.lastResult() == LabMenu.BONUS ? 0xFF9020B0 : TEXT;
		graphics.text(font, message, (imageWidth - font.width(message)) / 2, 56, color, false);
	}
}
