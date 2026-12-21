package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.platform.PlatformServices;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.Platform;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static org.lwjgl.system.MemoryUtil.memAddress;

/** Only a client action can read or create a preset. The server never supplies a file path. */
final class TunerPresets {
	private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss-SSS", Locale.ROOT);
	private static Path lastDirectory;
	private TunerPresets() {}

	@FunctionalInterface
	interface Picker {
		Path choose(boolean save, String title, String filter) throws IOException;
	}

	private static Path directory() { return PlatformServices.configDirectory().resolve("echo_warrior-presets"); }
	private static boolean isJson(Path path) {
		return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")
				&& Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS);
	}

	static List<Path> files() throws IOException {
		if (Files.notExists(directory())) return List.of();
		try (var paths = Files.list(directory())) {
			return paths.filter(TunerPresets::isJson).sorted(Comparator.reverseOrder()).toList();
		}
	}

	private static String suggestedName() {
		return "echo-" + TIMESTAMP.format(LocalDateTime.now()) + ".json";
	}

	static Path fallbackExport() throws IOException {
		return Files.createDirectories(directory()).resolve(suggestedName());
	}

	// TinyFD uses shared native buffers. Keep the entire picker on one worker, away from the render thread.
	// Null means cancel. Failure to open a graphical dialog uses the old in-game presets folder instead.
	static synchronized Path choose(boolean save, String title, String filter) throws IOException {
		Path folder = lastDirectory;
		if (folder == null || !Files.isDirectory(folder)) {
			try { folder = Files.createDirectories(directory()).toAbsolutePath(); }
			catch (IOException | SecurityException inaccessible) { folder = Path.of(System.getProperty("user.home")); }
		}
		try (var stack = MemoryStack.stackPush()) {
			// The query returns a sentinel pointer, not a string. Never decode it via the String overload.
			if (TinyFileDialogs.ntinyfd_openFileDialog(memAddress(stack.UTF8("tinyfd_query")), 0, 0, 0, 0, 0) == 0)
				throw new IOException("No graphical file dialog available");
			var patterns = stack.pointers(stack.UTF8("*.json"));
			boolean win = Platform.get() == Platform.WINDOWS;
			int previous = win ? TinyFileDialogs.tinyfd_getGlobalInt(TinyFileDialogs.tinyfd_winUtf8) : 1;
			if (previous == 0) TinyFileDialogs.tinyfd_setGlobalInt(TinyFileDialogs.tinyfd_winUtf8, 1);
			String selected;
			try {
				selected = save
						? TinyFileDialogs.tinyfd_saveFileDialog(title, folder.resolve(suggestedName()).toString(), patterns, filter)
						: TinyFileDialogs.tinyfd_openFileDialog(title, folder + File.separator, patterns, filter, false);
			} finally {
				if (previous == 0) TinyFileDialogs.tinyfd_setGlobalInt(TinyFileDialogs.tinyfd_winUtf8, 0);
			}
			if (selected == null || selected.isBlank()) return null;
			Path path = Path.of(selected).toAbsolutePath().normalize();
			lastDirectory = path.getParent();
			return path;
		}
	}
}
