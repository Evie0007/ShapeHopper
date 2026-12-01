package org.example;

/**
 * How the engine tells the UI that something happened (the event-driven half of the interface).
 * Every method has an empty default, so a listener only overrides the events it cares about.
 */
public interface GameListener {

    /** The game moved from one state to another, e.g. WAITING_FOR_ANSWER to JUMPING. */
    default void stateChanged(GameState from, GameState to) {}

    /** A correct answer: points for the shape, plus any streak bonus (0 if none). */
    default void answeredCorrectly(int points, int bonus) {}

    /** A wrong answer that didn't end the game: crack the ground. wrongCount is 1 or 2. */
    default void groundCracked(int wrongCount) {}

    /** The 2nd wrong answer in a level: show this hint for the shape on screen. */
    default void hintShown(String hint) {}
}
