package org.example;

/** What happened when the player pressed Enter, so the UI knows what to do with the answer box. */
public enum AnswerResult {
    IGNORED, // blank answer, or the shape hasn't arrived yet: keep the text in the box
    CORRECT, // the character jumps
    WRONG    // the ground cracks; the same shape stays
}
