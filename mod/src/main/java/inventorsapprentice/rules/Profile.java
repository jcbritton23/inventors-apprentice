package inventorsapprentice.rules;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** What a material is: its traits and strengths, always in the rules' trait order. Equal profiles are the same material. */
public record Profile(Map<String, Integer> traits) {
	public Profile {
		Map<String, Integer> ordered = new LinkedHashMap<>();
		for (String trait : Rules.get().traitOrder()) {
			Integer points = traits.get(trait);
			if (points != null && points > 0) ordered.put(trait, points);
		}
		traits = Collections.unmodifiableMap(ordered);
	}

	public int points(String trait) {
		return traits.getOrDefault(trait, 0);
	}

	/** 0 means he does not have it; 1 to 3 is what the player sees. */
	public int level(String trait) {
		return Rules.get().level(points(trait));
	}

	public int uses() {
		int tough = points("tough");
		int power = traits.values().stream().mapToInt(Integer::intValue).sum() - tough;
		return Math.max(20, 20 + (Rules.get().powerCap() - power) * 2 + tough * 5);
	}

	/** The silly extra, or an empty string. Depends only on the material itself. */
	public String quirk() {
		long hash = 0xcbf29ce484222325L;
		String text = traits.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("|"));
		for (int i = 0; i < text.length(); i++) hash = (hash ^ text.charAt(i)) * 0x100000001b3L;
		Rules rules = Rules.get();
		if (Long.remainderUnsigned(hash, rules.quirkOneIn()) != 0) return "";
		return rules.quirks().get((int) Long.remainderUnsigned(Long.divideUnsigned(hash, rules.quirkOneIn()), rules.quirks().size()));
	}

	/** Starting color, blended from its traits. He can change it later. */
	public int color() {
		int total = Math.max(1, traits.values().stream().mapToInt(Integer::intValue).sum());
		int red = 0, green = 0, blue = 0;
		for (Map.Entry<String, Integer> e : traits.entrySet()) {
			int color = Rules.get().colors().get(e.getKey());
			red += (color >> 16 & 255) * e.getValue();
			green += (color >> 8 & 255) * e.getValue();
			blue += (color & 255) * e.getValue();
		}
		return red / total << 16 | green / total << 8 | blue / total;
	}

	/** Stable text form, used for saving. */
	public String key() {
		return traits.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(","));
	}

	public static Profile parse(String key) {
		Map<String, Integer> traits = new LinkedHashMap<>();
		for (String part : key.split(",")) {
			int eq = part.indexOf('=');
			if (eq > 0) traits.put(part.substring(0, eq), Integer.parseInt(part.substring(eq + 1)));
		}
		return new Profile(traits);
	}
}
