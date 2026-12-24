package inventorsapprentice.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The mixing rules. Whole numbers only and no randomness, so every computer agrees. Must match check_rules.py. */
public final class Mixer {
	/** profile is null when the mix melts down. bonus is the random extra power, or empty. */
	public record Result(Profile profile, String bonus, int power) {
		public boolean meltdown() {
			return profile == null;
		}
	}

	private Mixer() {
	}

	public static Result mix(Profile a, int amountA, Profile b, int amountB) {
		return mix(a, amountA, b, amountB, false);
	}

	/** The Moon Lab rolls more often, and gives moon powers. */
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
		if (total > rules.meltdownAbove() * 100) return new Result(null, "", power);

		Map<String, Integer> points = new LinkedHashMap<>();
		raw.forEach((trait, hundredths) -> {
			int value = Math.min(rules.maxPoints(), snap(rules, hundredths));
			if (value >= rules.minPoints()) points.put(trait, value);
		});

		List<String> order = rules.traitOrder();
		List<String> kept = new ArrayList<>(points.keySet());
		kept.sort(Comparator.comparingInt((String t) -> -points.get(t)).thenComparingInt(order::indexOf));
		while (kept.size() > rules.maxTraits()) points.remove(kept.removeLast());
		String bonus = bonus(rules, a, amountA, b, amountB, moonLab, kept);
		if (!bonus.isEmpty()) {
			if (kept.size() == rules.maxTraits()) points.remove(kept.removeLast());
			points.put(bonus, rules.bonusPoints());
		}
		while (points.values().stream().mapToInt(Integer::intValue).sum() > rules.powerCap()) {
			String top = null;
			for (String trait : order) if (points.containsKey(trait) && (top == null || points.get(trait) > points.get(top))) top = trait;
			int left = points.get(top) - rules.step();
			if (left < rules.minPoints()) points.remove(top);
			else points.put(top, left);
		}
		return new Result(new Profile(points), bonus, power);
	}

	/** The random part: some mixes come out with a power nobody asked for. The same mix always rolls the same. */
	private static String bonus(Rules rules, Profile a, int amountA, Profile b, int amountB, boolean moonLab, List<String> has) {
		if (a.equals(b)) return "";
		int shared = java.math.BigInteger.valueOf(amountA).gcd(java.math.BigInteger.valueOf(amountB)).intValue();
		String one = a.key() + "*" + amountA / shared, two = b.key() + "*" + amountB / shared;
		String text = rules.bonusSalt() + (moonLab ? "moon!" : "") + (one.compareTo(two) <= 0 ? one + "+" + two : two + "+" + one);
		long hash = 0xcbf29ce484222325L;
		for (int i = 0; i < text.length(); i++) hash = (hash ^ text.charAt(i)) * 0x100000001b3L;
		int oneIn = moonLab ? rules.moonBonusOneIn() : rules.bonusOneIn();
		if (Long.remainderUnsigned(hash, oneIn) != 0) return "";
		List<String> fresh = (moonLab ? rules.moonTraits() : rules.bonusTraits()).stream().filter(t -> !has.contains(t)).toList();
		return fresh.isEmpty() ? "" : fresh.get((int) Long.remainderUnsigned(Long.divideUnsigned(hash, oneIn), fresh.size()));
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
