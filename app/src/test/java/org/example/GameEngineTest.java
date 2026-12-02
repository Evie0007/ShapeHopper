package org.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** One test per rule or row of the transition table in the Project Guide. */
class GameEngineTest {

    private GameEngine engine;
    private RecordingListener events;

    @BeforeEach // runs before every test, so each test starts with a fresh game
    void setUp() {
        engine = new GameEngine(new Random(1)); // fixed seed: the same shapes every run
        events = new RecordingListener();
        engine.setListener(events);
    }

    // ----- Helpers -----

    /** Fast-forward 0.1 s at a time until the engine reaches the target state. */
    private void tickUntil(GameState target) {
        for (int i = 0; i < 2000 && engine.state() != target; i++) {
            engine.tick(0.1);
        }
        assertEquals(target, engine.state());
    }

    /** Wait for the shape to arrive, then type its name. */
    private AnswerResult answerCorrectly() {
        tickUntil(GameState.WAITING_FOR_ANSWER);
        return engine.submit(engine.currentShape().name());
    }

    private AnswerResult answerWrongly() {
        tickUntil(GameState.WAITING_FOR_ANSWER);
        return engine.submit("not a shape");
    }

    /** Answer all 4 shapes correctly and wait for the jump over the last one to finish. */
    private void playLevelPerfectly() {
        for (int i = 0; i < ShapeCatalog.SHAPES_PER_LEVEL; i++) {
            answerCorrectly();
        }
        while (engine.state() == GameState.JUMPING) {
            engine.tick(0.1);
        }
    }

    /** Remembers what the engine told the "UI", so tests can check it. */
    private static class RecordingListener implements GameListener {
        final List<GameState> states = new ArrayList<>();
        final List<Integer> cracks = new ArrayList<>();
        final List<String> hints = new ArrayList<>();

        @Override public void stateChanged(GameState from, GameState to) { states.add(to); }
        @Override public void groundCracked(int wrongCount) { cracks.add(wrongCount); }
        @Override public void hintShown(String hint) { hints.add(hint); }
    }

    // ----- Starting -----

    @Test
    void gameWaitsForSpaceAndTheClockDoesNotRunYet() {
        assertEquals(GameState.WAITING_TO_START, engine.state());
        engine.tick(10);
        assertEquals(GameEngine.LEVEL_TIME, engine.timeLeft());
        assertEquals(GameState.WAITING_TO_START, engine.state());
    }

    @Test
    void spaceStartsRunningThenTheShapeSlidesInAndArrives() {
        engine.start();
        assertEquals(GameState.RUNNING, engine.state());
        engine.tick(GameEngine.RUN_IN_TIME);
        assertEquals(GameState.OBSTACLE_APPROACHING, engine.state());
        engine.tick(GameEngine.SLIDE_IN_TIME);
        assertEquals(GameState.WAITING_FOR_ANSWER, engine.state());
    }

    // ----- Answering -----

    @Test
    void enterDoesNothingWhileTheShapeIsSlidingIn() {
        engine.start();
        tickUntil(GameState.OBSTACLE_APPROACHING);
        assertEquals(AnswerResult.IGNORED, engine.submit(engine.currentShape().name()));
        assertEquals(0, engine.score());
        assertEquals(GameState.OBSTACLE_APPROACHING, engine.state());
    }

    @Test
    void blankAnswerIsIgnoredNotWrong() {
        engine.start();
        tickUntil(GameState.WAITING_FOR_ANSWER);
        assertEquals(AnswerResult.IGNORED, engine.submit("   "));
        assertEquals(0, engine.wrongCount());
    }

    @Test
    void correctAnswerJumpsAndScores10() {
        engine.start();
        assertEquals(AnswerResult.CORRECT, answerCorrectly());
        assertEquals(GameState.JUMPING, engine.state());
        assertEquals(10, engine.score());
    }

    @Test
    void typingIsIgnoredDuringTheJump() {
        engine.start();
        answerCorrectly();
        assertEquals(AnswerResult.IGNORED, engine.submit("anything"));
    }

    @Test
    void afterTheJumpTheNextShapeComes() {
        engine.start();
        answerCorrectly();
        tickUntil(GameState.BETWEEN_OBSTACLES);
        tickUntil(GameState.OBSTACLE_APPROACHING);
        assertEquals(2, engine.shapeNumber());
    }

    // ----- Streak bonus -----

    @Test
    void perfectLevelScores70WithBothStreakBonuses() {
        engine.start();
        playLevelPerfectly();
        // 4 × 10 points + 10 bonus at 3 in a row + 20 more at 4 in a row
        assertEquals(70, engine.score());
        assertEquals(GameState.LEVEL_FINISHED, engine.state());
    }

    @Test
    void wrongAnswerResetsTheStreak() {
        engine.start();
        answerCorrectly();
        answerCorrectly();
        answerWrongly();
        assertEquals(0, engine.streak());
        answerCorrectly(); // 3rd correct, but not 3 in a row: no bonus
        assertEquals(30, engine.score());
    }

    @Test
    void streakStartsOverEachLevel() {
        engine.start();
        playLevelPerfectly();
        engine.nextLevel();
        assertEquals(0, engine.streak());
    }

    // ----- Wrong answers and hints -----

    @Test
    void wrongAnswerCracksTheGroundAndTheSameShapeStays() {
        engine.start();
        tickUntil(GameState.WAITING_FOR_ANSWER);
        ShapeInfo before = engine.currentShape();
        assertEquals(AnswerResult.WRONG, engine.submit("not a shape"));
        assertEquals(List.of(1), events.cracks);
        assertEquals(before, engine.currentShape());
        assertEquals(GameState.WAITING_FOR_ANSWER, engine.state());
    }

    @Test
    void hintAppearsAfterTheSecondWrongAnswerOnly() {
        engine.start();
        answerWrongly();
        assertNull(engine.hint());
        answerWrongly();
        assertEquals(engine.currentShape().hint(), engine.hint());
        assertEquals(List.of(engine.currentShape().hint()), events.hints);
    }

    @Test
    void hintGoesAwayWhenTheShapeIsPassed() {
        engine.start();
        answerWrongly();
        answerWrongly();
        assertNotNull(engine.hint());
        answerCorrectly();
        assertNull(engine.hint());
    }

    @Test
    void thirdWrongAnswerInALevelFallsThenGameOver() {
        engine.start();
        answerWrongly();
        answerWrongly();
        answerWrongly();
        assertEquals(GameState.FALLING, engine.state());
        tickUntil(GameState.GAME_OVER);
    }

    @Test
    void wrongAnswersAreCountedAcrossTheWholeLevel() {
        engine.start();
        answerWrongly();          // shape 1
        answerCorrectly();
        answerWrongly();          // shape 2
        answerCorrectly();
        answerWrongly();          // shape 3: the 3rd wrong in the level
        assertEquals(GameState.FALLING, engine.state());
    }

    // ----- The clock -----

    @Test
    void runningOutOfTimeIsGameOver() {
        engine.start();
        engine.tick(GameEngine.LEVEL_TIME);
        assertEquals(GameState.GAME_OVER, engine.state());
    }

    @Test
    void clockStopsAtTheFourthCorrectAnswerSoTheLastJumpStillCounts() {
        engine.start();
        for (int i = 0; i < 4; i++) {
            answerCorrectly();
        }
        double left = engine.timeLeft();
        engine.tick(1000); // far more than the time left on the clock
        assertEquals(left, engine.timeLeft());
        assertEquals(GameState.LEVEL_FINISHED, engine.state());
    }

    // ----- Pause -----

    @Test
    void pauseStopsTheClockAndResumeGoesBackToTheSameState() {
        engine.start();
        tickUntil(GameState.WAITING_FOR_ANSWER);
        double left = engine.timeLeft();

        engine.pause();
        engine.tick(50);
        assertEquals(GameState.PAUSED, engine.state());
        assertEquals(left, engine.timeLeft());
        assertEquals(AnswerResult.IGNORED, engine.submit(engine.currentShape().name()));

        engine.resume();
        assertEquals(GameState.WAITING_FOR_ANSWER, engine.state());
    }

    @Test
    void canPauseBeforeTheGameStarts() {
        engine.pause();
        assertEquals(GameState.PAUSED, engine.state());
        engine.resume();
        assertEquals(GameState.WAITING_TO_START, engine.state());
    }

    @Test
    void resumeContinuesPartWayThroughATimedState() {
        engine.start();
        engine.tick(2);    // 2 of the 3 seconds of running
        engine.pause();
        engine.resume();
        engine.tick(1);    // the last second: the shape should start sliding in
        assertEquals(GameState.OBSTACLE_APPROACHING, engine.state());
    }

    // ----- Levels, the end and restart -----

    @Test
    void nextLevelResetsClockWrongCountAndShapesButKeepsTheScore() {
        engine.start();
        answerWrongly();
        playLevelPerfectly(); // the miss came before the streak started, so all 4 are still in a row
        int score = engine.score();

        engine.nextLevel();
        assertEquals(2, engine.level());
        assertEquals(GameState.RUNNING, engine.state());
        assertEquals(GameEngine.LEVEL_TIME, engine.timeLeft());
        assertEquals(0, engine.wrongCount());
        assertEquals(score, engine.score());
        assertEquals(2, engine.currentShape().level());
    }

    @Test
    void finishingLevel5ShowsCongratulations() {
        engine.start();
        for (int level = 1; level <= ShapeCatalog.LEVEL_COUNT; level++) {
            assertEquals(level, engine.currentShape().level()); // shapes come from this level's pool
            playLevelPerfectly();
            engine.nextLevel(); // does nothing after level 5
        }
        assertEquals(GameState.CONGRATULATIONS, engine.state());
        assertEquals(5 * 70, engine.score());
    }

    @Test
    void restartGoesBackToLevel1WithScore0() {
        engine.start();
        playLevelPerfectly();
        engine.nextLevel();
        engine.restart();
        assertEquals(GameState.WAITING_TO_START, engine.state());
        assertEquals(1, engine.level());
        assertEquals(0, engine.score());
        assertTrue(events.states.contains(GameState.WAITING_TO_START));
    }
}
