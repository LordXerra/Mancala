package mancala;

import java.io.*;
import java.nio.file.*;

/** Saves and loads the current player profile (just a name) to ~/.mancala/profile.txt */
public class ProfileManager {

    private static final Path DIR  = Path.of(System.getProperty("user.home"), ".mancala");
    private static final Path FILE = DIR.resolve("profile.txt");

    /** Returns the saved profile name, or null if none exists. */
    public static String loadName() {
        if (!Files.exists(FILE)) return null;
        try {
            String name = Files.readString(FILE).strip();
            return name.isEmpty() ? null : name;
        } catch (IOException e) {
            return null;
        }
    }

    /** Saves a profile name to disk. */
    public static void saveName(String name) {
        try {
            Files.createDirectories(DIR);
            Files.writeString(FILE, name.strip());
        } catch (IOException e) {
            System.err.println("Could not save profile: " + e.getMessage());
        }
    }
}
