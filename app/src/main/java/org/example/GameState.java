package org.example;

/** Every state from the transition table in the Project Guide. */
public enum GameState {
    WAITING_TO_START,     // press Space to begin
    RUNNING,              // 3 s run before the first shape
    OBSTACLE_APPROACHING, // the shape slides in; Enter does nothing yet
    WAITING_FOR_ANSWER,   // the shape has arrived; Enter checks the answer
    JUMPING,              // jumping over the shape; typing is ignored
    BETWEEN_OBSTACLES,    // 2 s run before the next shape
    FALLING,              // 3rd wrong answer: the ground breaks
    PAUSED,               // overlay with Resume, Restart and Home
    LEVEL_FINISHED,       // shows time and score, then Next level
    GAME_OVER,            // shows Restart and Home
    CONGRATULATIONS;      // finished level 5

    /** True while a level is being played: Pause works and time moves only in these states. */
    public boolean isPlaying() {
        return switch (this) {
            case RUNNING, OBSTACLE_APPROACHING, WAITING_FOR_ANSWER,
                 JUMPING, BETWEEN_OBSTACLES, FALLING -> true;
            default -> false;
        };
    }
}
