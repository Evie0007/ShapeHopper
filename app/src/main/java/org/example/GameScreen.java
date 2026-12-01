package org.example;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

import javafx.animation.AnimationTimer;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * The playing screen: info bar on top, the track in the middle, the answer box at the bottom.
 *
 * This class only draws the game and passes the player's actions to the GameEngine;
 * all the rules live in the engine. About 60 times a second the game loop moves time
 * forward in the engine (tick) and redraws the screen from the engine's state (render).
 */
public class GameScreen {

    // Where things sit, as fractions of the play area's width or height (0.5 = middle)
    private static final double TRACK_Y = 0.7;
    private static final double CHARACTER_X = 0.25;
    private static final double SHAPE_START_X = 1.05; // just off the right edge
    private static final double SHAPE_STOP_X = 0.42;  // where it waits in front of the character
    private static final double SHAPE_END_X = 0.08;   // where it has moved to after the jump
    private static final double JUMP_HEIGHT = 150;    // pixels

    private final Stage stage;
    private final GameEngine engine = new GameEngine(new Random());
    private final ScoreHistory history = ScoreHistory.forCurrentUser();
    private AnimationTimer gameLoop;
    private double runTime; // seconds of play, for the little running bob

    // Parts of the screen that change while playing
    private StackPane root;
    private Label levelLabel;
    private Label scoreLabel;
    private Label timeLabel;
    private Label progressLabel;
    private Label hintLabel;
    private Label startMessage;
    private TextField answerInput;
    private Pane playArea;
    private Group character;
    private final Group shapeHolder = new Group(); // holds the drawing of the current shape
    private final Group cracks = new Group();
    private ShapeInfo drawnShape;                   // which shape shapeHolder is showing
    private TranslateTransition hoverAnimation;

    // Overlays
    private VBox pauseMenu;
    private VBox endPanel;
    private Label endTitle;
    private Label endInfo;
    private Button nextLevelButton;
    private Button endRestartButton;

    public GameScreen(Stage stage) {
        this.stage = stage;
    }

    public Parent build() {
        BorderPane layout = new BorderPane();
        layout.setTop(createTopBar());
        layout.setCenter(createPlayArea());
        layout.setBottom(createBottomBar());

        pauseMenu = createPauseMenu();
        endPanel = createEndPanel();
        root = new StackPane(layout, pauseMenu, endPanel); // later layers sit on top

        // A filter sees every key press on this screen before the controls do
        root.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKey);
        engine.setListener(createListener());
        startGameLoop();

        // Focus the screen, not the answer box, so Space starts the game instead of typing a space
        Platform.runLater(root::requestFocus);
        return root;
    }

    // ===================== Top: level, title, score, time, progress =====================

    private BorderPane createTopBar() {
        levelLabel = hudLabel();
        scoreLabel = hudLabel();
        timeLabel = hudLabel();
        progressLabel = hudLabel();
        Label titleLabel = new Label("ShapeHopper");
        titleLabel.setId("game-title");

        HBox right = new HBox(28, scoreLabel, timeLabel, progressLabel);
        right.setAlignment(Pos.CENTER_RIGHT);

        BorderPane topBar = new BorderPane();
        topBar.setLeft(levelLabel);
        topBar.setCenter(titleLabel);
        topBar.setRight(right);
        topBar.setPadding(new Insets(20, 40, 20, 40));
        return topBar;
    }

    private Label hudLabel() {
        Label label = new Label();
        label.getStyleClass().add("hud-label");
        return label;
    }

    // ===================== Center: track, character, shape =====================

    private StackPane createPlayArea() {
        playArea = new Pane();
        playArea.setMinSize(0, 0);

        // Hide anything outside the play area (the character falling through the ground)
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(playArea.widthProperty());
        clip.heightProperty().bind(playArea.heightProperty());
        playArea.setClip(clip);

        Line track = new Line();
        Theme.sketch(track);
        track.startXProperty().bind(playArea.widthProperty().multiply(0.08));
        track.endXProperty().bind(playArea.widthProperty().multiply(0.92));
        track.startYProperty().bind(playArea.heightProperty().multiply(TRACK_Y));
        track.endYProperty().bind(playArea.heightProperty().multiply(TRACK_Y));

        Polyline divider = new Polyline();
        Theme.sketch(divider);
        playArea.widthProperty().addListener(e -> drawWave(divider, playArea));
        playArea.heightProperty().addListener(e -> drawWave(divider, playArea));

        character = createCharacter();
        character.layoutXProperty().bind(playArea.widthProperty().multiply(CHARACTER_X));
        character.layoutYProperty().bind(playArea.heightProperty().multiply(TRACK_Y));
        shapeHolder.layoutYProperty().bind(playArea.heightProperty().multiply(TRACK_Y)); // x moves in render()

        playArea.getChildren().addAll(track, divider, cracks, shapeHolder, character);

        startMessage = new Label("Press Space to start");
        startMessage.getStyleClass().add("start-message");
        startMessage.setMouseTransparent(true);

        return new StackPane(playArea, startMessage); // the message sits in the middle, over the track
    }

    /** Shapes are drawn around their center, so lift them about 50px to clear the track. */
    private void startHovering(Node shape) {
        hoverAnimation = new TranslateTransition(Duration.seconds(1.5), shape);
        hoverAnimation.setFromY(-50);
        hoverAnimation.setToY(-65);
        hoverAnimation.setAutoReverse(true);
        hoverAnimation.setCycleCount(Animation.INDEFINITE);
        hoverAnimation.setInterpolator(Interpolator.EASE_BOTH);
        hoverAnimation.play();
    }

    /** Stick figure with its feet at (0, 0). */
    private Group createCharacter() {
        return new Group(
                Theme.sketch(new Circle(0, -70, 12)),     // head
                Theme.sketch(new Line(0, -58, 0, -25)),   // body
                Theme.sketch(new Line(0, -48, -16, -35)), // left arm
                Theme.sketch(new Line(0, -48, 16, -38)),  // right arm
                Theme.sketch(new Line(0, -25, -12, 0)),   // left leg
                Theme.sketch(new Line(0, -25, 12, 0)));   // right leg
    }

    /** Wavy line along the bottom of the play area. */
    private void drawWave(Polyline wave, Pane pane) {
        double baseY = pane.getHeight() - 15;
        wave.getPoints().clear();
        for (double x = 0; x <= pane.getWidth(); x += 8) {
            double y = baseY + Math.sin(x / 90) * 7 + Math.sin(x / 35) * 2;
            wave.getPoints().addAll(x, y);
        }
    }

    /** A zigzag crack in the track near the character; the 2nd one is bigger. */
    private void addCrack(int wrongCount) {
        double size = 14 * wrongCount;
        Polyline crack = new Polyline(-size, 0, -size / 3, size * 0.6, size / 4, size * 0.2, size, size);
        Theme.sketch(crack);
        crack.layoutXProperty().bind(playArea.widthProperty().multiply(CHARACTER_X + 0.04 * wrongCount));
        crack.layoutYProperty().bind(playArea.heightProperty().multiply(TRACK_Y));
        cracks.getChildren().add(crack);
    }

    // ===================== Bottom: pause, answer box, hint =====================

    private BorderPane createBottomBar() {
        answerInput = new TextField();
        answerInput.setPromptText("Type the shape's name...");
        answerInput.getStyleClass().add("answer-input");
        HBox.setHgrow(answerInput, Priority.ALWAYS); // box takes the extra width

        Button submitButton = new Button();
        submitButton.setGraphic(checkMark());
        submitButton.getStyleClass().add("submit-button");
        submitButton.setMaxHeight(Double.MAX_VALUE); // same height as the box
        submitButton.setFocusTraversable(false);     // clicking it shouldn't take focus from the box

        // The hint appears here by itself after the 2nd wrong answer (see GameEngine)
        hintLabel = new Label();
        hintLabel.getStyleClass().add("hint-label");
        hintLabel.setMinHeight(24); // keep the space even when empty, so nothing jumps around

        Button pauseButton = new Button("II");
        pauseButton.getStyleClass().add("pause-button");
        pauseButton.setFocusTraversable(false);

        answerInput.setOnAction(e -> submitAnswer());  // Enter key
        submitButton.setOnAction(e -> submitAnswer()); // ✓ button
        pauseButton.setOnAction(e -> pause());

        HBox inputRow = new HBox(answerInput, submitButton);
        VBox inputArea = new VBox(6, inputRow, hintLabel);
        inputArea.setAlignment(Pos.CENTER_RIGHT);
        inputArea.setMaxWidth(460);

        BorderPane bottomBar = new BorderPane();
        bottomBar.setCenter(inputArea);
        bottomBar.setLeft(pauseButton);
        BorderPane.setAlignment(pauseButton, Pos.BOTTOM_LEFT);
        bottomBar.setPadding(new Insets(20, 40, 30, 40));
        return bottomBar;
    }

    private Node checkMark() {
        Polyline check = new Polyline(0, 8, 6, 14, 16, 0);
        check.getStyleClass().add("check-icon");
        return check;
    }

    // ===================== Overlays: pause menu and end panel =====================

    private VBox createPauseMenu() {
        Label pausedLabel = new Label("Paused");
        pausedLabel.getStyleClass().add("overlay-title");

        VBox menu = new VBox(14, pausedLabel,
                menuButton("Resume", this::resume),
                menuButton("Restart", this::restart),
                menuButton("Home", this::goHome));
        menu.setAlignment(Pos.CENTER);
        menu.getStyleClass().add("pause-overlay");
        menu.setVisible(false);
        return menu;
    }

    /** One panel for Level finished, Game over and Congratulations; showEndPanel fills it in. */
    private VBox createEndPanel() {
        endTitle = new Label();
        endTitle.getStyleClass().add("overlay-title");
        endInfo = new Label();
        endInfo.getStyleClass().add("overlay-info");
        endInfo.setTextAlignment(TextAlignment.CENTER); // the Congratulations text has several lines

        nextLevelButton = menuButton("Next level", engine::nextLevel);
        endRestartButton = menuButton("Restart", this::restart);

        VBox panel = new VBox(14, endTitle, endInfo, nextLevelButton, endRestartButton,
                menuButton("Home", this::goHome));
        panel.setAlignment(Pos.CENTER);
        panel.getStyleClass().add("pause-overlay");
        panel.setVisible(false);
        return panel;
    }

    private Button menuButton(String text, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add("menu-button");
        button.setFocusTraversable(false); // so Space never presses a button by accident
        button.setOnAction(e -> action.run());
        return button;
    }

    /** Fills in the end panel. Which buttons show follows the transition table. */
    private void showEndPanel(GameState from, GameState to) {
        int score = engine.score();
        switch (to) {
            case LEVEL_FINISHED -> {
                double timeUsed = GameEngine.LEVEL_TIME - engine.timeLeft();
                endTitle.setText("Level " + engine.level() + " done!");
                endInfo.setText("Time: " + formatTime(timeUsed) + "     Score: " + score);
            }
            case GAME_OVER -> {
                endTitle.setText("Game over");
                String reason = (from == GameState.FALLING) ? "The ground broke!" : "Time's up!";
                endInfo.setText(reason + "     Score: " + score);
            }
            case CONGRATULATIONS -> {
                endTitle.setText("Congratulations!");
                endInfo.setText("You finished all 5 levels.     Final score: " + score
                        + "\n" + historySummary(score));
            }
            default -> { }
        }
        showIf(nextLevelButton, to == GameState.LEVEL_FINISHED);
        showIf(endRestartButton, to == GameState.GAME_OVER);
    }

    /** Adds the finished game to the history file. A failed save is reported but doesn't stop the game. */
    private void saveResult() {
        try {
            history.save(engine.toResult(LocalDateTime.now().withSecond(0).withNano(0)));
        } catch (IOException e) {
            System.err.println("Could not save the score: " + e.getMessage());
        }
    }

    /** The score history for the Congratulations screen, e.g. "New best score!  Games played: 4". */
    private String historySummary(int score) {
        try {
            List<GameResult> results = history.load();
            int best = ScoreHistory.highestScore(results);
            String bestText = (score >= best) ? "New best score!" : "Best ever: " + best;
            String recent = ScoreHistory.mostRecent(results, 3).stream()
                    .map(r -> r.score() + " pts")
                    .collect(Collectors.joining(",  "));
            return bestText + "     Games played: " + results.size() + "\nLatest games: " + recent;
        } catch (IOException e) {
            return "(Score history could not be loaded.)";
        }
    }

    /** Shows or hides a node, and frees its space in the layout when hidden. */
    private void showIf(Node node, boolean show) {
        node.setVisible(show);
        node.setManaged(show);
    }

    // ===================== Player actions → engine =====================

    private void handleKey(KeyEvent e) {
        if (e.getCode() == KeyCode.SPACE && engine.state() == GameState.WAITING_TO_START) {
            engine.start();
            e.consume(); // the Space has been used; don't type it anywhere
        } else if (e.getCode() == KeyCode.ESCAPE) {
            if (engine.state() == GameState.PAUSED) {
                resume();
            } else {
                pause();
            }
            e.consume();
        }
    }

    private void submitAnswer() {
        AnswerResult result = engine.submit(answerInput.getText());
        switch (result) {
            case CORRECT -> answerInput.clear();
            case WRONG -> answerInput.selectAll(); // typing replaces the wrong answer
            case IGNORED -> { }                    // keep the text, e.g. the shape hasn't arrived yet
        }
    }

    private void pause() {
        engine.pause();
        if (engine.state() == GameState.PAUSED && hoverAnimation != null) {
            hoverAnimation.pause(); // freeze the shape too
        }
    }

    private void resume() {
        if (engine.state() != GameState.PAUSED) {
            return;
        }
        engine.resume();
        if (hoverAnimation != null) {
            hoverAnimation.play();
        }
        answerInput.setDisable(false);
        answerInput.requestFocus();
    }

    private void restart() {
        engine.restart();
        cracks.getChildren().clear();
        answerInput.clear();
        if (hoverAnimation != null) {
            hoverAnimation.play();
        }
        root.requestFocus(); // so the next Space starts the game
    }

    private void goHome() {
        gameLoop.stop(); // don't leave the loop and animation running after leaving the screen
        if (hoverAnimation != null) {
            hoverAnimation.stop();
        }
        Navigator.showMenu(stage);
    }

    // ===================== Engine → screen =====================

    /** The one-off events the engine tells us about. Everything else is read in render(). */
    private GameListener createListener() {
        return new GameListener() {
            @Override
            public void stateChanged(GameState from, GameState to) {
                if (to == GameState.RUNNING) {       // a level is starting
                    cracks.getChildren().clear();
                    answerInput.clear();
                    answerInput.setDisable(false);
                    answerInput.requestFocus();      // ready to type
                }
                if (to == GameState.GAME_OVER || to == GameState.CONGRATULATIONS) {
                    saveResult(); // before showEndPanel, so the history it shows includes this game
                }
                if (to == GameState.LEVEL_FINISHED || to == GameState.GAME_OVER
                        || to == GameState.CONGRATULATIONS) {
                    showEndPanel(from, to);
                }
            }

            @Override
            public void groundCracked(int wrongCount) {
                addCrack(wrongCount);
            }
        };
    }

    // ===================== Game loop =====================

    private void startGameLoop() {
        gameLoop = new AnimationTimer() {
            private long lastFrame = 0;

            @Override
            public void handle(long now) { // called about 60 times a second; now is in nanoseconds
                if (lastFrame > 0) {
                    // Seconds since the last frame, capped so a hiccup doesn't skip half a jump
                    double seconds = Math.min((now - lastFrame) / 1_000_000_000.0, 0.1);
                    engine.tick(seconds);
                    runTime += seconds;
                }
                lastFrame = now;
                render();
            }
        };
        gameLoop.start();
    }

    /** Redraws the screen from the engine. The engine is the only place the game's state is kept. */
    private void render() {
        GameState state = engine.state();

        // Labels
        levelLabel.setText("Level " + engine.level());
        scoreLabel.setText("Score " + engine.score());
        timeLabel.setText(formatTime(engine.timeLeft()));
        progressLabel.setText(engine.shapeNumber() + "/" + ShapeCatalog.SHAPES_PER_LEVEL);
        hintLabel.setText(engine.hint() == null ? "" : "Hint: " + engine.hint());

        // Which layers show
        startMessage.setVisible(state == GameState.WAITING_TO_START);
        pauseMenu.setVisible(state == GameState.PAUSED);
        endPanel.setVisible(state == GameState.LEVEL_FINISHED || state == GameState.GAME_OVER
                || state == GameState.CONGRATULATIONS);
        answerInput.setDisable(!state.isPlaying());

        if (state == GameState.PAUSED) {
            return; // leave everything where it was
        }

        double width = playArea.getWidth();
        double height = playArea.getHeight();
        double progress = engine.stateProgress(); // 0 to 1 through the current timed state

        // The shape: slides in, waits, then moves left under the jumping character
        boolean shapeOnScreen = state == GameState.OBSTACLE_APPROACHING || state == GameState.WAITING_FOR_ANSWER
                || state == GameState.JUMPING || state == GameState.FALLING;
        shapeHolder.setVisible(shapeOnScreen);
        if (shapeOnScreen) {
            updateShapeDrawing();
            double x = switch (state) {
                case OBSTACLE_APPROACHING -> between(SHAPE_START_X, SHAPE_STOP_X, progress);
                case JUMPING -> between(SHAPE_STOP_X, SHAPE_END_X, progress);
                default -> SHAPE_STOP_X;
            };
            shapeHolder.setLayoutX(width * x);
        }

        // The character: jumps in an arc, falls faster and faster, or bobs while running
        double y = switch (state) {
            case JUMPING -> -Math.sin(Math.PI * progress) * JUMP_HEIGHT;
            case FALLING -> progress * progress * height;
            case RUNNING, BETWEEN_OBSTACLES -> -Math.abs(Math.sin(runTime * 10)) * 4;
            default -> 0;
        };
        character.setTranslateY(y);
    }

    /** Swaps in the drawing for the engine's current shape when it changes. */
    private void updateShapeDrawing() {
        ShapeInfo shape = engine.currentShape();
        if (shape == drawnShape) {
            return; // already showing it
        }
        drawnShape = shape;
        if (hoverAnimation != null) {
            hoverAnimation.stop();
        }
        Node drawing = ShapeLibrary.draw(shape.name());
        shapeHolder.getChildren().setAll(drawing);
        startHovering(drawing);
    }

    /** The point a fraction of the way from start to end, e.g. between(0, 10, 0.3) is 3. */
    private static double between(double start, double end, double fraction) {
        return start + (end - start) * fraction;
    }

    /** 75.2 seconds → "1:16" (rounded up, so the clock shows 0:00 only when time is really up). */
    private static String formatTime(double seconds) {
        int whole = (int) Math.ceil(seconds);
        return String.format("%d:%02d", whole / 60, whole % 60);
    }
}
