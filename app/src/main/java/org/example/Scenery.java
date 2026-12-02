package org.example;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * The scrolling background behind the game, in a soft "marker sketch" style:
 * pale sky, see-through green hills, a light grass strip, a wavy black line, and brown ground.
 *
 * It is made of layers that move at different speeds (parallax): far things like clouds move
 * slowly and the ground moves fastest, which makes the world look deep.
 *
 * Each layer is drawn once as a "tile" TILE_WIDTH pixels wide. Copies of the tile sit side by side
 * and slide left; after one tile width the position wraps back to 0. Everything in a tile is made
 * to repeat exactly every TILE_WIDTH pixels, so you never see where two copies meet.
 */
public class Scenery {

    /** Where the track is, as a fraction of the play area's height. */
    public static final double GROUND_LINE = 0.72;
    /** Where the grass ends and the brown ground (with the wavy black line) begins. */
    public static final double GRASS_BOTTOM = 0.86;

    private static final double TILE_WIDTH = 1600; // pixels

    // Colours picked from the mockup. HILL is see-through, so overlapping hills look darker.
    private static final Color SKY = Color.web("#e4f5f4");
    private static final Color CLOUD = Color.web("#ffffff", 0.8);
    private static final Color HILL = Color.web("#7fd68c", 0.45);
    private static final Color GRASS = Color.web("#bde8be");
    private static final Color GRASS_TOP = Color.web("#a6deaa");     // the grass is a little darker up top
    private static final Color GROUND = Color.web("#9c7f80");
    private static final Color GRASS_STREAK = Color.web("#94d49a", 0.35);
    private static final Color GROUND_STREAK = Color.web("#8a6e70", 0.35);

    /** One layer: how fast it moves compared with the ground, how to draw one tile, and the copies on screen. */
    private record Layer(double speed, TileMaker maker, Group copies) {}

    /** Draws one tile of a layer for a play area of the given height. */
    private interface TileMaker {
        Node make(double height);
    }

    private final Rectangle sky = new Rectangle();
    private final Group root = new Group(sky);
    private final List<Layer> layers = List.of(
            new Layer(0.1, Scenery::clouds, new Group()),    // far away: slowest
            new Layer(0.3, Scenery::bigHills, new Group()),
            new Layer(0.6, Scenery::smallHills, new Group()),
            new Layer(1.0, Scenery::ground, new Group()));   // same speed as the shapes and cracks

    public Scenery() {
        sky.setFill(SKY);
        for (Layer layer : layers) {
            root.getChildren().add(layer.copies()); // first added = furthest back
        }
        root.setMouseTransparent(true);
    }

    /** The node to put at the back of the play area. */
    public Node node() {
        return root;
    }

    /** Redraws every layer for the new size and puts enough copies side by side to fill the width. */
    public void resize(double width, double height) {
        sky.setWidth(width);
        sky.setHeight(height);
        if (width <= 0 || height <= 0) {
            return;
        }
        int count = (int) Math.ceil(width / TILE_WIDTH) + 1; // one extra to cover the gap while sliding
        for (Layer layer : layers) {
            layer.copies().getChildren().clear();
            // Start one tile to the left, so a hill hanging over a tile's edge is never cut off
            for (int i = -1; i < count; i++) {
                Node tile = layer.maker().make(height);
                tile.setLayoutX(i * TILE_WIDTH);
                tile.setCache(true); // drawn once into an image, so blurs don't slow the game down
                layer.copies().getChildren().add(tile);
            }
        }
    }

    /** Moves every layer for a world that has scrolled `distance` pixels so far. */
    public void scrollTo(double distance) {
        for (Layer layer : layers) {
            double offset = (distance * layer.speed()) % TILE_WIDTH; // wraps back to 0 after one tile
            layer.copies().setTranslateX(-offset);
        }
    }

    // ===================== The layers =====================

    /** Soft, flat white clouds high in the sky. */
    private static Node clouds(double h) {
        Random random = new Random(1); // same seed every time, so the clouds don't jump on resize
        Group puffs = new Group();
        for (int i = 0; i < 4; i++) {
            double x = TILE_WIDTH * (i + random.nextDouble() * 0.6) / 4;
            double y = h * (0.10 + random.nextDouble() * 0.20);
            double size = h * (0.035 + random.nextDouble() * 0.025);
            for (int puff = 0; puff < 4; puff++) {
                double rx = size * (1.3 + random.nextDouble() * 0.7); // wider than tall: flat clouds
                double ry = size * (0.6 + random.nextDouble() * 0.4);
                double lift = (puff == 1 || puff == 2) ? ry * 0.5 : 0; // middle puffs sit higher
                puffs.getChildren().add(new Ellipse(x + puff * size * 1.4, y - lift, rx, ry));
            }
        }
        puffs.getChildren().forEach(p -> ((Ellipse) p).setFill(CLOUD));
        puffs.setEffect(new GaussianBlur(5));
        return puffs;
    }

    /** Tall rounded hills far behind the track. */
    private static Node bigHills(double h) {
        return hills(new Random(2), h, 3, 0.20, 0.34, 280, 440);
    }

    /** Low bushy hills just behind the track. */
    private static Node smallHills(double h) {
        return hills(new Random(3), h, 4, 0.06, 0.12, 200, 320);
    }

    /**
     * `count` hills spread along the tile, each a random height (fraction of h) and width (pixels).
     * Every hill gets a smaller second hill overlapping one side. Because HILL is see-through,
     * the overlap comes out darker, like two passes of a marker.
     */
    private static Node hills(Random random, double h, int count,
                              double minHeight, double maxHeight, double minWidth, double maxWidth) {
        Group group = new Group();
        double base = h * GROUND_LINE + 8; // feet hidden behind the grass
        for (int i = 0; i < count; i++) {
            double x = TILE_WIDTH * (i + random.nextDouble() * 0.7) / count;
            double height = h * (minHeight + random.nextDouble() * (maxHeight - minHeight));
            double width = minWidth + random.nextDouble() * (maxWidth - minWidth);
            double lean = (random.nextDouble() - 0.5) * width * 0.3; // peaks lean a little left or right
            group.getChildren().add(mound(x, base, width, height, lean));

            double side = random.nextBoolean() ? 1 : -1;               // which side the second hill is on
            group.getChildren().add(mound(x + side * width * 0.35, base,
                    width * 0.6, height * (0.45 + random.nextDouble() * 0.2), -lean * 0.5));
        }
        group.setEffect(new GaussianBlur(2)); // soft edges, like a marker
        return group;
    }

    /** A smooth rounded hill standing on `base`, centred on `x`. */
    private static Path mound(double x, double base, double width, double height, double lean) {
        double left = x - width / 2;
        double right = x + width / 2;
        double topX = x + lean;
        double topY = base - height;
        Path path = new Path(
                new MoveTo(left, base),
                new CubicCurveTo(left + width * 0.12, base - height * 0.8, topX - width * 0.22, topY, topX, topY),
                new CubicCurveTo(topX + width * 0.22, topY, right - width * 0.12, base - height * 0.8, right, base),
                new ClosePath());
        path.setFill(HILL);
        path.setStroke(null);
        return path;
    }

    /** The grass strip under the track, the wavy black line, and the brown ground below it. */
    private static Node ground(double h) {
        // Each edge is a sum of waves that fit a whole number of times into the tile, so it repeats seamlessly
        DoubleUnaryOperator grassTop = x -> h * GROUND_LINE - 6 + 3 * wave(x, 4, 0) + 2 * wave(x, 9, 2);
        DoubleUnaryOperator line = x -> h * GRASS_BOTTOM + 4 * wave(x, 3, 1) + 2 * wave(x, 13, 0);

        Polygon grass = band(grassTop, line, GRASS);
        // A bit darker near the top of the grass, fading to the normal colour lower down
        grass.setFill(new LinearGradient(0, h * GROUND_LINE, 0, h * GRASS_BOTTOM, false, CycleMethod.NO_CYCLE,
                new Stop(0, GRASS_TOP), new Stop(0.5, GRASS)));
        Polygon dirt = band(line, x -> h + 2, GROUND);

        // Marker streaks: short see-through strokes that give the flat colours a hand-coloured texture
        Random random = new Random(4);
        Group streaks = new Group();
        addStreaks(streaks, random, 10, h * GROUND_LINE + 8, h * GRASS_BOTTOM - 10, GRASS_STREAK);
        addStreaks(streaks, random, 14, h * GRASS_BOTTOM + 14, h - 10, GROUND_STREAK);
        streaks.setEffect(new GaussianBlur(1.5));

        // The wavy line: one thick stroke plus a thin second one that drifts off it, like a quick sketch
        Polyline edge = waveLine(line, 0, 3);
        Polyline sketch = waveLine(x -> line.applyAsDouble(x) + 2.5 * wave(x, 7, 0.5), 0, 1.2);
        sketch.setOpacity(0.6);

        return new Group(grass, dirt, streaks, edge, sketch);
    }

    /** `count` horizontal marker strokes between y = top and y = bottom, kept inside the tile. */
    private static void addStreaks(Group group, Random random, int count, double top, double bottom, Color colour) {
        for (int i = 0; i < count; i++) {
            double length = 60 + random.nextDouble() * 160;
            double x = random.nextDouble() * (TILE_WIDTH - length);
            double y = top + random.nextDouble() * (bottom - top);
            double bend = (random.nextDouble() - 0.5) * 6;
            group.getChildren().add(stroke(colour, 5 + random.nextDouble() * 5,
                    x, y, x + length / 2, y + bend, x + length, y));
        }
    }

    /** A round-ended line through the given points (x1, y1, x2, y2, ...). */
    private static Polyline stroke(Color colour, double width, double... points) {
        Polyline line = new Polyline(points);
        line.setStroke(colour);
        line.setStrokeWidth(width);
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        line.setStrokeLineJoin(StrokeLineJoin.ROUND);
        line.setFill(null);
        return line;
    }

    /** A black line following `y` across the tile. */
    private static Polyline waveLine(DoubleUnaryOperator y, double shift, double width) {
        Polyline line = new Polyline();
        for (double x = 0; x <= TILE_WIDTH; x += 8) {
            line.getPoints().addAll(x, y.applyAsDouble(x) + shift);
        }
        line.setStroke(Color.BLACK);
        line.setStrokeWidth(width);
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        line.setStrokeLineJoin(StrokeLineJoin.ROUND);
        line.setFill(null);
        return line;
    }

    /** The area between a top edge and a bottom edge across the whole tile. */
    private static Polygon band(DoubleUnaryOperator top, DoubleUnaryOperator bottom, Color colour) {
        List<Double> points = new ArrayList<>();
        for (double x = 0; x <= TILE_WIDTH; x += 8) {       // along the top, left to right
            points.add(x);
            points.add(top.applyAsDouble(x));
        }
        for (double x = TILE_WIDTH; x >= 0; x -= 8) {       // back along the bottom, right to left
            points.add(x);
            points.add(bottom.applyAsDouble(x));
        }
        Polygon polygon = new Polygon();
        polygon.getPoints().setAll(points);
        polygon.setFill(colour);
        return polygon;
    }

    /** A wave from -1 to 1 that fits `times` whole waves into one tile. */
    private static double wave(double x, int times, double shift) {
        return Math.sin(2 * Math.PI * times * x / TILE_WIDTH + shift);
    }
}
