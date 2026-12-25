package inventorsapprentice.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

/**
 * Finds a newer release of this mod and saves it beside the current one. Fabric always runs the newest copy in the folder,
 * so nothing has to be replaced while the game is open. It only ever looks at this mod's own releases, and sends nothing about the player.
 */
public final class Updates {
	public static final String LATEST = "https://api.github.com/repos/jcbritton23/inventors-apprentice/releases/latest";
	public static final String FILES = "https://github.com/jcbritton23/inventors-apprentice/releases/download/";
	private static final Pattern JAR = Pattern.compile("inventors-apprentice-(\\d+\\.\\d+\\.\\d+)\\.jar");
	private static final long BIGGEST = 50_000_000;

	/** A release: its version, where the file is, and the fingerprint it must have. */
	public record Release(String version, String url, String sha256) {
	}

	/** The new version needs something this computer doesn't have, such as a newer Minecraft. */
	public static final class NeedsMore extends IOException {
		NeedsMore(String what) {
			super(what);
		}
	}

	private Updates() {
	}

	static boolean newer(String version, String than) {
		try {
			return Version.parse(version).compareTo(Version.parse(than)) > 0;
		} catch (VersionParsingException e) {
			return false;
		}
	}

	private static HttpResponse<byte[]> get(String url, int seconds) throws IOException, InterruptedException {
		try (HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(5)).build()) {
			HttpResponse<byte[]> answer = client.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "inventors-apprentice-mod").timeout(Duration.ofSeconds(seconds)).build(),
					HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), BIGGEST));
			if (answer.statusCode() != 200) throw new IOException("Got " + answer.statusCode() + " from " + url);
			return answer;
		}
	}

	/** The latest release if it is newer than this one, otherwise null. */
	public static Release check(String latest, String files, String current) throws IOException, InterruptedException {
		JsonObject release = JsonParser.parseString(new String(get(latest, 10).body(), StandardCharsets.UTF_8)).getAsJsonObject();
		for (JsonElement e : release.getAsJsonArray("assets")) {
			JsonObject asset = e.getAsJsonObject();
			Matcher name = JAR.matcher(asset.get("name").getAsString());
			if (!name.matches() || !newer(name.group(1), current)) continue;
			String url = asset.get("browser_download_url").getAsString(), digest = asset.has("digest") && !asset.get("digest").isJsonNull() ? asset.get("digest").getAsString() : "";
			if (url.startsWith(files) && digest.matches("sha256:[0-9a-f]{64}")) return new Release(name.group(1), url, digest.substring(7));
		}
		return null;
	}

	/** Downloads it, checks it, and only then puts it in the mods folder. */
	public static Path install(Release release, Path mods) throws Exception {
		byte[] body = get(release.url(), 180).body();
		if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body)).equals(release.sha256())) throw new IOException("The download was damaged");
		Path part = Files.createTempFile(mods, "inventors-apprentice-", ".part");
		try {
			Files.write(part, body);
			try (ZipFile zip = new ZipFile(part.toFile())) {
				ZipEntry about = zip.getEntry("fabric.mod.json");
				if (about == null) throw new IOException("Not a mod");
				JsonObject mod;
				try (InputStreamReader in = new InputStreamReader(zip.getInputStream(about), StandardCharsets.UTF_8)) {
					mod = JsonParser.parseReader(in).getAsJsonObject();
				}
				if (!mod.get("id").getAsString().equals("inventors_apprentice") || !mod.get("version").getAsString().equals(release.version())) throw new IOException("Not the right mod");
				if (mod.has("depends")) for (Map.Entry<String, JsonElement> need : mod.getAsJsonObject("depends").entrySet()) if (!has(need.getKey(), need.getValue())) throw new NeedsMore(need.getKey() + " " + need.getValue());
			}
			return Files.move(part, mods.resolve("inventors-apprentice-" + release.version() + ".jar"), StandardCopyOption.REPLACE_EXISTING);
		} finally {
			Files.deleteIfExists(part);
		}
	}

	private static boolean has(String id, JsonElement wanted) throws VersionParsingException {
		ModContainer mod = FabricLoader.getInstance().getModContainer(id).orElse(null);
		if (mod == null) return false;
		List<JsonElement> any = wanted.isJsonArray() ? wanted.getAsJsonArray().asList() : List.of(wanted);
		for (JsonElement one : any) if (VersionPredicate.parse(one.getAsString()).test(mod.getMetadata().getVersion())) return true;
		return false;
	}

	/** Clears out older copies left from past updates. If Windows is still holding one, it can wait. */
	public static void tidy(Path mods, String current) {
		try (Stream<Path> files = Files.list(mods)) {
			for (Path file : files.toList()) {
				Matcher name = JAR.matcher(file.getFileName().toString());
				if (!name.matches() || !newer(current, name.group(1))) continue;
				try {
					Files.delete(file);
				} catch (IOException e) {
					// Harmless: Fabric ignores the older copy.
				}
			}
		} catch (IOException e) {
			// Nothing to tidy.
		}
	}
}
