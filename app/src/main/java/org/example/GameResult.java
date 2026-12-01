package org.example;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * One finished game, as saved in the history file.
 *
 * @param playedAt      when the game ended
 * @param score         final score
 * @param levelReached  the level the game ended on (5 if the player won)
 * @param won           true if the player finished all 5 levels
 * @param shapesPassed  names of the shapes answered correctly in this game
 */
public record GameResult(LocalDateTime playedAt, int score, int levelReached, boolean won,
                         List<String> shapesPassed) {

    private static final String SEPARATOR = "|"; // shape names never contain | or ,

    /**
     * One line of the history file, e.g.
     * 2026-12-01T14:05|150|3|false|circle,square,triangle
     */
    public String toLine() {
        return String.join(SEPARATOR,
                playedAt.toString(),
                String.valueOf(score),
                String.valueOf(levelReached),
                String.valueOf(won),
                String.join(",", shapesPassed));
    }

    /** Reads a line written by toLine(). Throws IllegalArgumentException if the line is broken. */
    public static GameResult fromLine(String line) {
        // -1 keeps the last part even when it is empty (a game with no shapes passed)
        String[] parts = line.split("\\" + SEPARATOR, -1);
        if (parts.length != 5) {
            throw new IllegalArgumentException("Expected 5 parts: " + line);
        }
        try {
            List<String> shapes = parts[4].isEmpty() ? List.of() : Arrays.asList(parts[4].split(","));
            return new GameResult(
                    LocalDateTime.parse(parts[0]),
                    Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]),
                    Boolean.parseBoolean(parts[3]),
                    List.copyOf(shapes));
        } catch (RuntimeException e) { // bad date or number
            throw new IllegalArgumentException("Broken line: " + line, e);
        }
    }
}
