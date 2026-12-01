package org.example;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.QuadCurve;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;

/** Gameplay History: stats and recent games from the history file. */
public class HistoryScreen {

    private final Stage stage;

    public HistoryScreen(Stage stage) {
        this.stage = stage;
    }

    public Parent build() {
        Label title = new Label("Gameplay History");
        title.getStyleClass().add("screen-title");

        VBox stats = createStats();

        HBox content = new HBox(120, stats, createMascot());
        content.setAlignment(Pos.CENTER);

        Button backButton = new Button("Back");
        backButton.getStyleClass().add("back-button");
        backButton.setOnAction(e -> Navigator.showMenu(stage));

        BorderPane root = new BorderPane();
        root.setTop(title);
        root.setCenter(content);
        root.setBottom(backButton);
        BorderPane.setAlignment(title, Pos.CENTER);
        root.setPadding(new Insets(30, 50, 30, 50));
        return root;
    }

    /** The stats on the left, read from the history file that GameScreen saves to. */
    private VBox createStats() {
        List<GameResult> results;
        try {
            results = ScoreHistory.forCurrentUser().load();
        } catch (IOException e) {
            results = List.of(); // show the empty screen instead of crashing
            System.err.println("Could not load the history: " + e.getMessage());
        }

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

    /** The cheering square from the sketch. */
    private Group createMascot() {
        Arc mouth = new Arc(0, 12, 18, 14, 180, 180);
        mouth.setType(ArcType.CHORD);

        Label yay = new Label("Yay!");
        yay.getStyleClass().add("mascot-text");
        yay.setLayoutX(45);
        yay.setLayoutY(-115);

        return new Group(
                Theme.sketch(new Rectangle(-50, -50, 100, 100)),          // body
                Theme.sketch(new Circle(-18, -15, 10)),                   // left eye
                Theme.sketch(new Circle(18, -15, 10)),                    // right eye
                new Circle(-16, -13, 4),                                  // pupils (solid)
                new Circle(20, -13, 4),
                Theme.sketch(mouth),
                Theme.sketch(new QuadCurve(-50, 0, -85, -5, -75, -50)),  // left arm
                Theme.sketch(new QuadCurve(50, 0, 85, -5, 75, -50)),     // right arm
                Theme.sketch(new Line(-20, 50, -32, 115)),               // left leg
                Theme.sketch(new Line(20, 50, 30, 115)),                 // right leg
                yay);
    }
}