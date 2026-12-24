package inventorsapprentice.journal;

import inventorsapprentice.rules.Profile;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** What this copy of the game knows about inventions right now, used for names and colors. The world's Journal is the real record. */
public final class Known {
	private static final Map<String, Entry> ENTRIES = new ConcurrentSkipListMap<>();
	private static final List<String> ORDER = new CopyOnWriteArrayList<>();

	private static volatile Story story = Story.START;

	private Known() {
	}

	public static void clear() {
		ENTRIES.clear();
		ORDER.clear();
		story = Story.START;
	}

	public static Story story() {
		return story;
	}

	public static void story(Story now) {
		story = now;
	}

	public static void put(Collection<Entry> entries) {
		for (Entry entry : entries) if (ENTRIES.put(entry.key(), entry) == null) ORDER.add(entry.key());
	}

	public static Entry get(Profile profile) {
		return profile == null ? null : ENTRIES.get(profile.key());
	}

	/** True once this item is in any recipe he has made. */
	public static boolean tried(String item) {
		return ENTRIES.values().stream().flatMap(e -> e.recipes().stream()).anyMatch(r -> r.contains("*" + item + "+") || r.endsWith("*" + item));
	}

	/** Newest first. */
	public static List<Entry> all() {
		return ORDER.reversed().stream().map(ENTRIES::get).toList();
	}

	public static String name(Profile profile) {
		Entry entry = get(profile);
		return entry == null ? "" : entry.name();
	}

	public static int color(Profile profile) {
		if (profile == null) return 0xFFFFFF;
		Entry entry = get(profile);
		return entry == null || entry.color() < 0 ? profile.color() : entry.color();
	}
}
