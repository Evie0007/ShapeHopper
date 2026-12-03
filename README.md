<div align="center">

# 🔺 ShapeHopper

**Learn shape names by game.**

### CS 152 Programming Paradigms · San José State University · Fall 2026

**[▶ Play it in your browser](https://evie0007.github.io/ShapeHopper/)**

</div>

---

## About the project

Learning shape names is easier when it feels like a game. ShapeHopper is a
side-scrolling typing game: a stick figure runs along a track, shapes slide in
front of it, and you type each shape's name to jump over it.

How a game goes:

1. **Start running** — press Space, and the character runs toward the first
   shape.
2. **Name the shape** — when the shape stops in front of you, type its name and
   press Enter.
3. **Jump or crack** — a right answer jumps over the shape. A wrong answer
   cracks the ground, and the same shape stays until you get it.
4. **Finish the level** — pass 4 shapes within 2 minutes. Finish all 5 levels
   to win.

**The rules:**

- **Points:** +10 for each shape. 3 right in a row gets +10 bonus, and a 4th
  in a row gets +20 more. A wrong answer resets the streak.
- **Hints:** after your 2nd wrong answer in a level, a hint appears.
- **Game over:** 3 wrong answers in a level, or the 2-minute clock runs out.
- **Shapes:** 25 shapes over 5 levels, from circles and squares up to
  heptagons and chevrons. Each level picks 4 of its 5 shapes at random.

Press **Esc** anytime to pause. Capital letters and extra spaces don't matter.

### Our team

- Vy (Evie) Ho, Computer Science (San Jose State University)
- Keyi Tan (San Jose State University)

## Screenshots

| Main menu | Playing |
|---|---|
| ![Main menu](docs/screenshots/menu.png) | ![Playing](docs/screenshots/gameplay.png) |
| **Shape Gallery** | **History** |
| ![Shape Gallery](docs/screenshots/gallery.png) | ![History](docs/screenshots/history.png) |

## How it's built

The game has two parts: an **engine** that knows all the rules and keeps the
score, and a **UI** that draws the screens and passes along what the player
does. The engine has no window of its own, so it can be tested by itself.

```mermaid
flowchart LR
    P[Player] --> UI
    UI[UI<br/>JavaFX screens] -- "key presses, answers,<br/>60 ticks a second" --> E[Engine<br/>rules and score]
    E -- "jump, crack, hint,<br/>state changes" --> UI
    UI --> H[(Score history<br/>text file)]
```

### Folders

```
app/src/main/java/org/example/   the code: engine (GameEngine, ShapeCatalog...) and screens
app/src/main/resources/          style.css: colors, fonts, buttons
app/src/test/java/org/example/   53 tests for the engine
docs/                            the web version, served by GitHub Pages
```

### The web version

Browsers can't run JavaFX, so `docs/` has a copy of the game in HTML,
CSS and JavaScript for the [browser link](https://evie0007.github.io/ShapeHopper/).
Each JavaScript file matches a Java class (`engine.js` is `GameEngine`,
`scenery.js` is `Scenery`, and so on) and follows the same rules. Scores are
saved in the browser instead of a file. When you change a rule in the Java
code, change it in `docs/js/` too.

To try the web version on your own computer:

```bash
cd docs
python3 -m http.server 8000   # then open http://localhost:8000
```

### What happens during a level

The engine is a state machine. Each answer or bit of time passing moves the
game to its next state.

```mermaid
stateDiagram-v2
    [*] --> WaitingToStart
    WaitingToStart --> Running: Space
    Running --> ShapeSlidingIn: after 3 s
    ShapeSlidingIn --> WaitingForAnswer: shape arrives
    WaitingForAnswer --> WaitingForAnswer: wrong (ground cracks)
    WaitingForAnswer --> Jumping: right
    WaitingForAnswer --> Falling: 3rd wrong
    Jumping --> ShapeSlidingIn: more shapes left (2 s run)
    Jumping --> LevelFinished: 4th shape
    Jumping --> Congratulations: 4th shape of level 5
    LevelFinished --> Running: next level
    Falling --> GameOver
    GameOver --> [*]
    Congratulations --> [*]
```

If the clock runs out in any of these states, the game is over. Pausing
freezes everything, and resuming picks up exactly where you stopped, even in
the middle of a jump.

### Programming paradigms

| Paradigm | Where it shows up |
|---|---|
| Object-oriented | One class per screen; `ShapeInfo` and `GameResult` records; the `GameListener` interface |
| Functional | Streams in `ShapeCatalog` and `ScoreHistory`; lambdas for every button and key |
| Event-driven | Key presses, clicks, and the game loop that runs 60 times a second |
| Rule-based | Each game rule is its own condition in `GameEngine` |
| State machine | The `GameState` enum and its transitions, shown above |

## What we used

| Part | Tools |
|---|---|
| Language | Java 21 |
| Screens and animation | JavaFX 21, styled with CSS |
| Build | Gradle 9 (Kotlin DSL) |
| Tests | JUnit 6 |
| Saving scores | A text file in your home folder (`~/.shapehopper/history.txt`) |

## How to run it

You'll need **Git** and a **JDK 17 or newer** (Java). Gradle, JavaFX and
Java 21 download automatically the first time, so the first run takes a few
minutes.

```bash
git clone https://github.com/Evie0007/ShapeHopper.git
cd ShapeHopper
./gradlew run          # on Windows: .\gradlew run
```

To run the tests:

```bash
./gradlew test         # on Windows: .\gradlew test
```

Start the game with `gradlew run`, not your editor's Run button. The Run
button doesn't load JavaFX, so the game won't open.

---

Made by Evie Ho and Keyi Tan for CS 152 · San José State University · Fall 2026
