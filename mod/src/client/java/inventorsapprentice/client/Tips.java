package inventorsapprentice.client;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.journal.Known;
import inventorsapprentice.rules.Rules;
import inventorsapprentice.moon.MoonContent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.network.chat.Component;

/** Pop-up tips, each shown once on this computer, with an off switch. */
public final class Tips {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("inventors_apprentice_tips.txt");
	private static final int EASY_LAB = 5;
	private static Set<String> seen;
	private static long quietUntil;
	private static TutorialToast showing;

	private Tips() {
	}

	static Component line(String key, Object... values) {
		return Component.translatable("help.inventors_apprentice." + key, values);
	}

	private static Set<String> seen() {
		if (seen == null) {
			seen = new TreeSet<>();
			try {
				if (Files.exists(FILE)) seen.addAll(Files.readAllLines(FILE));
			} catch (IOException e) {
				// Worst case, he sees a tip twice.
			}
		}
		return seen;
	}

	private static void save() {
		try {
			Files.write(FILE, seen());
		} catch (IOException e) {
			// Worst case, he sees a tip twice.
		}
	}

	public static boolean on() {
		return !seen().contains("off");
	}

	/** Turning tips back on also shows them all again. */
	static void toggle() {
		if (on()) seen().add("off");
		else seen().clear();
		save();
	}

	/** True only the first time. */
	static boolean first(String tip) {
		if (!on() || !seen().add(tip)) return false;
		save();
		return true;
	}

	static void show(String tip) {
		Minecraft client = Minecraft.getInstance();
		if (System.currentTimeMillis() < quietUntil || client.gui.screen() != null || !first(tip)) return;
		quietUntil = System.currentTimeMillis() + 15000;
		showing = new TutorialToast(client.font, TutorialToast.Icons.RECIPE_BOOK, line("tip." + tip), line("tip." + tip + ".text"), true, 12000);
		client.gui.toastManager().addToast(showing);
	}

	/** Pop-ups would cover the Lab's result slot. */
	static void clear() {
		if (showing != null) showing.hide();
		showing = null;
	}

	/** Step-by-step help under the Lab until he has the hang of it. */
	static boolean guideLab() {
		return on() && Known.all().size() < EASY_LAB;
	}

	/** Until the first mix, one line over the hotbar always says what to do next. */
	private static void firstLab(Minecraft client) {
		if (!on() || !Known.all().isEmpty() || client.gui.screen() != null) return;
		boolean near = BlockPos.betweenClosedStream(client.player.blockPosition().offset(-6, -3, -6), client.player.blockPosition().offset(6, 3, 6))
				.anyMatch(pos -> client.level.getBlockState(pos).is(ModContent.LAB));
		String next = near ? "open" : client.player.getMainHandItem().is(ModContent.LAB_ITEM) ? "place"
				: client.player.getInventory().contains(stack -> stack.is(ModContent.LAB_ITEM)) ? "hold" : "";
		if (!next.isEmpty()) client.player.sendOverlayMessage(line("first." + next));
	}

	static void tick(Minecraft client) {
		if (client.player == null || client.player.tickCount < 60 || client.player.tickCount % 20 != 0) return;
		show("welcome");
		firstLab(client);
		if (Known.all().stream().anyMatch(e -> !e.name().isEmpty())) show("craft");
		if (Known.all().stream().anyMatch(e -> Rules.get().reactions().stream().anyMatch(r -> e.profile().traits().containsKey(r.result())))) show("secret");
		if (Known.story().plans()) show("rocket");
		else if (Known.story().meteor().isPresent()) show("meteor");
		if (MoonContent.onMoon(client.player)) show("moon");
	}
}
