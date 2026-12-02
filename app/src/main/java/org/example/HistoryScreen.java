package org.example;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.RotateTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;

import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.QuadCurve;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import javafx.stage.Stage;
import javafx.util.Duration;

/** Gameplay History: stats and recent games from the history file. */
public class HistoryScreen {

    private final Stage stage;
    private final List<Animation> animations = new ArrayList<>(); // the mascot's endless animations

    // The mascot's eyes, so the pupils can follow the mouse
    private static final double PUPIL_REACH = 5; // how far a pupil can move from the eye's centre, in pixels
    private Circle leftEye;
    private Circle rightEye;
    private Circle leftPupil;
    private Circle rightPupil;

    public HistoryScreen(Stage stage) {
        this.stage = stage;
    }

    public Parent build() {
        Label title = new Label("Gameplay History");
        title.getStyleClass().add("screen-title");

        List<GameResult> results = loadResults();
        VBox stats = createStats(results);

        // The mascot sits in a box of fixed size. Without it, every hop or spin would change how much
        // room the mascot takes, and the HBox would shift the stats text to re-centre everything.
        Pane mascotBox = new Pane(createMascot(!results.isEmpty()));
        mascotBox.setMinSize(MASCOT_BOX_WIDTH, MASCOT_BOX_HEIGHT);
        mascotBox.setMaxSize(MASCOT_BOX_WIDTH, MASCOT_BOX_HEIGHT);
        HBox content = new HBox(120, stats, mascotBox);
        content.setAlignment(Pos.CENTER);

        Button backButton = new Button("Back");
        backButton.getStyleClass().add("back-button");
        backButton.setOnAction(e -> {
            stopAnimations();
            Navigator.showMenu(stage);
        });

        BorderPane root = new BorderPane();
        root.setTop(title);
        root.setCenter(content);
        root.setBottom(backButton);
        BorderPane.setAlignment(title, Pos.CENTER);
        root.setPadding(new Insets(30, 50, 30, 50));
        // The mascot's eyes follow the mouse anywhere on this screen (a filter sees moves over every child too)
        root.addEventFilter(MouseEvent.MOUSE_MOVED, e -> lookAt(e.getSceneX(), e.getSceneY()));
        return root;
    }

    /** Every saved game, from the history file that GameScreen saves to. */
    private List<GameResult> loadResults() {
        try {
            return ScoreHistory.forCurrentUser().load();
        } catch (IOException e) {
            System.err.println("Could not load the history: " + e.getMessage());
            return List.of(); // show the empty screen instead of crashing
        }
    }

    /** The stats on the left. */
    private VBox createStats(List<GameResult> results) {
        VBox stats = new VBox(14,
                styled(new Label("Highest score:  " + ScoreHistory.highestScore(results)), "stat-label"),
                styled(new Label("Shapes discovered:  " + ScoreHistory.shapesDiscovered(results)
                        + " / " + ShapeCatalog.ALL.size()), "stat-label"),
                styled(new Label("Challenges:  " + results.size()), "stat-label"), // games played
                styled(new Label("Record:"), "stat-label"));

        if (results.isEmpty()) {
            stats.getChildren().add(styled(new Label("No games played yet"), "record-label"));
        }
        for (GameResult result : ScoreHistory.mostRecent(results, 5)) {
            stats.getChildren().add(styled(new Label(describe(result)), "record-label"));
        }
        stats.setAlignment(Pos.CENTER_LEFT);
        return stats;
    }

    /** One line of the record, e.g. "Dec 1, 14:05   Level 3   150 pts". */
    private String describe(GameResult result) {
        String when = result.playedAt().format(DateTimeFormatter.ofPattern("MMM d, HH:mm"));
        String reached = result.won() ? "All 5 levels!" : "Level " + result.levelReached();
        return when + "   " + reached + "   " + result.score() + " pts";
    }

    private Label styled(Label label, String styleClass) {
        label.getStyleClass().add(styleClass);
        return label;
    }

    // ===================== The cheering square =====================

    // Room kept for the mascot, in pixels (it is drawn around its middle, so it is moved to the box's centre)
    private static final double MASCOT_BOX_WIDTH = 300;
    private static final double MASCOT_BOX_HEIGHT = 320;

    /**
     * The cheering square from the sketch, now animated:
     * it hops, waves both arms, blinks now and then, follows the mouse with its eyes,
     * and does a spinning jump when clicked. The speech text never moves or changes.
     */
    private Group createMascot(boolean hasPlayed) {
        Arc mouth = new Arc(0, 12, 18, 14, 180, 180);
        mouth.setType(ArcType.CHORD);

        // Each arm is in its own group that turns around the shoulder, so it can wave
        Rotate leftShoulder = new Rotate(0, -50, 0);
        Rotate rightShoulder = new Rotate(0, 50, 0);
        Group leftArm = new Group(Theme.sketch(new QuadCurve(-50, 0, -85, -5, -75, -50)));
        Group rightArm = new Group(Theme.sketch(new QuadCurve(50, 0, 85, -5, 75, -50)));
        leftArm.getTransforms().add(leftShoulder);
        rightArm.getTransforms().add(rightShoulder);

        // Eyes and pupils together, so squashing the group flat makes a blink.
        // The pupils start in the middle of each eye; lookAt() slides them towards the mouse.
        leftEye = whiteEye(-18, -15);
        rightEye = whiteEye(18, -15);
        leftPupil = new Circle(-18, -15, 4);
        rightPupil = new Circle(18, -15, 4);
        Group eyes = new Group(leftEye, rightEye, leftPupil, rightPupil);

        Label speech = new Label(hasPlayed ? "Yay!" : "Let's play!");
        speech.getStyleClass().add("mascot-text");
        speech.setLayoutX(45);
        speech.setLayoutY(-115);

        Rectangle square = Theme.sketch(new Rectangle(-50, -50, 100, 100));
        square.setStyle("-fx-fill: #ffe27a;"); // yellow (an inline style wins over the see-through fill in style.css)

        Group body = new Group(
                square,
                eyes,
                Theme.sketch(mouth),
                leftArm, rightArm,
                Theme.sketch(new Line(-20, 50, -32, 115)),  // left leg
                Theme.sketch(new Line(20, 50, 30, 115)));   // right leg

        Group mascot = new Group(body, speech);
        mascot.setLayoutX(MASCOT_BOX_WIDTH / 2 - 20);
        mascot.setLayoutY(MASCOT_BOX_HEIGHT / 2 - 20);

        // Wave: both arms swing out and back, mirrored, over and over
        Timeline wave = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(leftShoulder.angleProperty(), 0),
                        new KeyValue(rightShoulder.angleProperty(), 0)),
                new KeyFrame(Duration.seconds(0.35),
                        new KeyValue(leftShoulder.angleProperty(), 25, Interpolator.EASE_BOTH),
                        new KeyValue(rightShoulder.angleProperty(), -25, Interpolator.EASE_BOTH)));
        wave.setAutoReverse(true);
        wave.setCycleCount(Animation.INDEFINITE);

        // Hop: up quickly, down again, then rest. Only the character moves; the "Yay!" stays still.
        Timeline hop = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(body.translateYProperty(), 0)),
                new KeyFrame(Duration.seconds(0.25), new KeyValue(body.translateYProperty(), -22, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.seconds(0.5), new KeyValue(body.translateYProperty(), 0, Interpolator.EASE_IN)),
                new KeyFrame(Duration.seconds(1.4))); // a pause on the ground before the next hop
        hop.setCycleCount(Animation.INDEFINITE);

        // Blink: eyes squash flat for a moment every 3 seconds
        Timeline blink = new Timeline(
                new KeyFrame(Duration.seconds(2.8), new KeyValue(eyes.scaleYProperty(), 1)),
                new KeyFrame(Duration.seconds(2.88), new KeyValue(eyes.scaleYProperty(), 0.1)),
                new KeyFrame(Duration.seconds(3.0), new KeyValue(eyes.scaleYProperty(), 1)));
        blink.setCycleCount(Animation.INDEFINITE);

        animations.addAll(List.of(wave, hop, blink));
        animations.forEach(Animation::play);

        // Click: a big spinning jump (only the character moves; the words stay put)
        body.setCursor(Cursor.HAND);
        body.setOnMouseClicked(e -> {
            RotateTransition spin = new RotateTransition(Duration.seconds(0.6), body);
            spin.setByAngle(360);
            TranslateTransition jump = new TranslateTransition(Duration.seconds(0.3), body);
            jump.setByY(-60);
            jump.setAutoReverse(true);
            jump.setCycleCount(2); // up, then back down
            new ParallelTransition(spin, jump).play();
        });
        return mascot;
    }

    /** A white eye with a black outline. */
    private static Circle whiteEye(double x, double y) {
        Circle eye = Theme.sketch(new Circle(x, y, 10));
        eye.setStyle("-fx-fill: white;");
        return eye;
    }

    /** Moves both pupils towards a point on the screen (the mouse), staying inside the eyes. */
    private void lookAt(double sceneX, double sceneY) {
        aimPupil(leftEye, leftPupil, sceneX, sceneY);
        aimPupil(rightEye, rightPupil, sceneX, sceneY);
    }

    private static void aimPupil(Circle eye, Circle pupil, double sceneX, double sceneY) {
        // Where the mouse is, measured from the eye's centre, in the eye's own coordinates
        Point2D mouse = eye.sceneToLocal(sceneX, sceneY);
        double dx = mouse.getX() - eye.getCenterX();
        double dy = mouse.getY() - eye.getCenterY();
        double distance = Math.hypot(dx, dy);
        if (distance < 0.001) {
            pupil.setTranslateX(0);
            pupil.setTranslateY(0);
            return;
        }
        // Move up to 5px towards the mouse (less when the mouse is right on top of the eye)
        double move = Math.min(PUPIL_REACH, distance * 0.2);
        pupil.setTranslateX(dx / distance * move);
        pupil.setTranslateY(dy / distance * move);
    }

    /** Stops the endless animations, so they don't keep running after leaving this screen. */
    private void stopAnimations() {
        animations.forEach(Animation::stop);
    }
}