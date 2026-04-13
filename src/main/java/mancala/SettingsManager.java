package mancala;

import java.io.*;
import java.nio.file.*;

/** Persists difficulty and starting-stones selections to ~/.mancala/settings.txt */
public class SettingsManager {

    private static final Path DIR  = Path.of(System.getProperty("user.home"), ".mancala");
    private static final Path FILE = DIR.resolve("settings.txt");

    public record Settings(int difficulty, int stonesIdx) {}

    /** Returns saved settings, or defaults (Medium difficulty, 4 stones) if none exist. */
    public static Settings load() {
        if (!Files.exists(FILE)) return new Settings(1, 0);
        try {
            String[] parts = Files.readString(FILE).strip().split(",");
            int diff = Math.max(0, Math.min(2, Integer.parseInt(parts[0].strip())));
            int idx  = Math.max(0, Math.min(2, Integer.parseInt(parts[1].strip())));
            return new Settings(diff, idx);
        } catch (Exception e) {
            return new Settings(1, 0);
        }
    }

    /** Saves the current difficulty and stones-index selections. */
    public static void save(int difficulty, int stonesIdx) {
        try {
            Files.createDirectories(DIR);
            Files.writeString(FILE, difficulty + "," + stonesIdx);
        } catch (IOException e) {
            System.err.println("Could not save settings: " + e.getMessage());
        }
    }
}
