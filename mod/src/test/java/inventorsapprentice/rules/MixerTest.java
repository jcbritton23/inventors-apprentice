package inventorsapprentice.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class MixerTest {
	@Test
	void matchesTheSimulationOnEveryRecordedMix() throws Exception {
		List<String> lines;
		try (BufferedReader in = new BufferedReader(new InputStreamReader(MixerTest.class.getResourceAsStream("/mix_vectors.txt"), StandardCharsets.UTF_8))) {
			lines = in.lines().toList();
		}
		assertEquals(20000, lines.size());
		for (String line : lines) {
			String[] f = line.split(";", -1);
			Profile a = Profile.parse(f[0]), b = Profile.parse(f[2]);
			int amountA = Integer.parseInt(f[1]), amountB = Integer.parseInt(f[3]);
			Mixer.Result result = Mixer.mix(a, amountA, b, amountB, f[9].equals("1"));
			assertEquals(result, Mixer.mix(b, amountB, a, amountA, f[9].equals("1")), line);
			assertEquals(f[4].equals("MELTDOWN"), result.meltdown(), line);
			if (result.meltdown()) continue;
			assertEquals(f[4], result.profile().key(), line);
			assertEquals(f[5], result.reaction(), line);
			assertEquals(f[6].equals("1"), result.almost(), line);
			assertEquals(Integer.parseInt(f[7]), result.profile().uses(), line);
			assertEquals(f[8], result.profile().quirk(), line);
			assertEquals(result.profile(), Profile.parse(result.profile().key()), line);
		}
	}

	@Test
	void refusesBadAmounts() {
		Profile p = Profile.parse("bouncy=60");
		assertThrows(IllegalArgumentException.class, () -> Mixer.mix(p, 0, p, 1));
		assertThrows(IllegalArgumentException.class, () -> Mixer.mix(p, 1, p, 5));
	}
}
