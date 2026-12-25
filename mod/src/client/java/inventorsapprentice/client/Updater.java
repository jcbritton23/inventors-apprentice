package inventorsapprentice.client;

import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.update.Updates;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Looks for a new version once each time the game opens. Nothing is downloaded until someone presses the button. */
public final class Updater {
	public enum State { NOTHING, FOUND, WORKING, READY, NEEDS_MORE, FAILED }
	private static final Logger LOG = LoggerFactory.getLogger("Inventor's Apprentice");
	private static volatile State state = State.NOTHING;
	private static volatile Updates.Release found;
	private static Path mods;

	private Updater() {
	}

	public static State state() {
		return state;
	}

	static String version() {
		return found == null ? "" : found.version();
	}

	/** Also used by the automatic checks, to look at the button. */
	public static void show(State now, Updates.Release release) {
		found = release;
		state = now;
	}

	static void start() {
		ModContainer me = FabricLoader.getInstance().getModContainer(InventorsApprentice.MOD_ID).orElseThrow();
		// Only when running from a real file in a mods folder, not from source.
		if (me.getOrigin().getKind() != ModOrigin.Kind.PATH) return;
		List<Path> from = me.getOrigin().getPaths();
		if (from.size() != 1 || !Files.isRegularFile(from.getFirst())) return;
		mods = from.getFirst().toAbsolutePath().getParent();
		String current = me.getMetadata().getVersion().getFriendlyString();
		run(() -> {
			Updates.tidy(mods, current);
			try {
				Updates.Release release = Updates.check(Updates.LATEST, Updates.FILES, current);
				if (release != null) show(State.FOUND, release);
			} catch (Exception e) {
				LOG.info("Couldn't look for updates: {}", e.toString());
			}
		});
	}

	static void install() {
		if (state != State.FOUND && state != State.FAILED || mods == null) return;
		state = State.WORKING;
		run(() -> {
			try {
				LOG.info("Saved the new version: {}", Updates.install(found, mods));
				state = State.READY;
			} catch (Updates.NeedsMore e) {
				LOG.info("The new version needs {}", e.getMessage());
				state = State.NEEDS_MORE;
			} catch (Exception e) {
				LOG.warn("The update didn't work", e);
				state = State.FAILED;
			}
		});
	}

	private static void run(Runnable work) {
		Thread thread = new Thread(work, "Inventor's Apprentice updates");
		thread.setDaemon(true);
		thread.start();
	}
}
