package inventorsapprentice.power;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** Runs small things a few ticks from now: echoes, dance steps, the Lab's show. Nothing important is kept here. */
public final class Later {
	private static final class Task {
		int ticks;
		final Runnable action;

		Task(int ticks, Runnable action) {
			this.ticks = ticks;
			this.action = action;
		}
	}

	private static final List<Task> TASKS = new ArrayList<>();

	private Later() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			List<Task> due = new ArrayList<>();
			TASKS.removeIf(task -> --task.ticks <= 0 && due.add(task));
			due.forEach(task -> task.action.run());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TASKS.clear());
	}

	public static void in(int ticks, Runnable action) {
		TASKS.add(new Task(ticks, action));
	}
}
