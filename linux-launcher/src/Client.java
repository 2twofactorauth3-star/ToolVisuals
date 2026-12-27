package toolrise.linux;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

record Client(String game, String java, String loader, String version, long size, String hash) {
    static List<Client> read() throws IOException {
        var result = new ArrayList<Client>();
        try (var input = resource("clients.tsv")) {
            for (var line : new String(input.readAllBytes(), "UTF-8").lines().toList()) {
                var fields = line.split("\t");
                if (fields.length != 6 || !fields[0].matches("[0-9.]+") || !fields[2].matches("[0-9.]+"))
                    throw new IOException("Invalid build metadata");
                result.add(new Client(fields[0], fields[1], fields[2], fields[3], Long.parseLong(fields[4]), fields[5]));
            }
        }
        if (result.isEmpty()) throw new IOException("Missing clients");
        return List.copyOf(result);
    }

    static InputStream resource(String name) throws IOException {
        var input = Client.class.getResourceAsStream("/bundle/" + name);
        if (input == null) throw new IOException("Missing resource " + name);
        return input;
    }

    private boolean matches(InputStream source, OutputStream output) throws IOException {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var input = new DigestInputStream(source, digest);
            return input.transferTo(output) == size && HexFormat.of().formatHex(digest.digest()).equals(hash);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    boolean installed(Path path) throws IOException {
        if (Files.size(path) != size) return false;
        try (var input = Files.newInputStream(path)) {
            return matches(input, OutputStream.nullOutputStream());
        }
    }

    void stage(Path path) throws IOException {
        try (var input = resource(game + ".jar"); var output = Files.newOutputStream(path)) {
            if (!matches(input, output)) throw new IOException("ToolVisuals SHA-256 mismatch");
        }
    }

    String pack() {
        return """
            {
              "formatVersion": 1,
              "components": [
                {"important": true, "uid": "net.minecraft", "version": "%s"},
                {"uid": "net.fabricmc.fabric-loader", "version": "%s"}
              ]
            }
            """.formatted(game, loader);
    }
}
