package org.example;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The rules of ShapeHopper, with no JavaFX: the "brain" of the game.
 *
 * The UI tells the engine what happened (start, submit, tick, pause, ...). The engine
 * follows the transition table in the Project Guide, updates the score and counters,
 * and tells the UI through a GameListener. The UI reads the rest with the getters.
 *
 * Time only moves when the UI calls tick(), so tests can fast-forward without waiting.
 */
public class GameEngine {

    // --- Timings in seconds (public so the UI animations can use the same lengths) ---
    public static final double LEVEL_TIME = 120;   // 2 minutes per level
    public static final double RUN_IN_TIME = 3;    // run before the first shape
    public static final double SLIDE_IN_TIME = 2;  // shape sliding in from the right
    public static final double JUMP_TIME = 0.8;
    public static final double GAP_TIME = 2;       // run between shapes
    public static final double FALL_TIME = 1.5;

    // --- Scoring and failure rules ---
    public static final int POINTS_PER_SHAPE = 10;
    public static final int BONUS_AT_3_IN_A_ROW = 10;
    public static final int BONUS_AT_4_IN_A_ROW = 20;  // on top of the first bonus: 30 in total
    public static final int WRONG_ANSWERS_FOR_HINT = 2;
    public static final int WRONG_ANSWERS_TO_FALL = 3;

    private final Random random;
    private GameListener listener = new GameListener() {}; // does nothing until the UI sets one

    // --- The whole game ---
    private GameState state = GameState.WAITING_TO_START;
    private GameState stateBeforePause;
    private int level;
    private int score;
    private final List<String> shapesPassedThisGame = new ArrayList<>(); // for the History screen

    // --- The current level (reset by startLevel) ---
    private List<ShapeInfo> shapes; // the 4 shapes picked for this level
    private int shapeIndex;         // which of the 4 is on screen: 0 to 3
    private int shapesPassed;
    private int wrongCount;         // wrong answers in this level
    private int streak;             // correct answers in a row
    private double timeLeft;        // on the level clock, in seconds
    private boolean clockRunning;
    private boolean hintVisible;

    // How long we've been in the current state, for the timed ones (running, sliding in, jumping...)
    private double timeInState;

    /** Pass new Random() to play, or new Random(seed) in tests to get the same shapes every time. */
    public GameEngine(Random random) {
        this.random = random;
        restart();
    }

    public void setListener(GameListener listener) {
        this.listener = listener;
    }

    // ===================== Events from the UI =====================

    /** Space pressed. */
    public void start() {
        if (state == GameState.WAITING_TO_START) {
            changeState(GameState.RUNNING);
        }
    }

    /** Enter or ✓ pressed. Returns what happened so the UI knows whether to clear the answer box. */
    public AnswerResult submit(String answer) {
        // Rule: answers only count once the shape has arrived (while it slides in, the text stays)
        if (state != GameState.WAITING_FOR_ANSWER) {
            return AnswerResult.IGNORED;
        }
        // Rule: an empty answer is ignored, not counted as wrong
        if (AnswerChecker.isBlank(answer)) {
            return AnswerResult.IGNORED;
        }
        if (AnswerChecker.isCorrect(answer, currentShape().name())) {
            handleCorrect();
            return AnswerResult.CORRECT;
        }
        handleWrong();
        return AnswerResult.WRONG;
    }

    /**
     * Time passed: the UI calls this every frame with the seconds since the last frame.
     * Moves the level clock and finishes timed states (running, sliding in, jumping, falling).
     */
    public void tick(double seconds) {
        // Rule: nothing moves while paused, before Space, or on the end screens
        if (!state.isPlaying()) {
            return;
        }
        if (clockRunning) {
            timeLeft -= seconds;
            if (timeLeft <= 0) {               // Rule: time runs out → game over
                timeLeft = 0;
                clockRunning = false;
                changeState(GameState.GAME_OVER);
                return;
            }
        }
        timeInState += seconds;
        if (timeInState >= durationOf(state)) {
            finishTimedState();
        }
    }

    /**
     * Pause button. Remembers the state so Resume can go back to it.
     * Works while playing and also before the game starts, so the player can still reach Home.
     */
    public void pause() {
        if (state.isPlaying() || state == GameState.WAITING_TO_START) {
            stateBeforePause = state;
            setState(GameState.PAUSED); // setState, not changeState: keep timeInState for Resume
        }
    }

    /** Resume button: back to exactly where the game was, partway through a jump or slide included. */
    public void resume() {
        if (state == GameState.PAUSED) {
            setState(stateBeforePause);
        }
    }

    /** Restart button: the whole game again from level 1 with score 0, waiting for Space. */
    public void restart() {
        level = 1;
        score = 0;
        shapesPassedThisGame.clear();
        startLevel();
        changeState(GameState.WAITING_TO_START);
    }

    /** Next level button on the Level finished screen. */
    public void nextLevel() {
        if (state == GameState.LEVEL_FINISHED) {
            level++;
            startLevel();
            changeState(GameState.RUNNING);
        }
    }

    // ===================== The rules =====================

    private void handleCorrect() {
        streak++;
        int bonus = 0;
        if (streak == 3) {
            bonus = BONUS_AT_3_IN_A_ROW;   // Rule: 3 in a row → +10
        } else if (streak == 4) {
            bonus = BONUS_AT_4_IN_A_ROW;   // Rule: a 4th in a row → +20 more
        }
        score += POINTS_PER_SHAPE + bonus; // Rule: +10 for each shape passed
        shapesPassed++;
        shapesPassedThisGame.add(currentShape().name());
        hintVisible = false;               // Rule: the hint is only for the shape it was shown on
        if (shapesPassed == ShapeCatalog.SHAPES_PER_LEVEL) {
            clockRunning = false;          // Rule: the clock stops at the 4th correct answer
        }
        listener.answeredCorrectly(POINTS_PER_SHAPE, bonus);
        changeState(GameState.JUMPING);
    }

    private void handleWrong() {
        wrongCount++;
        streak = 0;                                  // Rule: a wrong answer resets the streak
        if (wrongCount >= WRONG_ANSWERS_TO_FALL) {   // Rule: 3rd wrong in the level → fall
            clockRunning = false;
            changeState(GameState.FALLING);
            return;
        }
        listener.groundCracked(wrongCount);          // Rule: crack the ground; the same shape stays
        if (wrongCount == WRONG_ANSWERS_FOR_HINT) {  // Rule: hint after the 2nd wrong answer
            hintVisible = true;
            listener.hintShown(currentShape().hint());
        }
    }

    /** How long each timed state lasts. Other states wait for the player instead. */
    private double durationOf(GameState s) {
        return switch (s) {
            case RUNNING -> RUN_IN_TIME;
            case OBSTACLE_APPROACHING -> SLIDE_IN_TIME;
            case JUMPING -> JUMP_TIME;
            case BETWEEN_OBSTACLES -> GAP_TIME;
            case FALLING -> FALL_TIME;
            default -> Double.POSITIVE_INFINITY; // never finishes on its own
        };
    }

    /** A timed state is over: follow its row in the transition table. */
    private void finishTimedState() {
        switch (state) {
            case RUNNING -> changeState(GameState.OBSTACLE_APPROACHING);
            case BETWEEN_OBSTACLES -> {
                shapeIndex++;                                   // the next shape slides in
                changeState(GameState.OBSTACLE_APPROACHING);
            }
            case OBSTACLE_APPROACHING -> changeState(GameState.WAITING_FOR_ANSWER);
            case JUMPING -> finishJump();
            case FALLING -> changeState(GameState.GAME_OVER);
            default -> { }                                      // not a timed state
        }
    }

    private void finishJump() {
        if (shapesPassed < ShapeCatalog.SHAPES_PER_LEVEL) {
            changeState(GameState.BETWEEN_OBSTACLES);       // shapes left in the level
        } else if (level < ShapeCatalog.LEVEL_COUNT) {
            changeState(GameState.LEVEL_FINISHED);          // 4th shape done, more levels to go
        } else {
            changeState(GameState.CONGRATULATIONS);         // 4th shape of level 5 done
        }
    }

    /** Fresh shapes, clock, streak and wrong count for the current level. The score carries on. */
    private void startLevel() {
        shapes = ShapeCatalog.pickForLevel(level, random);
        shapeIndex = 0;
        shapesPassed = 0;
        wrongCount = 0;
        streak = 0;
        timeLeft = LEVEL_TIME;
        clockRunning = true;
        hintVisible = false;
    }

    /** Move to a new state and start timing it from 0. */
    private void changeState(GameState next) {
        timeInState = 0;
        setState(next);
    }

    /** Move to a new state without touching timeInState, and tell the listener. */
    private void setState(GameState next) {
        GameState previous = state;
        state = next;
        if (previous != next) {
            listener.stateChanged(previous, next);
        }
    }

    // ===================== What the UI can read =====================

    public GameState state() { return state; }
    public int level() { return level; }
    public int score() { return score; }
    public int wrongCount() { return wrongCount; }
    public int streak() { return streak; }
    public double timeLeft() { return timeLeft; }

    /** The shape on screen (or the one just jumped over). */
    public ShapeInfo currentShape() { return shapes.get(shapeIndex); }

    /**
     * This game as a GameResult, for saving when it ends.
     * The time is passed in (instead of reading the clock here) so tests can choose it.
     */
    public GameResult toResult(LocalDateTime playedAt) {
        return new GameResult(playedAt, score, level, state == GameState.CONGRATULATIONS,
                List.copyOf(shapesPassedThisGame));
    }

    /** 1 to 4, for the "1/4" label. */
    public int shapeNumber() { return shapeIndex + 1; }

    /** The hint for the shape on screen, or null when no hint should show. */
    public String hint() { return hintVisible ? currentShape().hint() : null; }

    /**
     * How far through the current timed state we are, from 0 to 1.
     * The UI uses it to animate: e.g. 0.5 while OBSTACLE_APPROACHING means the shape is halfway in.
     * While paused it gives the progress of the state before the pause, so the picture stays still.
     */
    public double stateProgress() {
        GameState timed = (state == GameState.PAUSED) ? stateBeforePause : state;
        double duration = durationOf(timed);
        if (Double.isInfinite(duration)) {
            return 0;
        }
        return Math.min(1, timeInState / duration);
    }
}
