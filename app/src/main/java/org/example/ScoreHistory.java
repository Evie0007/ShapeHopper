package org.example;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Saves finished games to a text file, one line each, and reads them back.
 * Plain Java with no JavaFX, so it can be tested with a temporary file.
 */
public class ScoreHistory {

    private final Path file;

    /** Tests pass a temporary file; the game uses forCurrentUser(). */
    public ScoreHistory(Path file) {
        this.file = file;
    }

    /** The real history file: .shapehopper/history.txt in the player's home folder. */
    public static ScoreHistory forCurrentUser() {
        return new ScoreHistory(Path.of(System.getProperty("user.home"), ".shapehopper", "history.txt"));
    }

    /** Adds one game to the end of the file, creating the folder and file the first time. */
    public void save(GameResult result) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, result.toLine() + System.lineSeparator(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    /** Every saved game, oldest first. No file yet means no games. Broken lines are skipped. */
    public List<GameResult> load() throws IOException {
        if (!Files.exists(file)) {
            return List.of();
        }
        List<GameResult> results = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.isBlank()) {
                continue;
            }
            try {
                results.add(GameResult.fromLine(line));
            } catch (IllegalArgumentException e) {
                // One bad line (e.g. edited by hand) shouldn't hide all the other games
                System.err.println("Skipping a broken line in " + file + ": " + line);
            }
        }
        return results;
    }

    // ===== Stats for the History screen (static, so they work on any list of results) =====

    /** The best score, or 0 if no games have been played. */
    public static int highestScore(List<GameResult> results) {
        return results.stream()
                .mapToInt(GameResult::score)
                .max()
                .orElse(0);
    }

    /** How many different shapes the player has ever answered correctly. */
    public static long shapesDiscovered(List<GameResult> results) {
        return discoveredNames(results).size();
    }

    /** The names of every shape the player has ever answered correctly, each once. */
    public static Set<String> discoveredNames(List<GameResult> results) {
        return results.stream()
                .flatMap(result -> result.shapesPassed().stream()) // all shape names from all games
                .collect(Collectors.toSet());                       // a set keeps each name once
    }

    /** The most recent games first, at most `count` of them. */
    public static List<GameResult> mostRecent(List<GameResult> results, int count) {
        return results.stream()
                .sorted(Comparator.comparing(GameResult::playedAt).reversed())
                .limit(count)
                .toList();
    }
}
