package inventorsapprentice.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The mixing rules. Whole numbers only and no randomness, so every computer agrees. Must match check_rules.py. */
public final class Mixer {
	/** profile is null when the mix melts down. reaction is empty when nothing secret happened. */
	public record Result(Profile profile, String reaction, boolean almost, int power) {
		public boolean meltdown() {
			return profile == null;
		}
	}

	private Mixer() {
	}

	public static Result mix(Profile a, int amountA, Profile b, int amountB) {
		return mix(a, amountA, b, amountB, false);
	}

	/** The Moon Lab uses the same rules with its own table of secret reactions. */
	public static Result mix(Profile a, int amountA, Profile b, int amountB, boolean moonLab) {
		Rules rules = Rules.get();
		if (amountA < 1 || amountB < 1 || amountA > rules.maxAmount() || amountB > rules.maxAmount()) {
			throw new IllegalArgumentException("Amounts must be 1 to " + rules.maxAmount());
		}
		int[] weight = a.equals(b) ? weights(rules, 1, 1) : weights(rules, amountA, amountB);
		Map<String, Integer> raw = new LinkedHashMap<>();
		int total = 0;
		for (String trait : rules.traitOrder()) {
			int hundredths = a.points(trait) * weight[0] + b.points(trait) * weight[1];
			if (hundredths > 0) raw.put(trait, hundredths);
			total += hundredths;
		}
		int power = (total + 99) / 100;
		if (total > rules.meltdownAbove() * 100) return new Result(null, "", false, power);

		Map<String, Integer> points = new LinkedHashMap<>();
		raw.forEach((trait, hundredths) -> {
			int value = Math.min(rules.maxPoints(), snap(rules, hundredths));
			if (value >= rules.minPoints()) points.put(trait, value);
		});

		Rules.Reaction best = null;
		int bestSum = 0;
		boolean almost = false;
		for (Rules.Reaction reaction : moonLab ? rules.moonReactions() : rules.reactions()) {
			int lead = points.getOrDefault(reaction.lead(), 0);
			int with = points.getOrDefault(reaction.with(), 0);
			if (lead == 0 || with == 0) continue;
			boolean fits = reaction.lean()
					? lead >= rules.leadMin() && with >= rules.withMin() && lead - with >= rules.gapMin()
					: Math.min(lead, with) >= rules.bothMin() && Math.abs(lead - with) <= rules.gapMax();
			if (!fits) {
				almost = true;
			} else if (lead + with > bestSum) {
				best = reaction;
				bestSum = lead + with;
			}
		}
		if (best != null) {
			int lead = points.remove(best.lead());
			int with = points.remove(best.with());
			int made = snap(rules, (Math.max(lead, with) * 2 + Math.min(lead, with)) * 50);
			points.put(best.result(), Math.min(rules.maxPoints(), Math.max(points.getOrDefault(best.result(), 0), made)));
			almost = false;
		}

		List<String> order = rules.traitOrder();
		List<String> kept = new ArrayList<>(points.keySet());
		kept.sort(Comparator.comparingInt((String t) -> -points.get(t)).thenComparingInt(order::indexOf));
		while (kept.size() > rules.maxTraits()) points.remove(kept.removeLast());
		while (points.values().stream().mapToInt(Integer::intValue).sum() > rules.powerCap()) {
			String top = null;
			for (String trait : order) if (points.containsKey(trait) && (top == null || points.get(trait) > points.get(top))) top = trait;
			int left = points.get(top) - rules.step();
			if (left < rules.minPoints()) points.remove(top);
			else points.put(top, left);
		}
		return new Result(new Profile(points), best == null ? "" : best.result(), almost, power);
	}

	/**
	 * After a near miss: which side needs more for a secret reaction. -1 is the first, 1 is the second, 0 means no amounts of these two will do it.
	 * Picks the balance closest to the one he tried.
	 */
	public static int nudge(Profile a, int amountA, Profile b, int amountB, boolean moonLab) {
		double tried = Math.log((double) amountA / amountB), closest = Double.MAX_VALUE;
		int side = 0;
		for (int x = 1; x <= Rules.get().maxAmount(); x++) {
			for (int y = 1; y <= Rules.get().maxAmount(); y++) {
				double change = Math.log((double) x / y) - tried;
				if (Math.abs(change) >= closest || mix(a, x, b, y, moonLab).reaction().isEmpty()) continue;
				closest = Math.abs(change);
				side = change > 0 ? -1 : 1;
			}
		}
		return side;
	}

	/** Rounds hundredths of a point to the nearest step, halves going up. */
	private static int snap(Rules rules, int hundredths) {
		return (hundredths + rules.step() * 50) / (rules.step() * 100) * rules.step();
	}

	private static int[] weights(Rules rules, int a, int b) {
		int x = a, y = b;
		while (y != 0) {
			int rest = x % y;
			x = y;
			y = rest;
		}
		a /= x;
		b /= x;
		int[] found = rules.weights().get(Math.max(a, b) + ":" + Math.min(a, b));
		return a >= b ? found : new int[] {found[1], found[0]};
	}
}
