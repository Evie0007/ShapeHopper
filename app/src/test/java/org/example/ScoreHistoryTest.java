package org.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests for saving and loading results. Uses a temporary folder, never the real history file. */
class ScoreHistoryTest {

    @TempDir // JUnit makes an empty folder for each test and deletes it afterwards
    Path tempDir;

    private Path file;
    private ScoreHistory history;

    @BeforeEach
    void setUp() {
        file = tempDir.resolve("sub").resolve("history.txt"); // "sub" checks the folder gets created
        history = new ScoreHistory(file);
    }

    private static GameResult result(int day, int score, String... shapes) {
        return new GameResult(LocalDateTime.of(2026, 12, day, 14, 5), score, 2, false, List.of(shapes));
    }

    // ----- One line ↔ one GameResult -----

    @Test
    void aResultSurvivesBeingWrittenAndReadBack() {
        GameResult original = new GameResult(LocalDateTime.of(2026, 12, 1, 14, 5), 350, 5, true,
                List.of("circle", "right triangle"));
        assertEquals(original, GameResult.fromLine(original.toLine()));
    }

    @Test
    void aGameWithNoShapesPassedWorksToo() {
        GameResult original = result(1, 0);
        assertEquals(original, GameResult.fromLine(original.toLine()));
    }

    // ----- The file -----

    @Test
    void noFileYetMeansNoGames() throws IOException {
        assertEquals(List.of(), history.load());
    }

    @Test
    void savedGamesLoadBackOldestFirst() throws IOException {
        history.save(result(1, 70, "circle"));
        history.save(result(2, 140, "square"));
        assertEquals(List.of(result(1, 70, "circle"), result(2, 140, "square")), history.load());
    }

    @Test
    void aBrokenLineIsSkippedAndTheRestStillLoad() throws IOException {
        history.save(result(1, 70, "circle"));
        Files.writeString(file, "this is not a game\n", java.nio.file.StandardOpenOption.APPEND);
        history.save(result(2, 140, "square"));
        assertEquals(2, history.load().size());
    }

    // ----- Stats -----

    @Test
    void highestScoreIsZeroWithNoGames() {
        assertEquals(0, ScoreHistory.highestScore(List.of()));
    }

    @Test
    void highestScoreIsTheBestGame() {
        assertEquals(140, ScoreHistory.highestScore(List.of(result(1, 70), result(2, 140), result(3, 30))));
    }

    @Test
    void shapesDiscoveredCountsEachShapeOnce() {
        List<GameResult> games = List.of(
                result(1, 20, "circle", "square"),
                result(2, 20, "square", "oval"));
        assertEquals(3, ScoreHistory.shapesDiscovered(games)); // circle, square, oval
    }

    @Test
    void discoveredNamesListsEachShapeOnce() {
        List<GameResult> games = List.of(
                result(1, 20, "circle", "square"),
                result(2, 20, "square", "oval"));
        assertEquals(java.util.Set.of("circle", "square", "oval"), ScoreHistory.discoveredNames(games));
    }

    @Test
    void mostRecentIsNewestFirstAndLimited() {
        List<GameResult> games = List.of(result(1, 10), result(3, 30), result(2, 20));
        assertEquals(List.of(result(3, 30), result(2, 20)), ScoreHistory.mostRecent(games, 2));
    }

    // ----- The engine's result -----

    @Test
    void engineResultListsTheShapesPassedAndTheScore() {
        GameEngine engine = new GameEngine(new Random(1));
        engine.start();
        while (engine.state() != GameState.WAITING_FOR_ANSWER) {
            engine.tick(0.1);
        }
        String name = engine.currentShape().name();
        engine.submit(name);

        GameResult r = engine.toResult(LocalDateTime.of(2026, 12, 1, 9, 0));
        assertEquals(10, r.score());
        assertEquals(1, r.levelReached());
        assertEquals(List.of(name), r.shapesPassed());
        assertTrue(!r.won());
    }

    @Test
    void restartForgetsTheShapesFromTheLastGame() {
        GameEngine engine = new GameEngine(new Random(1));
        engine.start();
        while (engine.state() != GameState.WAITING_FOR_ANSWER) {
            engine.tick(0.1);
        }
        engine.submit(engine.currentShape().name());
        engine.restart();
        assertEquals(List.of(), engine.toResult(LocalDateTime.now()).shapesPassed());
    }
}
