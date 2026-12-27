package toolrise.linux;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

record Prism(Path root, List<String> command) {
    static final String FLAT = "org.prismlauncher.PrismLauncher";

    static Prism detect(int mode) throws IOException {
        return detect(mode, Path.of(System.getProperty("user.home")), System.getenv());
    }

    static Prism detect(int mode, Path home, Map<String, String> env) throws IOException {
        var data = env.get("XDG_DATA_HOME");
        var root = data == null || !Path.of(data).isAbsolute() ? home.resolve(".local/share") : Path.of(data);
        var nativeRoot = root.resolve("PrismLauncher");
        var flatRoot = home.resolve(".var/app").resolve(FLAT).resolve("data/PrismLauncher");
        var custom = env.get("TOOLLAUNCHER_PRISM_ROOT");
        if (mode == 0 && custom == null && !env.containsKey("TOOLLAUNCHER_PRISM")) {
            boolean configuredFlat = Files.isRegularFile(flatRoot.resolve("prismlauncher.cfg"));
            boolean configuredNative = Files.isRegularFile(nativeRoot.resolve("prismlauncher.cfg"));
            if (!configuredNative && (configuredFlat || Files.isDirectory(flatRoot) && !Files.isDirectory(nativeRoot)))
                mode = 2;
        }
        if (mode == 2) return new Prism(flatRoot, List.of("flatpak", "run", FLAT));
        String binary = env.getOrDefault("TOOLLAUNCHER_PRISM", "prismlauncher");
        if (custom == null) return new Prism(nativeRoot, List.of(binary));
        Path selected = Path.of(custom);
        if (!selected.isAbsolute()) throw new IOException("TOOLLAUNCHER_PRISM_ROOT must be absolute");
        return new Prism(selected, List.of(binary, "--dir", selected.toString()));
    }

    Path instances() throws IOException {
        Path cfg = root.resolve("prismlauncher.cfg");
        if (Files.isRegularFile(cfg)) {
            try (var lines = Files.newBufferedReader(cfg)) {
                boolean general = true;
                Path result = root.resolve("instances");
                for (String line; (line = lines.readLine()) != null;) {
                    line = line.strip();
                    if (line.startsWith("[")) general = line.equals("[General]");
                    int eq = line.indexOf('=');
                    if (!general || eq < 0 || !line.substring(0, eq).strip().equals("InstanceDir")) continue;
                    String value = line.substring(eq + 1).strip();
                    if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\""))
                        value = value.substring(1, value.length() - 1);
                    if (value.startsWith("@@")) value = value.substring(1);
                    else if (value.startsWith("@")) throw new IOException("Unsupported Prism InstanceDir");
                    if (value.contains("\\") || value.contains("\"") || value.indexOf(0) >= 0)
                        throw new IOException("Unsupported Prism InstanceDir");
                    result = root.resolve(value.isEmpty() ? "instances" : value).normalize();
                }
                return result;
            }
        }
        return root.resolve("instances");
    }

    List<String> args(String id) {
        var cmd = new ArrayList<>(command);
        if (id != null) {
            cmd.add("--launch");
            cmd.add(id);
        }
        return cmd;
    }

    void start(String id) throws IOException, InterruptedException {
        var process = new ProcessBuilder(args(id)).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        if (process.waitFor(1200, TimeUnit.MILLISECONDS) && process.exitValue() != 0)
            throw new IOException("Prism Launcher exited with code " + process.exitValue());
    }
}
