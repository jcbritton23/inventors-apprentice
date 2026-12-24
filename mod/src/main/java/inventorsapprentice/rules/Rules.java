package inventorsapprentice.rules;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything in rules.json. Numbers live there, never in code. */
public record Rules(int version, int step, int minPoints, int maxPoints, int maxTraits, int powerCap, int meltdownAbove, int maxAmount,
		int[] levels, Map<String, int[]> weights, int perRawItem, int perInvention, int quirkOneIn, List<String> quirks,
		List<String> traitOrder, Map<String, Map<String, Integer>> ingredients, List<Reaction> reactions,
		int leadMin, int withMin, int gapMin, int bothMin, int gapMax, Map<String, Integer> colors,
		Map<String, String> alsoAccept, Map<String, Map<String, Integer>> rocket,
		List<Reaction> moonReactions, List<String> moonTraits, Map<String, Map<String, Integer>> surroundings) {
	public record Reaction(String result, String lead, String with, boolean lean) {
	}

	private static final Rules INSTANCE = load();

	public static Rules get() {
		return INSTANCE;
	}

	public int level(int points) {
		int level = 0;
		for (int i = 0; i < levels.length; i++) if (points >= levels[i]) level = i + 1;
		return level;
	}

	private static Rules load() {
		try (InputStream in = Rules.class.getResourceAsStream("/inventors_apprentice/rules.json")) {
			if (in == null) throw new IllegalStateException("rules.json is missing from the mod");
			JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			Map<String, int[]> weights = new LinkedHashMap<>();
			json.getAsJsonObject("weightsPercent").entrySet().forEach(e -> weights.put(e.getKey(),
					new int[] {e.getValue().getAsJsonArray().get(0).getAsInt(), e.getValue().getAsJsonArray().get(1).getAsInt()}));
			Map<String, Map<String, Integer>> ingredients = new LinkedHashMap<>();
			json.getAsJsonObject("ingredients").entrySet().forEach(e -> {
				Map<String, Integer> traits = new LinkedHashMap<>();
				e.getValue().getAsJsonObject().getAsJsonObject("traits").entrySet().forEach(t -> traits.put(t.getKey(), t.getValue().getAsInt()));
				ingredients.put(e.getKey(), Map.copyOf(traits));
			});
			Map<String, Integer> colors = new LinkedHashMap<>();
			json.getAsJsonObject("traitColors").entrySet().forEach(e -> colors.put(e.getKey(), Integer.parseInt(e.getValue().getAsString(), 16)));
			Map<String, String> alsoAccept = new LinkedHashMap<>();
			json.getAsJsonObject("alsoAccept").entrySet().forEach(e -> alsoAccept.put(e.getKey(), e.getValue().getAsString()));
			Map<String, Map<String, Integer>> rocket = new LinkedHashMap<>();
			json.getAsJsonObject("rocket").entrySet().forEach(e -> {
				Map<String, Integer> needs = new LinkedHashMap<>();
				e.getValue().getAsJsonObject().entrySet().forEach(n -> needs.put(n.getKey(), n.getValue().getAsInt()));
				rocket.put(e.getKey(), needs);
			});
			Map<String, Map<String, Integer>> surroundings = new java.util.HashMap<>();
			json.getAsJsonObject("surroundings").entrySet().forEach(e -> {
				Map<String, Integer> traits = new java.util.HashMap<>();
				e.getValue().getAsJsonObject().entrySet().forEach(t -> traits.put(t.getKey(), t.getValue().getAsInt()));
				surroundings.put(e.getKey(), Map.copyOf(traits));
			});
			List<Reaction> reactions = reactions(json, "reactions");
			List<String> order = new ArrayList<>(strings(json.getAsJsonObject("traits"), "base"));
			order.addAll(strings(json.getAsJsonObject("traits"), "secret"));
			List<String> moonTraits = new ArrayList<>(strings(json.getAsJsonObject("traits"), "moon"));
			moonTraits.addAll(strings(json.getAsJsonObject("traits"), "moonSecret"));
			order.addAll(moonTraits);
			JsonObject levels = json.getAsJsonObject("levels");
			JsonObject lean = json.getAsJsonObject("reactionKinds").getAsJsonObject("lean");
			JsonObject balanced = json.getAsJsonObject("reactionKinds").getAsJsonObject("balanced");
			return new Rules(num(json, "rulesVersion"), num(json, "step"), num(json, "minPoints"), num(json, "maxPoints"), num(json, "maxTraits"),
					num(json, "powerCap"), num(json, "meltdownAbove"), num(json, "maxAmount"),
					new int[] {num(levels, "1"), num(levels, "2"), num(levels, "3")}, weights,
					num(json.getAsJsonObject("batch"), "perRawItem"), num(json.getAsJsonObject("batch"), "perInvention"),
					num(json, "quirkOneIn"), strings(json, "quirks"), List.copyOf(order), ingredients, List.copyOf(reactions),
					num(lean, "leadMin"), num(lean, "withMin"), num(lean, "gapMin"), num(balanced, "bothMin"), num(balanced, "gapMax"), Map.copyOf(colors), Map.copyOf(alsoAccept), rocket, reactions(json, "moonReactions"), List.copyOf(moonTraits), surroundings);
		} catch (IOException e) {
			throw new IllegalStateException("Could not read rules.json", e);
		}
	}

	private static List<Reaction> reactions(JsonObject json, String table) {
		List<Reaction> list = new ArrayList<>();
		for (JsonElement e : json.getAsJsonArray(table)) {
			JsonObject r = e.getAsJsonObject();
			list.add(new Reaction(r.get("result").getAsString(), r.get("lead").getAsString(), r.get("with").getAsString(), r.get("kind").getAsString().equals("lean")));
		}
		return list;
	}

	private static int num(JsonObject json, String name) {
		return json.get(name).getAsInt();
	}

	private static List<String> strings(JsonObject json, String name) {
		List<String> list = new ArrayList<>();
		json.getAsJsonArray(name).forEach(e -> list.add(e.getAsString()));
		return List.copyOf(list);
	}
}
