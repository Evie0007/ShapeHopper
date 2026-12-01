package org.example;

/**
 * Decides whether what the player typed matches the shape on screen.
 * Plain Java with no JavaFX, so it can be tested on its own.
 */
public class AnswerChecker {

    // Only static methods, so nobody needs to create an AnswerChecker object.
    private AnswerChecker() {}

    /**
     * True if the typed answer names the shape.
     * Ignores capital letters and spaces at the start or end: " TRIANGLE " counts as "triangle".
     * A blank answer is never correct here, but the engine should check isBlank first and
     * ignore blank answers instead of counting them as wrong (see the Final decisions in the guide).
     */
    public static boolean isCorrect(String typed, String shapeName) {
        if (typed == null) {
            return false; // nothing typed at all
        }
        return typed.trim().equalsIgnoreCase(shapeName);
    }

    /** True if the answer is empty or only spaces, so the engine can ignore it. */
    public static boolean isBlank(String typed) {
        return typed == null || typed.isBlank();
    }
}
