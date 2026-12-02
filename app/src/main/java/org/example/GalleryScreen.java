package org.example;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Shape Gallery: every shape in the game with its name.
 * Click a shape to open its details: level, sides, corners, the in-game hint and a fun fact.
 */
public class GalleryScreen {

    private final Stage stage;
    private final Set<String> discovered = loadDiscovered(); // shapes the player has answered correctly

    // The details panel, filled in by showDetails()
    private StackPane detailsOverlay;
    private VBox detailsCard;
    private StackPane detailsPicture;
    private Label detailsName;
    private Label detailsLevel;
    private Label detailsCounts;
    private Label detailsHint;
    private Label detailsFact;
    private Label detailsFound;
    private final List<Color> colours = new ArrayList<>();
    private final Random random = new Random();
    private int shownIndex;

    private static final double DETAILS_TEXT_WIDTH = 380; // width of the text column in the details table // which shape in ShapeCatalog.ALL the panel is showing

    public GalleryScreen(Stage stage) {
        this.stage = stage;
    }

    public Parent build() {
        Label title = new Label("Shape Gallery");
        title.getStyleClass().add("screen-title");

        // 7 columns, like the sketch
        TilePane grid = new TilePane(30, 30);
        grid.setPrefColumns(7);
        grid.setMaxWidth(Region.USE_PREF_SIZE);
        grid.setAlignment(Pos.CENTER);
        for (int i = 0; i < ShapeCatalog.ALL.size(); i++) {
            grid.getChildren().add(createCard(i));
        }

        Label tip = new Label("Click a shape to learn more about it");
        tip.getStyleClass().add("hint-label");

        Button backButton = new Button("Back");
        backButton.getStyleClass().add("back-button");
        backButton.setOnAction(e -> Navigator.showMenu(stage));

        VBox top = new VBox(title, tip);
        top.setAlignment(Pos.CENTER);

        BorderPane page = new BorderPane();
        page.setTop(top);
        page.setCenter(grid);
        page.setBottom(backButton);
        page.setPadding(new Insets(30, 50, 30, 50));

        StackPane root = new StackPane(page, createDetailsPanel()); // the panel sits on top, hidden at first
        // Keyboard: Esc closes the panel, the arrow keys move to the previous or next shape
        // (a filter sees the key before the buttons do, so the arrows don't just move the focus)
        root.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (!detailsOverlay.isVisible()) {
                return;
            }
            switch (e.getCode()) {
                case ESCAPE -> hideDetails();
                case LEFT -> step(-1);
                case RIGHT -> step(1);
                default -> { return; } // any other key works as normal
            }
            e.consume();
        });
        return root;
    }

    /** One shape with its name underneath. It grows and fills with colour under the mouse, and opens the details when clicked. */
    private VBox createCard(int index) {
        String name = ShapeCatalog.ALL.get(index).name();
        Node drawing = ShapeLibrary.draw(name); // black and white until the mouse is over it
        StackPane picture = new StackPane(drawing);
        picture.setPrefSize(110, 110); // same space for every shape so the names line up

        Label label = new Label(name);
        label.getStyleClass().add("shape-name");

        VBox card = new VBox(8, picture, label);
        card.setAlignment(Pos.CENTER);
        card.setCursor(Cursor.HAND);
        // Under the mouse: grow a little and fill with this shape's soft colour; back to black and white after
        card.setOnMouseEntered(e -> {
            zoom(card, 1.1);
            ShapeLibrary.fillAll(drawing, colourOf(index));
        });
        card.setOnMouseExited(e -> {
            zoom(card, 1.0);
            ShapeLibrary.fillAll(drawing, null);
        });
        card.setOnMouseClicked(e -> showDetails(index));
        return card;
    }

    /** Smoothly scales a node to `scale` (1.0 = normal size). */
    private static void zoom(Node node, double scale) {
        ScaleTransition grow = new ScaleTransition(Duration.millis(120), node);
        grow.setToX(scale);
        grow.setToY(scale);
        grow.play();
    }

    // ===================== Details panel =====================

    private StackPane createDetailsPanel() {
        detailsPicture = new StackPane();
        detailsPicture.setPrefSize(200, 200);

        detailsName = new Label();
        detailsName.getStyleClass().add("details-title");
        detailsLevel = detailsLabel();
        detailsCounts = detailsLabel();
        detailsHint = detailsLabel();
        detailsFact = detailsLabel();
        detailsFound = detailsLabel();

        Button previous = panelButton("<  Previous", () -> step(-1));
        Button close = panelButton("Close", this::hideDetails);
        Button next = panelButton("Next  >", () -> step(1));
        HBox buttons = new HBox(14, previous, close, next);
        buttons.setAlignment(Pos.CENTER);

        detailsFound.getStyleClass().add("details-found");

        // The facts as a two-column table: a short heading on the left, the text on the right.
        // Long text wraps inside its own column, so every line starts in the same place.
        GridPane facts = new GridPane();
        facts.setHgap(16);
        facts.setVgap(10);
        facts.getColumnConstraints().addAll(
                new ColumnConstraints(110),                                  // headings
                new ColumnConstraints(DETAILS_TEXT_WIDTH));                  // text
        facts.addRow(0, detailsHeading("Level"), detailsLevel);
        facts.addRow(1, detailsHeading("Sides"), detailsCounts);
        facts.addRow(2, detailsHeading("Hint"), detailsHint);
        facts.addRow(3, detailsHeading("Fun fact"), detailsFact);
        facts.setMaxWidth(Region.USE_PREF_SIZE);

        detailsCard = new VBox(12, detailsPicture, detailsName, facts, detailsFound, buttons);
        VBox.setMargin(detailsFound, new Insets(6, 0, 6, 0));
        detailsCard.setAlignment(Pos.CENTER);
        detailsCard.getStyleClass().add("details-card");
        detailsCard.setMaxSize(620, Region.USE_PREF_SIZE);
        detailsCard.setOnMouseClicked(e -> e.consume()); // clicks on the card don't close it

        detailsOverlay = new StackPane(detailsCard);
        detailsOverlay.getStyleClass().add("pause-overlay");
        detailsOverlay.setOnMouseClicked(e -> hideDetails()); // click outside the card to close
        detailsOverlay.setVisible(false);
        return detailsOverlay;
    }

    private Label detailsLabel() {
        Label label = new Label();
        label.getStyleClass().add("details-text");
        label.setWrapText(true);
        label.setMaxWidth(DETAILS_TEXT_WIDTH);
        label.setMinHeight(Region.USE_PREF_SIZE); // grow taller for wrapped lines instead of cutting them off
        return label;
    }

    /** A heading in the details table, e.g. "Fun fact". */
    private Label detailsHeading(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("details-heading");
        GridPane.setValignment(label, VPos.TOP); // lines up with the first line of its text
        GridPane.setHalignment(label, HPos.RIGHT);
        return label;
    }

    private Button panelButton(String text, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add("menu-button");
        button.setPrefWidth(160);
        button.setOnAction(e -> action.run());
        return button;
    }

    /** Fills the panel with one shape and pops it open. */
    private void showDetails(int index) {
        fillDetails(index);
        detailsOverlay.setVisible(true);
        detailsOverlay.requestFocus(); // so Esc and the arrow keys reach the screen

        // Pop in: fade the background in while the card grows from slightly smaller
        FadeTransition fade = new FadeTransition(Duration.millis(150), detailsOverlay);
        fade.setFromValue(0);
        fade.setToValue(1);
        ScaleTransition pop = new ScaleTransition(Duration.millis(180), detailsCard);
        pop.setFromX(0.85);
        pop.setFromY(0.85);
        pop.setToX(1);
        pop.setToY(1);
        new ParallelTransition(fade, pop).play();
    }

    private void fillDetails(int index) {
        shownIndex = index;
        ShapeInfo shape = ShapeCatalog.ALL.get(index);

        Node drawing = ShapeLibrary.draw(shape.name(), colourOf(index));
        drawing.setScaleX(2); // twice the gallery size
        drawing.setScaleY(2);
        detailsPicture.getChildren().setAll(drawing);

        detailsName.setText(capitalise(shape.name()));
        detailsLevel.setText(String.valueOf(shape.level()));
        detailsCounts.setText(shape.sides() + " straight " + (shape.sides() == 1 ? "side" : "sides")
                + ",  " + shape.corners() + " " + (shape.corners() == 1 ? "corner" : "corners"));
        detailsHint.setText(shape.hint());
        detailsFact.setText(shape.fact());
        detailsFound.setText(discovered.contains(shape.name())
                ? "You've answered this one correctly!"
                : "Not discovered yet: find it in level " + shape.level() + ".");
    }

    /** Moves the panel to the previous (-1) or next (+1) shape, wrapping around at the ends. */
    private void step(int direction) {
        int count = ShapeCatalog.ALL.size();
        fillDetails(Math.floorMod(shownIndex + direction, count));
    }

    private void hideDetails() {
        detailsOverlay.setVisible(false);
    }

    /** Each shape's colour: picked at random when the gallery opens, so the same shape keeps it in the details panel. */
    private Color colourOf(int index) {
        while (colours.size() <= index) {
            Color previous = colours.isEmpty() ? null : colours.get(colours.size() - 1);
            colours.add(ShapeLibrary.randomSoftColour(random, previous)); // neighbours never share a colour
        }
        return colours.get(index);
    }

    /** "right triangle" → "Right triangle". */
    private static String capitalise(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** Names of the shapes answered correctly in any saved game; empty if the history can't be read. */
    private static Set<String> loadDiscovered() {
        try {
            List<GameResult> results = ScoreHistory.forCurrentUser().load();
            return ScoreHistory.discoveredNames(results);
        } catch (IOException e) {
            return Set.of();
        }
    }
}
