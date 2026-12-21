package app.billing.channel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Runs a local command with a timeout. Used for read-only firewall checks and the guided fix. */
final class OsCommands {

    record Result(int exitCode, String output, boolean timedOut, boolean missing) {
        boolean ok() {
            return !timedOut && !missing && exitCode == 0;
        }
    }

    private OsCommands() {
    }

    static Result run(Duration timeout, String... command) {
        return run(timeout, List.of(command));
    }

    static Result run(Duration timeout, List<String> command) {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        try {
            Process p = pb.start();
            boolean finished = p.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                p.destroyForcibly();
                p.waitFor(1, TimeUnit.SECONDS);
                return new Result(-1, "", true, false);
            }
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return new Result(p.exitValue(), out, false, false);
        } catch (IOException e) {
            return new Result(-1, e.getMessage() == null ? "" : e.getMessage(), false, true);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(-1, "", true, false);
        }
    }

    static boolean onPath(String name) {
        String path = System.getenv("PATH");
        if (path == null || path.isBlank()) {
            return false;
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String[] dirs = path.split(windows ? ";" : ":");
        for (String dir : dirs) {
            if (dir.isBlank()) {
                continue;
            }
            java.nio.file.Path candidate = java.nio.file.Path.of(dir, name);
            if (java.nio.file.Files.isRegularFile(candidate)) {
                return true;
            }
            if (windows && java.nio.file.Files.isRegularFile(java.nio.file.Path.of(dir, name + ".exe"))) {
                return true;
            }
        }
        return false;
    }
}
