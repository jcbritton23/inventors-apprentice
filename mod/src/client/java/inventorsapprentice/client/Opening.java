package inventorsapprentice.client;

import inventorsapprentice.InventorsApprentice;
import java.time.LocalDate;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The picture that greets everyone when the game opens. Any key moves on. */
public class Opening extends Screen {
	private static final Identifier ART = InventorsApprentice.id("textures/gui/opening.png");
	private static final int ART_WIDE = 1280, ART_TALL = 720;
	private static boolean shown;
	private final Screen next;
	private final boolean christmas;
	private Button update;

	public Opening(Screen next, boolean christmas) {
		super(line("title"));
		this.next = next;
		this.christmas = christmas;
	}

	private static Component line(String key) {
		return Component.translatable("opening.inventors_apprentice." + key);
	}

	static void register() {
		// The automatic checks need to start at the title screen.
		if (FabricLoader.getInstance().isModLoaded("inventors_apprentice_test")) return;
		Updater.start();
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (shown || !(screen instanceof TitleScreen)) return;
			shown = true;
			int month = LocalDate.now().getMonthValue();
			// The greeting is there the first time, whenever that is, and through the holidays.
			boolean first = Tips.first("gift");
			client.execute(() -> {
				client.gui.setScreen(new Opening(screen, first || month == 12 || month == 1));
				org.slf4j.LoggerFactory.getLogger("Inventor's Apprentice").info("Opening picture shown");
			});
		});
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(line("go"), b -> onClose()).bounds(width / 2 - 50, height - 30, 100, 20).build());
		update = addRenderableWidget(Button.builder(Component.empty(), b -> Updater.install()).bounds(width / 2 - 105, height - 54, 210, 20).build());
		tick();
	}

	/** The update button appears if there is a new version, and says how it's going. */
	@Override
	public void tick() {
		Updater.State state = Updater.state();
		update.setVisible(state != Updater.State.NOTHING);
		update.active = state == Updater.State.FOUND || state == Updater.State.FAILED;
		update.setMessage(Component.translatable("opening.inventors_apprentice.update." + state.name().toLowerCase(java.util.Locale.ROOT), Updater.version()));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		onClose();
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(next);
	}

	/** Fills the window, trimming whichever way the picture is too big. */
	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		float scale = Math.max((float) width / ART_WIDE, (float) height / ART_TALL);
		int wide = Math.round(ART_WIDE * scale), tall = Math.round(ART_TALL * scale);
		graphics.blit(GuiPipeline.TEXTURED, ART, (width - wide) / 2, height - tall, 0, 0, wide, tall, wide, tall, -1);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int bottom = big(graphics, title, height / 16, 0.72F, 0xFFFFD84A);
		if (christmas) big(graphics, line("christmas"), bottom + height / 40, 0.34F, 0xFFFFFFFF);
	}

	/** Centered text as wide as this share of the window. Returns where it ends. */
	private int big(GuiGraphicsExtractor graphics, Component text, int y, float share, int color) {
		float scale = Math.min(width * share / font.width(text), height / 8F / font.lineHeight);
		graphics.pose().pushMatrix();
		graphics.pose().translate(width / 2F, y);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, -font.width(text) / 2, 0, color, true);
		graphics.pose().popMatrix();
		return y + Math.round(font.lineHeight * scale);
	}
}
