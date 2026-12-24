package inventorsapprentice.client;

import inventorsapprentice.journal.Entry;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.journal.Known;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** The name box, silly name button, and color button, shared by the Lab and the Journal. */
final class NameTag {
	private static final List<String> FIRST = List.of("Grandma", "Wobble", "Captain", "Turbo", "Professor", "Mega", "Suspicious", "Soggy", "Royal", "Forbidden", "Sneaky", "Cosmic");
	private static final List<String> LAST = List.of("Goop", "Noodle", "Biscuit", "Thunder", "Pickle", "Pants", "Nugget", "Burp", "Waffle", "Banana", "Moose", "Sock");
	private static final int[] COLORS = {-1, 0xE84040, 0xFF9030, 0xFFD84A, 0x5FD35F, 0x40F0B0, 0x4AA8FF, 0x7060E0, 0xF050D0, 0xF4F4F4, 0x303040};

	final EditBox box;
	final Button silly, paint;
	private String key = "", sent = "";
	private int color = -1, wait;
	/** True after he presses Enter on a name another invention has, until he changes it. */
	private boolean taken;

	NameTag(Font font, int x, int y) {
		box = new EditBox(font, x, y, 92, 18, Component.translatable("lab.inventors_apprentice.name"));
		box.setMaxLength(Journal.LONGEST_NAME);
		box.setHint(Component.translatable("lab.inventors_apprentice.name"));
		box.setResponder(text -> {
			wait = 8;
			taken = false;
		});
		silly = Button.builder(Component.translatable("lab.inventors_apprentice.silly"), b -> {
			box.setValue(pick(FIRST) + " " + pick(LAST));
			send();
		}).bounds(x + 95, y - 1, 56, 20).build();
		paint = Button.builder(Component.empty(), b -> {
			int at = 0;
			for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == color) at = i;
			color = COLORS[(at + 1) % COLORS.length];
			send();
		}).bounds(x + 154, y - 1, 20, 20).build();
		show(null);
	}

	private static String pick(List<String> words) {
		return words.get(ThreadLocalRandom.current().nextInt(words.size()));
	}

	List<AbstractWidget> widgets() {
		return List.of(box, silly, paint);
	}

	void show(Entry entry) {
		boolean on = entry != null;
		widgets().forEach(w -> w.setVisible(on));
		if (!on) {
			flush();
			key = "";
		} else if (!entry.key().equals(key)) {
			flush();
			key = entry.key();
			color = entry.color();
			box.setValue(entry.name());
			sent = entry.name();
			wait = 0;
			taken = false;
		}
	}

	/** Sends a moment after he stops typing. */
	void tick() {
		if (wait > 0 && --wait == 0) flush();
	}

	void flush() {
		if (!key.isEmpty() && !box.getValue().equals(sent)) send();
	}

	/** Enter means done, even right after pressing Silly name or the color. */
	boolean isDone(KeyEvent event, GuiEventListener focused) {
		return event.isConfirmation() && !key.isEmpty() && focused != null && widgets().contains(focused);
	}

	/** Saves the name. False if another invention already has it. */
	boolean finish() {
		String name = box.getValue().strip();
		taken = !name.isEmpty() && Known.all().stream().anyMatch(e -> !e.key().equals(key) && e.name().equalsIgnoreCase(name));
		if (!taken) flush();
		return !taken;
	}

	boolean taken() {
		return taken;
	}

	private void send() {
		if (key.isEmpty()) return;
		sent = box.getValue();
		wait = 0;
		ClientPlayNetworking.send(new Journal.Rename(key, sent, color));
	}

	/** True while something new is waiting for its first name. */
	boolean unnamed() {
		return !key.isEmpty() && Known.name(inventorsapprentice.rules.Profile.parse(key)).isEmpty();
	}

	void drawPaint(GuiGraphicsExtractor graphics) {
		if (!paint.isVisible() || key.isEmpty()) return;
		int shade = 0xFF000000 | Known.color(inventorsapprentice.rules.Profile.parse(key));
		graphics.fill(paint.getX() + 4, paint.getY() + 4, paint.getX() + 16, paint.getY() + 16, shade);
	}
}
