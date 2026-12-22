package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.platform.PlatformServices;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.system.MemoryStack;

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
import java.util.concurrent.CompletableFuture;

import static org.lwjgl.sdl.SDLDialog.*;
import static org.lwjgl.sdl.SDLProperties.*;
import static org.lwjgl.system.MemoryUtil.memGetAddress;
import static org.lwjgl.system.MemoryUtil.memUTF8;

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

	// One callback for the lifetime of the client. SDL may invoke it on a native worker.
	// Copy the path before returning because SDL owns the array and its UTF-8 strings.
	private static volatile CompletableFuture<String> pending;
	private static final SDL_DialogFileCallback CALLBACK = SDL_DialogFileCallback.create((data, files, index) -> {
		var selection = pending;
		if (selection == null) return;
		try {
			if (files == 0) selection.completeExceptionally(new IOException(SDLError.SDL_GetError()));
			else {
				long first = memGetAddress(files);
				selection.complete(first == 0 ? null : memUTF8(first));
			}
		} catch (RuntimeException | LinkageError failure) {
			selection.completeExceptionally(failure);
		}
	});

	// The file worker holds the filter storage until completion. Only opening the native
	// picker runs on Minecraft's main thread, which must stay free to pump SDL events.
	static synchronized Path choose(boolean save, String title, String filter) throws IOException {
		Path folder = lastDirectory;
		if (folder == null || !Files.isDirectory(folder)) {
			try { folder = Files.createDirectories(directory()).toAbsolutePath(); }
			catch (IOException | SecurityException inaccessible) { folder = Path.of(System.getProperty("user.home")); }
		}
		var client = Minecraft.getInstance();
		if (client.isSameThread()) throw new IOException("File selection requires a worker");
		var selection = new CompletableFuture<String>();
		String initial = save ? folder.resolve(suggestedName()).toString() : folder + File.separator;
		try (var stack = MemoryStack.stackPush()) {
			var json = SDL_DialogFileFilter.calloc(stack).set(stack.UTF8(filter), stack.UTF8("json"));
			pending = selection;
			client.submit(() -> {
				int properties = SDL_CreateProperties();
				if (properties == 0) throw new IllegalStateException(SDLError.SDL_GetError());
				try {
					SDL_SetPointerProperty(properties, SDL_PROP_FILE_DIALOG_WINDOW_POINTER, client.getWindow().handle());
					SDL_SetPointerProperty(properties, SDL_PROP_FILE_DIALOG_FILTERS_POINTER, json.address());
					SDL_SetNumberProperty(properties, SDL_PROP_FILE_DIALOG_NFILTERS_NUMBER, 1);
					SDL_SetStringProperty(properties, SDL_PROP_FILE_DIALOG_TITLE_STRING, title);
					SDL_SetStringProperty(properties, SDL_PROP_FILE_DIALOG_LOCATION_STRING, initial);
					SDL_ShowFileDialogWithProperties(save ? SDL_FILEDIALOG_SAVEFILE : SDL_FILEDIALOG_OPENFILE, CALLBACK, 0, properties);
				} finally {
					SDL_DestroyProperties(properties);
				}
			}).join();
			String selected = selection.join();
			if (selected == null || selected.isBlank()) return null;
			Path path = Path.of(selected).toAbsolutePath().normalize();
			lastDirectory = path.getParent();
			return path;
		} finally {
			pending = null;
		}
	}
}
