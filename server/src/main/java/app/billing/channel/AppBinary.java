package app.billing.channel;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** The program the firewall sees when OpenBill accepts Wi-Fi connections. */
final class AppBinary {

    private AppBinary() {
    }

    static String primary() {
        List<String> all = candidates();
        return all.isEmpty() ? "" : all.get(0);
    }

    static List<String> candidates() {
        LinkedHashSet<String> paths = new LinkedHashSet<>();
        ProcessHandle.current().info().command().ifPresent(cmd -> add(paths, cmd));
        String home = System.getProperty("java.home");
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        if (home != null && !home.isBlank()) {
            add(paths, Path.of(home, "bin", windows ? "java.exe" : "java").toString());
            if (windows) {
                add(paths, Path.of(home, "bin", "javaw.exe").toString());
            }
        }
        return new ArrayList<>(paths);
    }

    private static void add(LinkedHashSet<String> paths, String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        try {
            Path p = Path.of(raw);
            if (Files.exists(p)) {
                paths.add(p.toRealPath().toString());
            } else {
                paths.add(p.toAbsolutePath().toString());
            }
        } catch (Exception e) {
            paths.add(raw);
        }
    }
}
