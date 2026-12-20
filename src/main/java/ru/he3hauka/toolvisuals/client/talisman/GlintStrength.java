package ru.he3hauka.toolvisuals.client.talisman;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import ru.he3hauka.toolvisuals.storage.AtomicFiles;

public final class GlintStrength {
    private static volatile double strength = 2;
    private static Path file;

    private GlintStrength() {}

    public static double value() { return strength; }

    static void load(Path folder) {
        file = folder.resolve("strength.txt");
        strength = 2;
        try {
            if (Files.isRegularFile(file) && Files.size(file) < 32) {
                double number = Double.parseDouble(Files.readString(file).strip());
                if (number >= 1.5 && number <= 3) strength = number;
            }
        } catch (IOException | NumberFormatException | SecurityException ignored) {

        }
    }

    public static boolean save(double number) {
        if (!(number >= 1.5 && number <= 3) || file == null) return false;
        try {
            AtomicFiles.write(file, Double.toString(number).getBytes(StandardCharsets.US_ASCII));
            strength = number;
            return true;
        } catch (IOException | SecurityException e) {
            return false;
        }
    }
}
