package inventorsapprentice.client;

import inventorsapprentice.moon.Launches;
import inventorsapprentice.moon.MoonContent;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The launch pad: what the ship has, what it still needs, and the big buttons. */
public class PadScreen extends Screen {
	private static final int WIDE = 210, TALL = 190, GOOD = 0xFF60E080, BAD = 0xFFFF8070, PLAIN = 0xFFE0E6F0;
	private final Launches.Status status;

	public PadScreen(Launches.Status status) {
		super(line("pad"));
		this.status = status;
	}

	static Component line(String key, Object... values) {
		return Component.translatable("moon.inventors_apprentice." + key, values);
	}

	static void seatRecipe(GuiGraphicsExtractor graphics, int x, int y) {
		recipe(graphics, x, y, "W  WW PP ");
	}

	static void padRecipe(GuiGraphicsExtractor graphics, int x, int y) {
		recipe(graphics, x, y, "IIICRCCCC");
	}

	/** A crafting shape, drawn as a 3 by 3 grid of real items. */
	private static void recipe(GuiGraphicsExtractor graphics, int x, int y, String shape) {
		for (int i = 0; i < 9; i++) {
			int at = x + i % 3 * 18, down = y + i / 3 * 18;
			graphics.fill(at, down, at + 17, down + 17, 0xFF8B8B8B);
			switch (shape.charAt(i)) {
				case 'W' -> graphics.fakeItem(new ItemStack(Items.WOOL.asList().getFirst()), at, down);
				case 'P' -> graphics.fakeItem(new ItemStack(Items.OAK_PLANKS), at, down);
				case 'I' -> graphics.fakeItem(new ItemStack(Items.IRON_INGOT), at, down);
				case 'R' -> graphics.fakeItem(new ItemStack(Items.REDSTONE), at, down);
				case 'C' -> graphics.fakeItem(new ItemStack(Items.COBBLESTONE), at, down);
				default -> {
				}
			}
		}
	}

	private int left() {
		return (width - WIDE) / 2;
	}

	private int top() {
		return (height - TALL) / 2;
	}

	private boolean hasShip() {
		return !status.problem().equals("no_ship");
	}

	private boolean canLaunch() {
		return status.problem().isEmpty() && status.missing().isEmpty() && (status.moon() || status.fuel() >= Launches.FUEL);
	}

	@Override
	protected void init() {
		int y = top() + TALL - 28;
		if (hasShip()) button(canLaunch(), status.moon() ? "fly_home" : "launch", Launches.LAUNCH, left() + 10, y);
		else button(status.held().size() == MoonContent.parts().size(), "build", Launches.BUILD, left() + 10, y);
		if (status.moon()) button(true, "call_home", Launches.CALL_HOME, left() + 108, y);
	}

	private void button(boolean on, String key, int press, int x, int y) {
		Button button = addRenderableWidget(Button.builder(line(key), b -> {
			ClientPlayNetworking.send(new Launches.Press(status.pad(), press));
			onClose();
		}).bounds(x, y, 92, 20).build());
		button.active = on;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.fill(left() - 2, top() - 2, left() + WIDE + 2, top() + TALL + 2, 0xFF7088B0);
		graphics.fill(left(), top(), left() + WIDE, top() + TALL, 0xF0182030);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int x = left() + 10, y = top() + 10;
		graphics.text(font, title, x, y, 0xFFFFFFFF, true);
		y += 16;
		for (var part : font.split(line(hasShip() ? status.problem().isEmpty() ? "ship" : status.problem() : "no_ship", status.blocks()), WIDE - 20)) {
			graphics.text(font, part, x, y, status.problem().isEmpty() ? PLAIN : hasShip() ? BAD : PLAIN, false);
			y += 10;
		}
		y += 4;
		List<String> rows = new ArrayList<>(MoonContent.parts().keySet());
		if (hasShip()) rows.add("seat");
		for (String row : rows) {
			boolean ok = hasShip() ? !status.missing().contains(row) : status.held().contains(row);
			graphics.fakeItem(new ItemStack(row.equals("seat") ? MoonContent.SEAT_ITEM : MoonContent.parts().get(row)), x, y - 4);
			graphics.text(font, line(row).copy().append(ok ? line("yes") : line("no")), x + 22, y, ok ? GOOD : BAD, false);
			if (row.equals("seat") && !ok) seatRecipe(graphics, left() + WIDE - 62, y - 42);
			y += 17;
		}
		if (!status.moon() && hasShip()) {
			graphics.text(font, line("fuel", status.fuel(), Launches.FUEL), x, y, status.fuel() >= Launches.FUEL ? GOOD : BAD, false);
		}
	}
}
