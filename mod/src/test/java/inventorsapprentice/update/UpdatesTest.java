package inventorsapprentice.update;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs updates against a pretend GitHub on this computer. */
class UpdatesTest {
	@TempDir
	Path mods;
	private final Map<String, byte[]> pages = new HashMap<>();
	private HttpServer server;
	private String home;

	@BeforeEach
	void open() throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", x -> {
			byte[] page = pages.get(x.getRequestURI().getPath());
			x.sendResponseHeaders(page == null ? 404 : 200, page == null ? -1 : page.length);
			if (page != null) x.getResponseBody().write(page);
			x.close();
		});
		server.start();
		home = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
	}

	@AfterEach
	void close() {
		server.stop(0);
	}

	private static byte[] jar(String id, String version, String minecraft) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(out)) {
			zip.putNextEntry(new ZipEntry("fabric.mod.json"));
			zip.write(("{\"id\":\"" + id + "\",\"version\":\"" + version + "\",\"depends\":{\"java\":\"" + minecraft + "\"}}").getBytes());
		}
		return out.toByteArray();
	}

	private Updates.Release release(String version, byte[] file, String where) throws Exception {
		String name = "inventors-apprentice-" + version + ".jar", sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file));
		pages.put("/files/" + name, file);
		pages.put("/latest", ("{\"assets\":[{\"name\":\"fabric-api-1.jar\",\"browser_download_url\":\"x\"},{\"name\":\"" + name + "\",\"digest\":\"sha256:" + sha + "\",\"browser_download_url\":\"" + where + name + "\"}]}").getBytes());
		return Updates.check(home + "latest", home + "files/", "0.6.0");
	}

	private long count() throws Exception {
		try (var files = Files.list(mods)) {
			return files.count();
		}
	}

	@Test
	void getsANewVersion() throws Exception {
		Files.writeString(mods.resolve("inventors-apprentice-0.6.0.jar"), "old");
		Files.writeString(mods.resolve("someone-elses-0.1.0.jar"), "not ours");
		byte[] file = jar("inventors_apprentice", "0.10.0", ">=1");
		Path saved = Updates.install(release("0.10.0", file, home + "files/"), mods);
		assertArrayEquals(file, Files.readAllBytes(saved));
		assertEquals(3, count());
		Updates.tidy(mods, "0.10.0");
		assertTrue(Files.exists(saved) && Files.exists(mods.resolve("someone-elses-0.1.0.jar")));
		assertEquals(2, count(), "only the old copy of this mod goes");
	}

	@Test
	void ignoresOldOrStrangeReleases() throws Exception {
		assertNull(release("0.6.0", jar("inventors_apprentice", "0.6.0", ">=1"), home + "files/"));
		assertNull(release("0.5.3", jar("inventors_apprentice", "0.5.3", ">=1"), home + "files/"));
		assertNull(release("0.7.0", jar("inventors_apprentice", "0.7.0", ">=1"), "https://example.com/"), "files from anywhere else are refused");
	}

	@Test
	void refusesBadDownloads() throws Exception {
		Updates.Release good = release("0.7.0", jar("inventors_apprentice", "0.7.0", ">=1"), home + "files/");
		pages.put("/files/inventors-apprentice-0.7.0.jar", jar("inventors_apprentice", "0.7.0", ">=2"));
		assertThrows(Exception.class, () -> Updates.install(good, mods), "changed after it was released");
		Updates.Release other = release("0.7.0", jar("another_mod", "0.7.0", ">=1"), home + "files/");
		assertThrows(Exception.class, () -> Updates.install(other, mods));
		Updates.Release future = release("0.7.0", jar("inventors_apprentice", "0.7.0", ">=999"), home + "files/");
		assertThrows(Updates.NeedsMore.class, () -> Updates.install(future, mods));
		assertEquals(0, count(), "nothing is left behind");
	}
}
