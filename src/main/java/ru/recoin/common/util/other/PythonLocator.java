package ru.recoin.common.util.other;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class PythonLocator {
    private PythonLocator() {
    }

    public static String find() {
        String path = System.getenv("PATH");
        if (path != null) {
            for (String entry : path.split(";|:(?![\\\\/])")) {
                if (entry.isBlank() || entry.toLowerCase(Locale.ROOT).contains("windowsapps")) continue;
                try {
                    Path candidate = Path.of(entry.trim()).resolve("python.exe");
                    if (Files.isRegularFile(candidate)) return candidate.toString();
                } catch (Exception ignored) {
                }
            }
        }
        List<Path> roots = new ArrayList<>();
        String local = System.getenv("LOCALAPPDATA");
        if (local != null) roots.add(Path.of(local, "Programs", "Python"));
        roots.add(Path.of("C:", "Program Files"));
        roots.add(Path.of("C:", "Program Files", "Python"));
        for (Path root : roots) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> stream = Files.list(root)) {
                Path found = stream
                        .filter(dir -> dir.getFileName().toString().toLowerCase(Locale.ROOT).startsWith("python3"))
                        .map(dir -> dir.resolve("python.exe"))
                        .filter(Files::isRegularFile)
                        .max(Comparator.comparing(exe -> exe.getParent().getFileName().toString()))
                        .orElse(null);
                if (found != null) return found.toString();
            } catch (Exception ignored) {
            }
        }
        return "python";
    }
}
