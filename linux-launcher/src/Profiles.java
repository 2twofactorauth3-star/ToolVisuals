package toolrise.linux;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;
import static java.nio.file.StandardOpenOption.*;

final class Profiles {
    private static final String OWNER = ".toolvisuals-linux";

    static String id(Client client, String profile) throws IOException {
        if (!profile.matches("[a-zA-Z0-9_-]{1,28}")) throw new IOException("Profile: A-Z, a-z, 0-9, _ or - (1–28)");
        return "ToolVisuals-" + client.game() + "-" + profile;
    }

    static Path install(Path instances, Client client, String profile) throws IOException {
        String id = id(client, profile);
        Files.createDirectories(instances);
        Path parent = instances.toRealPath();
        try (var channel = FileChannel.open(parent.resolve(".toolvisuals.lock"), CREATE, WRITE, NOFOLLOW_LINKS);
             var lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Another installation is running");
            Path target = parent.resolve(id);
            if (Files.exists(target, NOFOLLOW_LINKS)) update(target, client, id);
            else create(parent, target, client, id);
            return target;
        } catch (OverlappingFileLockException ex) {
            throw new IOException("Another installation is running", ex);
        }
    }

    private static void create(Path parent, Path target, Client client, String id) throws IOException {
        var work = Files.createTempDirectory(parent, ".toolvisuals-");
        try {
            Path mods = Files.createDirectories(work.resolve("minecraft/mods"));
            client.stage(mods.resolve("ToolVisuals.jar"));
            Files.writeString(work.resolve(OWNER), id, CREATE_NEW);
            Files.writeString(work.resolve("mmc-pack.json"), client.pack(), CREATE_NEW);
            Files.writeString(work.resolve("instance.cfg"), "[General]\nInstanceType=OneSix\nname=" + id + "\n", CREATE_NEW);
            Files.move(work, target, ATOMIC_MOVE);
        } finally {
            if (Files.isDirectory(work, NOFOLLOW_LINKS)) {
                for (String file : new String[]{"minecraft/mods/ToolVisuals.jar", "minecraft/mods", "minecraft",
                        OWNER, "mmc-pack.json", "instance.cfg", ""}) Files.deleteIfExists(work.resolve(file));
            }
        }
    }

    private static void update(Path instance, Client client, String id) throws IOException {
        Path owner = instance.resolve(OWNER);
        Path game = instance.resolve("minecraft");
        if (Files.notExists(game, NOFOLLOW_LINKS)) game = instance.resolve(".minecraft");
        Path mods = game.resolve("mods");
        Path jar = mods.resolve("ToolVisuals.jar");
        if (!Files.isDirectory(instance, NOFOLLOW_LINKS) || !Files.isRegularFile(owner, NOFOLLOW_LINKS)
                || Files.size(owner) > 160 || !Files.readString(owner).equals(id)
                || !Files.isRegularFile(instance.resolve("instance.cfg"), NOFOLLOW_LINKS)
                || !Files.isRegularFile(instance.resolve("mmc-pack.json"), NOFOLLOW_LINKS)
                || !Files.isDirectory(game, NOFOLLOW_LINKS) || !Files.isDirectory(mods, NOFOLLOW_LINKS)
                || !Files.isRegularFile(jar, NOFOLLOW_LINKS))
            throw new IOException("Choose a different profile. Existing files are not managed by ToolLauncher.");
        if (client.installed(jar)) return;
        var staged = Files.createTempFile(mods, ".toolvisuals-", ".part");
        try {
            client.stage(staged);
            Files.move(staged, jar, REPLACE_EXISTING, ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(staged);
        }
    }
}
