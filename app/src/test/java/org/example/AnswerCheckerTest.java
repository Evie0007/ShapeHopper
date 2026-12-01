package org.example;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests for AnswerChecker. Run with: ./gradlew test */
class AnswerCheckerTest {

    // --- isCorrect: answers that should pass ---

    @Test
    void exactMatchIsCorrect() {
        assertTrue(AnswerChecker.isCorrect("triangle", "triangle"));
    }

    @Test
    void capitalLettersDoNotMatter() {
        assertTrue(AnswerChecker.isCorrect("TRIANGLE", "triangle"));
        assertTrue(AnswerChecker.isCorrect("Triangle", "triangle"));
    }

    @Test
    void spacesAroundTheAnswerAreIgnored() {
        assertTrue(AnswerChecker.isCorrect(" TRIANGLE ", "triangle"));
    }

    // --- isCorrect: answers that should fail ---

    @Test
    void wrongShapeIsNotCorrect() {
        assertFalse(AnswerChecker.isCorrect("circle", "triangle"));
    }

    @Test
    void misspellingIsNotCorrect() {
        // Fuzzy spelling is a "may" feature; change this test if you add it later.
        assertFalse(AnswerChecker.isCorrect("triangel", "triangle"));
    }

    @Test
    void blankOrMissingAnswerIsNotCorrect() {
        assertFalse(AnswerChecker.isCorrect("", "triangle"));
        assertFalse(AnswerChecker.isCorrect(null, "triangle"));
    }

    // --- isBlank: answers the engine should ignore ---

    @Test
    void emptyAndSpacesOnlyAreBlank() {
        assertTrue(AnswerChecker.isBlank(""));
        assertTrue(AnswerChecker.isBlank("   "));
        assertTrue(AnswerChecker.isBlank(null));
    }

    @Test
    void realAnswerIsNotBlank() {
        assertFalse(AnswerChecker.isBlank("circle"));
    }
}
