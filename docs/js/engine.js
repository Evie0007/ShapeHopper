/**
 * The rules of ShapeHopper (GameEngine.java, GameState.java), with no drawing: the "brain" of the game.
 * The screen tells the engine what happened (start, submit, tick, pause, ...); the engine follows the
 * transition table, updates the score and tells the screen through a listener object.
 */
import { pickForLevel, isBlank, isCorrect, SHAPES_PER_LEVEL, LEVEL_COUNT } from "./catalog.js";
import { GameResult } from "./history.js";

// --- Timings in seconds ---
export const LEVEL_TIME = 120;   // 2 minutes per level
export const RUN_IN_TIME = 3;    // run before the first shape
export const SLIDE_IN_TIME = 2;  // shape sliding in from the right
export const JUMP_TIME = 0.8;
export const GAP_TIME = 2;       // run between shapes
export const FALL_TIME = 1.5;

// --- Scoring and failure rules ---
export const POINTS_PER_SHAPE = 10;
export const BONUS_AT_3_IN_A_ROW = 10;
export const BONUS_AT_4_IN_A_ROW = 20;
export const WRONG_ANSWERS_FOR_HINT = 2;
export const WRONG_ANSWERS_TO_FALL = 3;

/** Every state from the transition table. */
export const State = Object.freeze({
    WAITING_TO_START: "WAITING_TO_START",
    RUNNING: "RUNNING",
    OBSTACLE_APPROACHING: "OBSTACLE_APPROACHING",
    WAITING_FOR_ANSWER: "WAITING_FOR_ANSWER",
    JUMPING: "JUMPING",
    BETWEEN_OBSTACLES: "BETWEEN_OBSTACLES",
    FALLING: "FALLING",
    PAUSED: "PAUSED",
    LEVEL_FINISHED: "LEVEL_FINISHED",
    GAME_OVER: "GAME_OVER",
    CONGRATULATIONS: "CONGRATULATIONS",
});

/** True while a level is being played: Pause works and time moves only in these states. */
export function isPlaying(state) {
    return [State.RUNNING, State.OBSTACLE_APPROACHING, State.WAITING_FOR_ANSWER,
        State.JUMPING, State.BETWEEN_OBSTACLES, State.FALLING].includes(state);
}

/** What submit() did, so the screen knows whether to clear the answer box. */
export const AnswerResult = Object.freeze({ CORRECT: "CORRECT", WRONG: "WRONG", IGNORED: "IGNORED" });

export class GameEngine {

    constructor() {
        // The listener's methods are all optional: stateChanged, answeredCorrectly, groundCracked, hintShown
        this.listener = {};
        this.state = State.WAITING_TO_START;
        this.restart();
    }

    // ===================== Events from the screen =====================

    /** Space pressed. */
    start() {
        if (this.state === State.WAITING_TO_START) {
            this.changeState(State.RUNNING);
        }
    }

    /** Enter or ✓ pressed. */
    submit(answer) {
        if (this.state !== State.WAITING_FOR_ANSWER) {
            return AnswerResult.IGNORED; // answers only count once the shape has arrived
        }
        if (isBlank(answer)) {
            return AnswerResult.IGNORED; // an empty answer is ignored, not counted as wrong
        }
        if (isCorrect(answer, this.currentShape().name)) {
            this.handleCorrect();
            return AnswerResult.CORRECT;
        }
        this.handleWrong();
        return AnswerResult.WRONG;
    }

    /** Time passed: called every frame with the seconds since the last frame. */
    tick(seconds) {
        if (!isPlaying(this.state)) {
            return; // nothing moves while paused, before Space, or on the end screens
        }
        if (this.clockRunning) {
            this.timeLeft -= seconds;
            if (this.timeLeft <= 0) { // time runs out → game over
                this.timeLeft = 0;
                this.clockRunning = false;
                this.changeState(State.GAME_OVER);
                return;
            }
        }
        this.timeInState += seconds;
        if (this.timeInState >= this.durationOf(this.state)) {
            this.finishTimedState();
        }
    }

    /** Pause: works while playing and also before the game starts, so the player can still reach Home. */
    pause() {
        if (isPlaying(this.state) || this.state === State.WAITING_TO_START) {
            this.stateBeforePause = this.state;
            this.setState(State.PAUSED); // setState, not changeState: keep timeInState for Resume
        }
    }

    /** Resume: back to exactly where the game was, partway through a jump or slide included. */
    resume() {
        if (this.state === State.PAUSED) {
            this.setState(this.stateBeforePause);
        }
    }

    /** The whole game again from level 1 with score 0, waiting for Space. */
    restart() {
        this.level = 1;
        this.score = 0;
        this.shapesPassedThisGame = [];
        this.startLevel();
        this.changeState(State.WAITING_TO_START);
    }

    /** Next level button on the Level finished screen. */
    nextLevel() {
        if (this.state === State.LEVEL_FINISHED) {
            this.level++;
            this.startLevel();
            this.changeState(State.RUNNING);
        }
    }

    // ===================== The rules =====================

    handleCorrect() {
        this.streak++;
        let bonus = 0;
        if (this.streak === 3) {
            bonus = BONUS_AT_3_IN_A_ROW;   // 3 in a row → +10
        } else if (this.streak === 4) {
            bonus = BONUS_AT_4_IN_A_ROW;   // a 4th in a row → +20 more
        }
        this.score += POINTS_PER_SHAPE + bonus;
        this.shapesPassed++;
        this.shapesPassedThisGame.push(this.currentShape().name);
        this.hintVisible = false;          // the hint is only for the shape it was shown on
        if (this.shapesPassed === SHAPES_PER_LEVEL) {
            this.clockRunning = false;     // the clock stops at the 4th correct answer
        }
        this.listener.answeredCorrectly?.(POINTS_PER_SHAPE, bonus);
        this.changeState(State.JUMPING);
    }

    handleWrong() {
        this.wrongCount++;
        this.streak = 0;                                   // a wrong answer resets the streak
        if (this.wrongCount >= WRONG_ANSWERS_TO_FALL) {    // 3rd wrong in the level → fall
            this.clockRunning = false;
            this.changeState(State.FALLING);
            return;
        }
        this.listener.groundCracked?.(this.wrongCount);    // crack the ground; the same shape stays
        if (this.wrongCount === WRONG_ANSWERS_FOR_HINT) {  // hint after the 2nd wrong answer
            this.hintVisible = true;
            this.listener.hintShown?.(this.currentShape().hint);
        }
    }

    /** How long each timed state lasts. Other states wait for the player instead. */
    durationOf(state) {
        switch (state) {
            case State.RUNNING: return RUN_IN_TIME;
            case State.OBSTACLE_APPROACHING: return SLIDE_IN_TIME;
            case State.JUMPING: return JUMP_TIME;
            case State.BETWEEN_OBSTACLES: return GAP_TIME;
            case State.FALLING: return FALL_TIME;
            default: return Infinity; // never finishes on its own
        }
    }

    /** A timed state is over: follow its row in the transition table. */
    finishTimedState() {
        switch (this.state) {
            case State.RUNNING:
                this.changeState(State.OBSTACLE_APPROACHING);
                break;
            case State.BETWEEN_OBSTACLES:
                this.shapeIndex++; // the next shape slides in
                this.changeState(State.OBSTACLE_APPROACHING);
                break;
            case State.OBSTACLE_APPROACHING:
                this.changeState(State.WAITING_FOR_ANSWER);
                break;
            case State.JUMPING:
                this.finishJump();
                break;
            case State.FALLING:
                this.changeState(State.GAME_OVER);
                break;
        }
    }

    finishJump() {
        if (this.shapesPassed < SHAPES_PER_LEVEL) {
            this.changeState(State.BETWEEN_OBSTACLES);  // shapes left in the level
        } else if (this.level < LEVEL_COUNT) {
            this.changeState(State.LEVEL_FINISHED);     // 4th shape done, more levels to go
        } else {
            this.changeState(State.CONGRATULATIONS);    // 4th shape of level 5 done
        }
    }

    /** Fresh shapes, clock, streak and wrong count for the current level. The score carries on. */
    startLevel() {
        this.shapes = pickForLevel(this.level);
        this.shapeIndex = 0;
        this.shapesPassed = 0;
        this.wrongCount = 0;
        this.streak = 0;
        this.timeLeft = LEVEL_TIME;
        this.clockRunning = true;
        this.hintVisible = false;
    }

    /** Move to a new state and start timing it from 0. */
    changeState(next) {
        this.timeInState = 0;
        this.setState(next);
    }

    /** Move to a new state without touching timeInState, and tell the listener. */
    setState(next) {
        const previous = this.state;
        this.state = next;
        if (previous !== next) {
            this.listener.stateChanged?.(previous, next);
        }
    }

    // ===================== What the screen can read =====================

    /** The shape on screen (or the one just jumped over). */
    currentShape() { return this.shapes[this.shapeIndex]; }

    /** 1 to 4, for the "1/4" label. */
    shapeNumber() { return this.shapeIndex + 1; }

    /** The hint for the shape on screen, or null when no hint should show. */
    hint() { return this.hintVisible ? this.currentShape().hint : null; }

    /** This game as a GameResult, for saving when it ends. */
    toResult(playedAt) {
        return new GameResult(playedAt, this.score, this.level,
            this.state === State.CONGRATULATIONS, [...this.shapesPassedThisGame]);
    }

    /**
     * How far through the current timed state we are, from 0 to 1, for the animations.
     * While paused it gives the progress of the state before the pause, so the picture stays still.
     */
    stateProgress() {
        const timed = this.state === State.PAUSED ? this.stateBeforePause : this.state;
        const duration = this.durationOf(timed);
        return duration === Infinity ? 0 : Math.min(1, this.timeInState / duration);
    }
}
