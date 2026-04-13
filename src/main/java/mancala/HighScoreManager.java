package mancala;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Manages the global high-score table stored in ~/.mancala/highscores.dat
 *
 * File format – one entry per line:
 *   name|playerScore|aiScore|timeSecs|difficulty
 *
 * Backward-compatible: 4-field lines (no difficulty) default to "Hard".
 * Sorted: highest player score first; ties broken by shortest time.
 * Maximum 10 entries kept.
 */
public class HighScoreManager {

    private static final Path DIR  = Path.of(System.getProperty("user.home"), ".mancala");
    private static final Path FILE = DIR.resolve("highscores.dat");
    private static final int  MAX  = 20;

    // ── Entry record ──────────────────────────────────────────────────────

    public record Entry(String name, int playerScore, int aiScore, int timeSecs, String difficulty)
            implements Comparable<Entry> {

        /** "45 v 3" */
        public String scoreDisplay() {
            return playerScore + " v " + aiScore;
        }

        /** "4:22" */
        public String timeDisplay() {
            return String.format("%d:%02d", timeSecs / 60, timeSecs % 60);
        }

        /** "Easy" / "Medium" / "Hard" */
        public String diffDisplay() { return difficulty; }

        @Override
        public int compareTo(Entry o) {
            if (o.playerScore != playerScore) return o.playerScore - playerScore; // higher first
            return timeSecs - o.timeSecs;                                          // shorter time first
        }
    }

    // ── Public API ────────────────────────────────────────────────────────

    public static List<Entry> load() {
        if (!Files.exists(FILE)) return new ArrayList<>();
        List<Entry> list = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(FILE)) {
                String[] p = line.split("\\|");
                if (p.length >= 4) {
                    String diff = (p.length >= 5) ? p[4] : "Hard";
                    list.add(new Entry(p[0],
                            Integer.parseInt(p[1]),
                            Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]),
                            diff));
                }
            }
        } catch (Exception ignored) {}
        Collections.sort(list);
        return list;
    }

    /**
     * Adds a score only if the player WON (playerScore &gt; aiScore).
     * @param difficulty  "Easy", "Medium", or "Hard"
     */
    public static void addIfWin(String name, int playerScore, int aiScore,
                                int timeSecs, String difficulty) {
        if (playerScore <= aiScore) return;  // only record wins
        List<Entry> list = load();
        list.add(new Entry(name, playerScore, aiScore, timeSecs, difficulty));
        Collections.sort(list);
        if (list.size() > MAX) list = list.subList(0, MAX);
        save(list);
    }

    // ── Internal ──────────────────────────────────────────────────────────

    private static void save(List<Entry> list) {
        try {
            Files.createDirectories(DIR);
            StringBuilder sb = new StringBuilder();
            for (Entry e : list)
                sb.append(e.name()).append('|')
                  .append(e.playerScore()).append('|')
                  .append(e.aiScore()).append('|')
                  .append(e.timeSecs()).append('|')
                  .append(e.difficulty()).append('\n');
            Files.writeString(FILE, sb.toString());
        } catch (IOException ex) {
            System.err.println("Could not save scores: " + ex.getMessage());
        }
    }
}
