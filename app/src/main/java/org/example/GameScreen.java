package org.example;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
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
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * The playing screen: info bar on top, the track in the middle, the answer box at the bottom.
 *
 * This class only draws the game and passes the player's actions to the GameEngine;
 * all the rules live in the engine. About 60 times a second the game loop moves time
 * forward in the engine (tick) and redraws the screen from the engine's state (render).
 *
 * The character never moves left or right. Instead the world scrolls past it:
 * the shapes, the ground and the background all move left together while it runs.
 */
public class GameScreen {

    // Where things sit, as fractions of the play area's width or height (0.5 = middle)
    private static final double TRACK_Y = Scenery.GROUND_LINE; // the top of the drawn ground
    private static final double CHARACTER_X = 0.25;
    private static final double SHAPE_START_X = 1.05; // just off the right edge
    private static final double SHAPE_STOP_X = 0.36;  // where it waits in front of the character

    // How fast the world scrolls, in play-area widths per second. Worked out from the slide-in,
    // so the shape, the ground and the background all move at exactly the same speed.
    private static final double WORLD_SPEED = (SHAPE_START_X - SHAPE_STOP_X) / GameEngine.SLIDE_IN_TIME;

    private static final double JUMP_HEIGHT = 150;   // pixels
    private static final double STRIDE_SPEED = 12;   // how fast the legs swing while running
    private static final double POSE_SMOOTHING = 18; // how quickly limbs move to a new pose (higher = snappier)
    private static final double HOLE_WIDTH = 100;    // pixels, when the ground breaks

    // A pose is 8 numbers in radians. The first 4 are where each thigh / upper arm points, measured
    // from straight down (negative = backwards, to the left; the character faces right).
    // The last 4 are how much each knee and elbow bends. Knees bend backwards, elbows forwards.
    //                                  left leg, right leg, left arm, right arm, l knee, r knee, l elbow, r elbow
    private static final double[] STANDING_POSE = {-0.12, 0.12, -0.25, 0.25,   0.05, 0.05,   0.2, 0.2};
    private static final double[] JUMPING_POSE  = {0.9, 0.5, -2.5, 2.3,        1.9, 1.6,     0.3, 0.3}; // knees up, arms up
    private static final double[] FALLING_POSE  = {-0.3, 0.3, -2.6, 2.6,       0.3, 0.3,     0.2, 0.2}; // arms flung up

    // Sizes of the body parts, in pixels. The feet are at y = 0 and up is negative.
    private static final double HIP_Y = -30;
    private static final double SHOULDER_Y = -54;
    private static final double THIGH = 16;
    private static final double SHIN = 14;
    private static final double UPPER_ARM = 14;
    private static final double FOREARM = 13;

    private final Stage stage;
    private final GameEngine engine = new GameEngine(new Random());
    private final ScoreHistory history = ScoreHistory.forCurrentUser();
    private AnimationTimer gameLoop;
    private double runTime;        // seconds spent running, for the stride
    private double scrollDistance; // pixels the world has scrolled so far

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
    private final Scenery scenery = new Scenery();
    private final Group shapeHolder = new Group(); // holds the drawing of the current shape
    private final Group cracks = new Group();
    private final Rectangle hole = new Rectangle(); // the gap in the ground after the 3rd wrong answer
    private final Ellipse characterGroundShadow = groundShadow();
    private final Ellipse shapeGroundShadow = groundShadow();
    private ShapeInfo drawnShape;                    // which shape shapeHolder is showing
    private Color shapeColour;                       // the soft colour it is filled with
    private final Random random = new Random();
    private TranslateTransition hoverAnimation;

    // The character and its moving limbs
    private Group character;
    private Polyline leftLeg;
    private Polyline rightLeg;
    private Polyline leftArm;
    private Polyline rightArm;
    private final double[] limbAngles = STANDING_POSE.clone(); // where the limbs are right now

    // Overlays
    private VBox pauseMenu;
    private StackPane howToPlay;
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
        // Sky colour and paper texture behind the top bar, matching the play area below it
        layout.setBackground(new Background(
                List.of(new BackgroundFill(Scenery.SKY_TOP, null, null)),
                List.of(new BackgroundImage(Scenery.paperTexture(), BackgroundRepeat.REPEAT,
                        BackgroundRepeat.REPEAT, BackgroundPosition.DEFAULT, BackgroundSize.DEFAULT))));

        pauseMenu = createPauseMenu();
        endPanel = createEndPanel();
        howToPlay = createHowToPlay(); // shown first, every time the game screen opens
        root = new StackPane(layout, pauseMenu, endPanel, howToPlay); // later layers sit on top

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

    // ===================== Center: background, track, character, shape =====================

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
        track.setStartX(0); // the full width: the ground carries on past both edges as the world scrolls
        track.endXProperty().bind(playArea.widthProperty());
        track.startYProperty().bind(playArea.heightProperty().multiply(TRACK_Y));
        track.endYProperty().bind(playArea.heightProperty().multiply(TRACK_Y));

        // Refit the background whenever the window changes size
        playArea.widthProperty().addListener(e -> scenery.resize(playArea.getWidth(), playArea.getHeight()));
        playArea.heightProperty().addListener(e -> scenery.resize(playArea.getWidth(), playArea.getHeight()));

        hole.setFill(Color.web("#4a3a3b")); // a dark pit in the ground
        hole.setVisible(false);

        character = createCharacter();
        character.layoutXProperty().bind(playArea.widthProperty().multiply(CHARACTER_X));
        character.layoutYProperty().bind(playArea.heightProperty().multiply(TRACK_Y));
        shapeHolder.layoutYProperty().bind(playArea.heightProperty().multiply(TRACK_Y)); // x moves in render()

        shapeHolder.setEffect(shadow());

        // Back to front: background, ground, cracks, hole, shadows on the ground, shape, character
        playArea.getChildren().addAll(scenery.node(), track, cracks, hole,
                shapeGroundShadow, characterGroundShadow, shapeHolder, character);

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

    /**
     * Stick figure with its feet at (0, 0), facing right. Each arm and leg has two parts
     * (thigh + shin, upper arm + forearm), so knees and elbows bend while it runs and jumps.
     * The limbs are kept in fields so render() can move them.
     * It is drawn bolder than the background (thick lines, a solid body, a white head with an eye)
     * and casts a soft shadow, so it stands out from the scenery.
     */
    private Group createCharacter() {
        leftLeg = limb();
        rightLeg = limb();
        leftArm = limb();
        rightArm = limb();

        Line body = new Line(0, SHOULDER_Y - 4, 0, HIP_Y - 1); // a thick rounded body
        body.setStroke(Color.BLACK);
        body.setStrokeWidth(10);
        body.setStrokeLineCap(StrokeLineCap.ROUND);

        Circle head = new Circle(0, -72, 11, Color.WHITE);
        head.setStroke(Color.BLACK);
        head.setStrokeWidth(3.5);
        Circle eye = new Circle(4.5, -73, 2, Color.BLACK); // looking the way it runs

        // The far arm and leg go behind the body, the near ones in front
        Group figure = new Group(leftArm, leftLeg, body, rightLeg, rightArm, head, eye);
        figure.setEffect(shadow());
        applyPose();
        return figure;
    }

    /** One thick black limb: three points (shoulder or hip, elbow or knee, hand or foot). applyPose() places them. */
    private static Polyline limb() {
        Polyline line = new Polyline(0, 0, 0, 0, 0, 0);
        line.setStroke(Color.BLACK);
        line.setStrokeWidth(5);
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        line.setStrokeLineJoin(StrokeLineJoin.ROUND);
        return line;
    }

    /** A soft shadow down and to the right, used on the character and the shapes. */
    private static DropShadow shadow() {
        return new DropShadow(BlurType.GAUSSIAN, Color.rgb(0, 0, 0, 0.35), 8, 0, 3, 4);
    }

    /** A dark oval on the ground under something, to show where it is when it jumps or hovers. */
    private static Ellipse groundShadow() {
        Ellipse ellipse = new Ellipse(0, 0, 20, 5);
        ellipse.setFill(Color.rgb(0, 0, 0, 0.25));
        ellipse.setEffect(new GaussianBlur(3));
        ellipse.setMouseTransparent(true);
        return ellipse;
    }

    // ===================== Cracks =====================

    /**
     * A crack opens in the ground under the character: it draws itself in a quarter of a second
     * and the play area shakes. The 2nd crack is bigger. Cracks belong to the ground, so they
     * scroll away with it once the character runs on.
     */
    private void addCrack(int wrongCount) {
        double s = 22 + 12 * wrongCount; // size
        //                     the main crack going down, zig-zagging      then a small branch to the left
        Polyline crack = new Polyline(0, 0, -s * 0.3, s * 0.4, s * 0.1, s * 0.65, -s * 0.15, s,
                                      s * 0.1, s * 0.65, -s * 0.3, s * 0.4, -s * 0.75, s * 0.55);
        Theme.sketch(crack);
        // Remember where on the ground it is (in world pixels), so render() can scroll it
        double offset = playArea.getWidth() * (0.02 + 0.05 * (wrongCount - 1));
        crack.setUserData(scrollDistance + playArea.getWidth() * CHARACTER_X + offset);
        cracks.getChildren().add(crack);

        // "Draw" the line: a dash as long as the whole crack, slid from hidden to fully shown
        double length = lengthOf(crack);
        crack.getStrokeDashArray().setAll(length, length);
        crack.setStrokeDashOffset(length);
        new Timeline(new KeyFrame(Duration.seconds(0.25),
                new KeyValue(crack.strokeDashOffsetProperty(), 0, Interpolator.EASE_OUT))).play();

        shake(6);
    }

    /** Total length of all the line pieces in a polyline. */
    private static double lengthOf(Polyline line) {
        List<Double> p = line.getPoints();
        double total = 0;
        for (int i = 2; i < p.size(); i += 2) {
            total += Math.hypot(p.get(i) - p.get(i - 2), p.get(i + 1) - p.get(i - 1));
        }
        return total;
    }

    /** Wobbles the play area left and right, getting smaller each time. */
    private void shake(double strength) {
        Timeline shake = new Timeline();
        double[] moves = {-1, 0.8, -0.5, 0.3, 0}; // fractions of the strength
        for (int i = 0; i < moves.length; i++) {
            shake.getKeyFrames().add(new KeyFrame(Duration.seconds(0.05 * (i + 1)),
                    new KeyValue(playArea.translateXProperty(), moves[i] * strength)));
        }
        shake.play();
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
        inputArea.setMaxWidth(600);

        BorderPane bottomBar = new BorderPane();
        bottomBar.setCenter(inputArea);
        bottomBar.setLeft(pauseButton);
        BorderPane.setAlignment(pauseButton, Pos.BOTTOM_LEFT);
        bottomBar.setPadding(new Insets(20, 40, 30, 40));
        bottomBar.getStyleClass().add("ground-bar");
        // The same brown and paper texture as the dirt, so the ground carries on under the answer box
        bottomBar.setBackground(new Background(
                List.of(new BackgroundFill(Scenery.GROUND, null, null)),
                List.of(new BackgroundImage(Scenery.paperTexture(), BackgroundRepeat.REPEAT,
                        BackgroundRepeat.REPEAT, BackgroundPosition.DEFAULT, BackgroundSize.DEFAULT))));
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

    /** The "How to play" pop-up: a short list of the rules, closed with the button, Space, Enter or Esc. */
    private StackPane createHowToPlay() {
        Label title = new Label("How to play");
        title.getStyleClass().add("details-title");

        VBox steps = new VBox(10,
                howToStep("1.  Press Space to start running."),
                howToStep("2.  A shape slides in and stops in front of you. Type its name and press Enter to jump over it."),
                howToStep("3.  Each shape is worth 10 points. Get 3 in a row for +10 bonus, and 4 in a row for +20 more."),
                howToStep("4.  A wrong answer cracks the ground. After 2 wrong answers you get a hint. The 3rd one and you fall!"),
                howToStep("5.  Get past 4 shapes in 2 minutes to finish a level. Finish all 5 levels to win."),
                howToStep("Press Esc any time to pause."));

        Button go = menuButton("Let's go!", this::closeHowToPlay);

        VBox card = new VBox(18, title, steps, go);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("details-card");
        card.setMaxSize(640, Region.USE_PREF_SIZE);

        StackPane overlay = new StackPane(card);
        overlay.getStyleClass().add("pause-overlay");
        return overlay;
    }

    private Label howToStep(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("how-to-text");
        label.setWrapText(true);
        return label;
    }

    private void closeHowToPlay() {
        howToPlay.setVisible(false);
        root.requestFocus(); // so the next Space starts the game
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
        if (howToPlay.isVisible()) {
            // While the pop-up is open, Space, Enter or Esc only closes it (so Space doesn't start the game yet)
            if (e.getCode() == KeyCode.SPACE || e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.ESCAPE) {
                closeHowToPlay();
                e.consume();
            }
            return;
        }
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
        if (engine.state() == GameState.WAITING_TO_START) {
            root.requestFocus(); // paused before starting: focus the screen so Space starts the game
        } else {
            answerInput.setDisable(false);
            answerInput.requestFocus();
        }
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
                if (to == GameState.FALLING) {
                    shake(10);                       // a bigger shake as the ground gives way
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
                double seconds = 0;
                if (lastFrame > 0) {
                    // Seconds since the last frame, capped so a hiccup doesn't skip half a jump
                    seconds = Math.min((now - lastFrame) / 1_000_000_000.0, 0.1);
                    engine.tick(seconds);
                    if (isWorldMoving(engine.state())) {
                        runTime += seconds;
                        scrollDistance += seconds * WORLD_SPEED * playArea.getWidth();
                    }
                }
                lastFrame = now;
                render(seconds);
            }
        };
        gameLoop.start();
    }

    /** The world scrolls while the character runs or jumps, and stops while it waits for an answer. */
    private static boolean isWorldMoving(GameState state) {
        return state == GameState.RUNNING || state == GameState.OBSTACLE_APPROACHING
                || state == GameState.JUMPING || state == GameState.BETWEEN_OBSTACLES;
    }

    /**
     * Redraws the screen from the engine. The engine is the only place the game's state is kept.
     * `seconds` is the time since the last frame, used to move the limbs smoothly.
     */
    private void render(double seconds) {
        GameState state = engine.state();

        // Labels
        levelLabel.setText("Level " + engine.level());
        scoreLabel.setText("Score " + engine.score());
        timeLabel.setText(formatTime(engine.timeLeft()));
        progressLabel.setText(engine.shapeNumber() + "/" + ShapeCatalog.SHAPES_PER_LEVEL);
        hintLabel.setText(engine.hint() == null ? "" : "Hint: " + engine.hint());

        // Which layers show
        startMessage.setVisible(state == GameState.WAITING_TO_START && !howToPlay.isVisible());
        pauseMenu.setVisible(state == GameState.PAUSED);
        endPanel.setVisible(state == GameState.LEVEL_FINISHED || state == GameState.GAME_OVER
                || state == GameState.CONGRATULATIONS);
        answerInput.setDisable(!state.isPlaying());

        if (state == GameState.PAUSED) {
            return; // leave everything where it was
        }

        double width = playArea.getWidth();
        double height = playArea.getHeight();
        double groundY = height * TRACK_Y;
        double progress = engine.stateProgress(); // 0 to 1 through the current timed state
        boolean fell = engine.wrongCount() >= GameEngine.WRONG_ANSWERS_TO_FALL;

        // Background and cracks scroll with the world
        scenery.scrollTo(scrollDistance);
        for (Node crack : cracks.getChildren()) {
            crack.setLayoutX((Double) crack.getUserData() - scrollDistance);
            crack.setLayoutY(groundY);
        }

        // The shape: slides in, waits, then scrolls away under the jumping character
        boolean shapeOnScreen = state == GameState.OBSTACLE_APPROACHING || state == GameState.WAITING_FOR_ANSWER
                || state == GameState.JUMPING || state == GameState.BETWEEN_OBSTACLES || state == GameState.FALLING;
        shapeHolder.setVisible(shapeOnScreen);
        if (shapeOnScreen) {
            updateShapeDrawing();
            double x = switch (state) {
                case OBSTACLE_APPROACHING -> between(SHAPE_START_X, SHAPE_STOP_X, progress);
                // After the stop it moves at world speed for the jump, then for the gap
                case JUMPING -> SHAPE_STOP_X - WORLD_SPEED * GameEngine.JUMP_TIME * progress;
                case BETWEEN_OBSTACLES -> SHAPE_STOP_X
                        - WORLD_SPEED * (GameEngine.JUMP_TIME + GameEngine.GAP_TIME * progress);
                default -> SHAPE_STOP_X;
            };
            shapeHolder.setLayoutX(width * x);
        }

        // The hole: opens under the character as it falls, and stays open behind the Game over panel
        hole.setVisible(fell && (state == GameState.FALLING || state == GameState.GAME_OVER));
        double holeWidth = HOLE_WIDTH * (state == GameState.FALLING ? Math.min(1, progress * 3) : 1);
        hole.setX(width * CHARACTER_X - holeWidth / 2);
        hole.setY(groundY - 2);
        hole.setWidth(holeWidth);
        hole.setHeight(height - groundY + 2); // all the way down: a pit the character drops into

        // The character: bobs while running, jumps in an arc, falls faster and faster
        double y = switch (state) {
            case RUNNING, OBSTACLE_APPROACHING, BETWEEN_OBSTACLES -> -Math.abs(Math.cos(runTime * STRIDE_SPEED)) * 4;
            case JUMPING -> -Math.sin(Math.PI * progress) * JUMP_HEIGHT;
            case FALLING -> progress * progress * height;
            case GAME_OVER -> fell ? height : 0; // stay out of sight after falling
            default -> 0;
        };
        character.setTranslateY(y);
        poseCharacter(state, seconds);

        // Shadows on the ground: smaller and lighter the higher the character jumps; gone once it falls
        double lift = Math.max(0, -y) / JUMP_HEIGHT; // 0 on the ground, 1 at the top of a jump
        characterGroundShadow.setVisible(!(fell && (state == GameState.FALLING || state == GameState.GAME_OVER)));
        characterGroundShadow.setCenterX(width * CHARACTER_X);
        characterGroundShadow.setCenterY(groundY + 2);
        characterGroundShadow.setScaleX(1 - 0.5 * lift);
        characterGroundShadow.setOpacity(1 - 0.6 * lift);

        shapeGroundShadow.setVisible(shapeHolder.isVisible());
        shapeGroundShadow.setCenterX(shapeHolder.getLayoutX());
        shapeGroundShadow.setCenterY(groundY + 2);
        shapeGroundShadow.setRadiusX(34);
    }

    /** Moves the limbs a little closer to the pose for this state each frame, so changes look smooth. */
    private void poseCharacter(GameState state, double seconds) {
        double[] target = switch (state) {
            case RUNNING, OBSTACLE_APPROACHING, BETWEEN_OBSTACLES -> {
                double swing = Math.sin(runTime * STRIDE_SPEED); // -1 to 1 and back, over and over
                double leftLegAngle = 0.7 * swing;
                double rightLegAngle = -0.7 * swing;
                // Legs swing opposite each other, and each arm swings opposite its leg.
                // A knee bends most when its leg is behind the body, so the foot kicks up like a runner's.
                // The elbows stay bent, like a runner's arms.
                yield new double[] {
                        leftLegAngle, rightLegAngle, -0.2 - 0.7 * swing, 0.2 + 0.7 * swing,
                        kneeBend(leftLegAngle), kneeBend(rightLegAngle), 1.4, 1.4};
            }
            case JUMPING -> JUMPING_POSE;
            case FALLING -> FALLING_POSE;
            default -> STANDING_POSE;
        };
        // Move a fraction of the way there. The fraction depends on the frame time,
        // so the motion looks the same on fast and slow computers.
        double blend = 1 - Math.exp(-seconds * POSE_SMOOTHING);
        for (int i = 0; i < limbAngles.length; i++) {
            limbAngles[i] += (target[i] - limbAngles[i]) * blend;
        }
        applyPose();
    }

    /** How much a running leg's knee bends: a little when it is in front, a lot when it is behind. */
    private static double kneeBend(double legAngle) {
        return 0.3 + 1.2 * Math.max(0, -legAngle / 0.7);
    }

    /** Places every limb from the angles and bends in limbAngles. */
    private void applyPose() {
        // Knees bend backwards (the shin turns back), elbows forwards (the forearm turns forward)
        bendLimb(leftLeg, HIP_Y, limbAngles[0], -limbAngles[4], THIGH, SHIN);
        bendLimb(rightLeg, HIP_Y, limbAngles[1], -limbAngles[5], THIGH, SHIN);
        bendLimb(leftArm, SHOULDER_Y, limbAngles[2], limbAngles[6], UPPER_ARM, FOREARM);
        bendLimb(rightArm, SHOULDER_Y, limbAngles[3], limbAngles[7], UPPER_ARM, FOREARM);
    }

    /**
     * Sets the 3 points of a limb. It starts at (0, startY); the first part points at `angle`
     * from straight down, and the second part turns a further `bend` at the joint.
     */
    private static void bendLimb(Polyline limb, double startY, double angle, double bend,
                                 double firstLength, double secondLength) {
        double jointX = Math.sin(angle) * firstLength;
        double jointY = startY + Math.cos(angle) * firstLength;
        double endX = jointX + Math.sin(angle + bend) * secondLength;
        double endY = jointY + Math.cos(angle + bend) * secondLength;
        limb.getPoints().setAll(0.0, startY, jointX, jointY, endX, endY);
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
        shapeColour = ShapeLibrary.randomSoftColour(random, shapeColour); // never the same colour twice in a row
        Node drawing = ShapeLibrary.draw(shape.name(), shapeColour);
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
