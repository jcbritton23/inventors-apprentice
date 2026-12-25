package inventorsapprentice.test;

import com.mojang.blaze3d.platform.InputConstants;
import inventorsapprentice.client.Opening;
import inventorsapprentice.client.Updater;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;

/** The opening screen: how it looks at a few sizes, and that any key leads to the title screen. */
public class OpeningPicture implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		context.waitForScreen(TitleScreen.class);
		context.setScreen(() -> new Opening(new TitleScreen(), true));
		context.waitTicks(10);
		context.takeScreenshot("opening");
		for (Updater.State state : Updater.State.values()) {
			Updater.show(state, new inventorsapprentice.update.Updates.Release("9.9.9", "", ""));
			context.waitTicks(3);
			if (state != Updater.State.NOTHING) context.takeScreenshot("opening_update_" + state.name().toLowerCase(java.util.Locale.ROOT));
		}
		Updater.show(Updater.State.NOTHING, null);
		context.waitTicks(3);
		context.getInput().resizeWindow(1920, 1080);
		context.waitTicks(10);
		context.runOnClient(client -> client.gui.screen().children().forEach(c -> ((net.minecraft.client.gui.components.AbstractWidget) c).setVisible(false)));
		context.waitTicks(3);
		context.takeScreenshot("card");
		context.getInput().resizeWindow(854, 480);
		context.waitTicks(5);
		context.getInput().pressKey(InputConstants.KEY_SPACE);
		context.waitForScreen(TitleScreen.class);
	}
}
