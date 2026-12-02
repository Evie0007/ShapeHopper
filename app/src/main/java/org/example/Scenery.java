package org.example;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.QuadCurve;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * The scrolling background behind the game, drawn like a storybook illustration:
 * solid shapes with smooth curves, soft top-to-bottom shading, a thin darker outline,
 * and a paper texture over everything so it looks painted rather than printed.
 * Things further away are paler, which helps them look far off.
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
    private static final double OUTLINE = 2;       // width of the outlines, in pixels
    private static final int PAPER_SIZE = 256;     // the paper texture repeats every 256 pixels
    private static Image paper;                    // made the first time it is needed

    // Colours. Each thing has a lighter top, a darker bottom and an outline colour.
    /** The sky colour at the top; GameScreen paints the bar above the play area with it too. */
    public static final Color SKY_TOP = Color.web("#cdeef3");
    private static final Color SKY_LOW = Color.web("#f4fbf2");    // paler near the horizon
    private static final Color SUN = Color.web("#ffe08a");
    private static final Color SUN_LINE = Color.web("#f2b84b");
    private static final Color CLOUD_LINE = Color.web("#b9d6e0");
    private static final Color MOUNTAIN_TOP = Color.web("#b8d9dc");
    private static final Color MOUNTAIN_LOW = Color.web("#d3e8e2");
    private static final Color MOUNTAIN_LINE = Color.web("#8fb5b8");
    private static final Color HILL_TOP = Color.web("#a8e0a0");
    private static final Color HILL_LOW = Color.web("#8fd08f");
    private static final Color HILL_LINE = Color.web("#62a96a");
    private static final Color LEAVES_TOP = Color.web("#7fcf7a");
    private static final Color LEAVES_LOW = Color.web("#58b562");
    private static final Color LEAVES_LINE = Color.web("#3c8a4a");
    private static final Color TRUNK = Color.web("#a07a62");
    private static final Color TRUNK_LINE = Color.web("#6e4f3e");
    private static final Color GRASS_TOP = Color.web("#9fdc9a");
    private static final Color GRASS_LOW = Color.web("#bfe9b8");
    private static final Color GRASS_LINE = Color.web("#5fae67");
    /** The dirt colour; GameScreen paints the bar under the answer box with it too. */
    public static final Color GROUND = Color.web("#9c7f80");
    private static final Color PEBBLE = Color.web("#b39a9a");
    private static final Color PEBBLE_LINE = Color.web("#7a6264");

    /** One layer: how fast it moves compared with the ground, how to draw one tile, and the copies on screen. */
    private record Layer(double speed, TileMaker maker, Group copies) {}

    /** Draws one tile of a layer for a play area of the given height. */
    private interface TileMaker {
        Node make(double height);
    }

    private final Rectangle sky = new Rectangle();
    private final Group sun = new Group();                // stays still: it is very far away
    private final Rectangle paperOverlay = new Rectangle(); // the paper texture, on top of everything
    private final Group root = new Group(sky, sun);
    private final List<Layer> layers = List.of(
            new Layer(0.05, Scenery::clouds, new Group()),    // far away: slowest
            new Layer(0.15, Scenery::mountains, new Group()),
            new Layer(0.3, Scenery::hills, new Group()),
            new Layer(0.55, Scenery::trees, new Group()),
            new Layer(1.0, Scenery::ground, new Group()));    // same speed as the shapes and cracks

    public Scenery() {
        for (Layer layer : layers) {
            root.getChildren().add(layer.copies()); // first added = furthest back
        }
        paperOverlay.setFill(new ImagePattern(paperTexture(), 0, 0, PAPER_SIZE, PAPER_SIZE, false));
        root.getChildren().add(paperOverlay); // last added = in front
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
        paperOverlay.setWidth(width);
        paperOverlay.setHeight(height);
        if (width <= 0 || height <= 0) {
            return;
        }
        sky.setFill(shading(SKY_TOP, SKY_LOW));
        drawSun(width * 0.85, height * 0.16, height * 0.065);

        int count = (int) Math.ceil(width / TILE_WIDTH) + 1; // one extra to cover the gap while sliding
        for (Layer layer : layers) {
            layer.copies().getChildren().clear();
            // Start one tile to the left, so something hanging over a tile's edge is never cut off
            for (int i = -1; i < count; i++) {
                Node tile = layer.maker().make(height);
                tile.setLayoutX(i * TILE_WIDTH);
                tile.setCache(true); // drawn once into an image, so the game stays smooth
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

    // ===================== Sun and clouds =====================

    /** A round sun with a soft glow around it. */
    private void drawSun(double x, double y, double r) {
        Circle glow = new Circle(x, y, r * 1.6, Color.web("#fff3c4", 0.6));
        glow.setEffect(new GaussianBlur(r * 0.5));
        Circle disc = new Circle(x, y, r);
        outlined(disc, shading(Color.web("#fff0b0"), SUN), SUN_LINE);
        sun.getChildren().setAll(glow, disc);
    }

    /** Puffy clouds: a few circles joined into one shape, flat along the bottom, with a pale blue outline. */
    private static Node clouds(double h) {
        Random random = new Random(1); // same seed every time, so the clouds don't jump on resize
        Group group = new Group();
        for (int i = 0; i < 4; i++) {
            double x = TILE_WIDTH * (i + random.nextDouble() * 0.6) / 4;
            double y = h * (0.12 + random.nextDouble() * 0.18);
            double size = h * (0.035 + random.nextDouble() * 0.02);

            Shape cloud = new Rectangle(x, y - size * 0.6, size * 4.2, size * 0.6); // the flat base
            double[] bumps = {0.8, 1.25, 1.0, 0.7};                                   // puff sizes, left to right
            for (int b = 0; b < bumps.length; b++) {
                double r = size * bumps[b];
                cloud = Shape.union(cloud, new Circle(x + size * (0.6 + b * 1.0), y - r * 0.6, r));
            }
            outlined(cloud, shading(Color.WHITE, Color.web("#eef7fa")), CLOUD_LINE);
            group.getChildren().add(cloud);
        }
        return group;
    }

    // ===================== Mountains and hills =====================

    /** Far-away mountains: pale, with smooth peaks and snow caps on the tallest ones. */
    private static Node mountains(double h) {
        Random random = new Random(5);
        Group group = new Group();
        double base = h * GROUND_LINE + 8;
        for (int i = 0; i < 4; i++) {
            double x = TILE_WIDTH * (i + random.nextDouble() * 0.5) / 4;
            double height = h * (0.36 + random.nextDouble() * 0.18);
            double width = 380 + random.nextDouble() * 180;
            Path mountain = peak(x, base, width, height);
            outlined(mountain, shading(MOUNTAIN_TOP, MOUNTAIN_LOW), MOUNTAIN_LINE);
            group.getChildren().add(mountain);

            if (height > h * 0.40) {
                // Snow: the top part of the mountain, cut off by a wavy line
                double snowLine = base - height * 0.78;
                Polygon cut = new Polygon();
                cut.getPoints().addAll(x - width, base - height - 10);
                cut.getPoints().addAll(x + width, base - height - 10);
                for (int k = 8; k >= -8; k--) { // the wavy bottom edge, right to left
                    double px = x + k * width / 32;
                    cut.getPoints().addAll(px, snowLine + (k % 2 == 0 ? 6 : -4));
                }
                Path outline = peak(x, base, width, height);
                outline.setFill(Color.BLACK); // Shape.intersect only counts filled areas; the colour itself doesn't matter
                Shape snow = Shape.intersect(outline, cut);
                outlined(snow, shading(Color.WHITE, Color.web("#eef6f7")), MOUNTAIN_LINE);
                group.getChildren().add(snow);
            }
        }
        return group;
    }

    /** A mountain: the sides curve in to a smooth, fairly narrow top. */
    private static Path peak(double x, double base, double width, double height) {
        double left = x - width / 2;
        double right = x + width / 2;
        double topY = base - height;
        return new Path(
                new MoveTo(left, base),
                new CubicCurveTo(left + width * 0.25, base - height * 0.4, x - width * 0.08, topY, x, topY),
                new CubicCurveTo(x + width * 0.08, topY, right - width * 0.25, base - height * 0.4, right, base),
                new ClosePath());
    }

    /** Gentle rolling hills between the mountains and the trees. */
    private static Node hills(double h) {
        Random random = new Random(2);
        Group group = new Group();
        double base = h * GROUND_LINE + 8; // feet hidden behind the grass
        int count = 5;
        for (int i = 0; i < count; i++) {
            double x = TILE_WIDTH * (i + random.nextDouble() * 0.6) / count;
            double height = h * (0.08 + random.nextDouble() * 0.12);
            double width = 320 + random.nextDouble() * 200;
            Path hill = mound(x, base, width, height);
            outlined(hill, shading(HILL_TOP, HILL_LOW), HILL_LINE);
            group.getChildren().add(hill);
        }
        return group;
    }

    /** A smooth rounded hill standing on `base`, centred on `x`. */
    private static Path mound(double x, double base, double width, double height) {
        double left = x - width / 2;
        double right = x + width / 2;
        double topY = base - height;
        return new Path(
                new MoveTo(left, base),
                new CubicCurveTo(left + width * 0.12, base - height * 0.85, x - width * 0.25, topY, x, topY),
                new CubicCurveTo(x + width * 0.25, topY, right - width * 0.12, base - height * 0.85, right, base),
                new ClosePath());
    }

    // ===================== Trees =====================

    /** Round trees and pine trees along the track, in groups of 1 to 3 with gaps between. */
    private static Node trees(double h) {
        Random random = new Random(6);
        Group group = new Group();
        double base = h * GROUND_LINE + 4;
        double x = 60;
        while (x < TILE_WIDTH - 120) { // stop early, so no tree is cut at the tile's edge
            int inGroup = 1 + random.nextInt(3);
            for (int i = 0; i < inGroup; i++) {
                double size = h * (0.11 + random.nextDouble() * 0.06);
                group.getChildren().add(random.nextDouble() < 0.35 ? pineTree(x, base, size) : roundTree(x, base, size));
                x += size * (0.75 + random.nextDouble() * 0.4);
            }
            x += 180 + random.nextDouble() * 260; // a gap before the next group
        }
        return group;
    }

    /** A trunk with a fluffy top: overlapping circles joined into one outlined shape. */
    private static Group roundTree(double x, double base, double size) {
        double r = size * 0.3;
        double top = base - size * 0.55; // the middle of the leaves
        Rectangle trunk = new Rectangle(x - size * 0.05, top, size * 0.1, base - top);
        outlined(trunk, TRUNK, TRUNK_LINE);

        Shape leaves = Shape.union(new Circle(x - r * 0.75, top, r * 0.8), new Circle(x + r * 0.75, top, r * 0.8));
        leaves = Shape.union(leaves, new Circle(x, top - r * 0.6, r));
        outlined(leaves, shading(LEAVES_TOP, LEAVES_LOW), LEAVES_LINE);

        // A small curved line on the leaves, like an illustrator's highlight stroke
        QuadCurve shine = new QuadCurve(x - r * 0.7, top - r * 0.6, x - r * 0.5, top - r * 1.2, x, top - r * 1.25);
        shine.setFill(null);
        shine.setStroke(Color.web("#ffffff", 0.55));
        shine.setStrokeWidth(2.5);
        shine.setStrokeLineCap(StrokeLineCap.ROUND);
        return new Group(trunk, leaves, shine);
    }

    /** A pine tree: a short trunk and three stacked triangles joined into one outlined shape. */
    private static Group pineTree(double x, double base, double size) {
        Rectangle trunk = new Rectangle(x - size * 0.04, base - size * 0.2, size * 0.08, size * 0.2);
        outlined(trunk, TRUNK, TRUNK_LINE);
        Shape needles = null;
        for (int i = 0; i < 3; i++) {
            double w = size * (0.55 - i * 0.12);
            double bottom = base - size * (0.15 + i * 0.25);
            Polygon layer = new Polygon(x - w / 2, bottom, x + w / 2, bottom, x, bottom - size * 0.4);
            needles = (needles == null) ? layer : Shape.union(needles, layer);
        }
        outlined(needles, shading(LEAVES_TOP, LEAVES_LOW), LEAVES_LINE);
        return new Group(trunk, needles);
    }

    // ===================== Ground =====================

    /** The grass strip under the track, the wavy black line, and the brown ground below it. */
    private static Node ground(double h) {
        // Each edge is a sum of waves that fit a whole number of times into the tile, so it repeats seamlessly
        DoubleUnaryOperator grassTop = x -> h * GROUND_LINE - 6 + 3 * wave(x, 4, 0) + 2 * wave(x, 9, 2);
        DoubleUnaryOperator line = x -> h * GRASS_BOTTOM + 4 * wave(x, 3, 1) + 2 * wave(x, 13, 0);

        Polygon grass = band(grassTop, line);
        grass.setFill(GRASS_LOW);
        // The top of the grass is a little darker: a see-through green laid over the brush marks
        Polygon grassShade = band(grassTop, line);
        grassShade.setFill(new LinearGradient(0, h * GROUND_LINE, 0, h * GRASS_BOTTOM, false, CycleMethod.NO_CYCLE,
                new Stop(0, GRASS_TOP), new Stop(1, Color.TRANSPARENT)));
        Polygon dirt = band(line, x -> h + 2);
        dirt.setFill(GROUND);

        Group details = new Group();
        Random random = new Random(4);
        // Little tufts of grass: three short curved blades each
        for (int i = 0; i < 14; i++) {
            double x = 40 + random.nextDouble() * (TILE_WIDTH - 80);
            double y = h * GROUND_LINE + 12 + random.nextDouble() * (h * (GRASS_BOTTOM - GROUND_LINE) - 24);
            for (int blade = -1; blade <= 1; blade++) {
                QuadCurve b = new QuadCurve(x + blade * 4, y, x + blade * 5, y - 6, x + blade * 9, y - 11 + Math.abs(blade) * 3);
                b.setFill(null);
                b.setStroke(GRASS_LINE);
                b.setStrokeWidth(1.8);
                b.setStrokeLineCap(StrokeLineCap.ROUND);
                details.getChildren().add(b);
            }
        }
        // Pebbles in the dirt
        for (int i = 0; i < 10; i++) {
            double x = 30 + random.nextDouble() * (TILE_WIDTH - 60);
            double y = h * GRASS_BOTTOM + 18 + random.nextDouble() * (h * (1 - GRASS_BOTTOM) - 26);
            double r = 4 + random.nextDouble() * 5;
            Ellipse pebble = new Ellipse(x, y, r * 1.4, r);
            outlined(pebble, shading(PEBBLE.brighter(), PEBBLE), PEBBLE_LINE);
            pebble.setStrokeWidth(1.5);
            details.getChildren().add(pebble);
        }

        // The wavy line between the grass and the dirt
        Polyline edge = new Polyline();
        for (double x = -8; x <= TILE_WIDTH + 8; x += 8) { // a little past both ends, so tiles join without a gap
            edge.getPoints().addAll(x, line.applyAsDouble(x));
        }
        edge.setStroke(Color.BLACK);
        edge.setStrokeWidth(3);
        edge.setStrokeLineCap(StrokeLineCap.ROUND);
        edge.setStrokeLineJoin(StrokeLineJoin.ROUND);
        edge.setFill(null);

        return new Group(grass, grassShade, dirt, details, edge);
    }

    /** The area between a top edge and a bottom edge across the whole tile. */
    private static Polygon band(DoubleUnaryOperator top, DoubleUnaryOperator bottom) {
        List<Double> points = new ArrayList<>();
        // Go 8px past both ends of the tile so neighbouring tiles overlap a little and no thin seam shows.
        // The edges repeat every tile, so the overlapping bits line up exactly.
        for (double x = -8; x <= TILE_WIDTH + 8; x += 8) {   // along the top, left to right
            points.add(x);
            points.add(top.applyAsDouble(x));
        }
        for (double x = TILE_WIDTH + 8; x >= -8; x -= 8) {   // back along the bottom, right to left
            points.add(x);
            points.add(bottom.applyAsDouble(x));
        }
        Polygon polygon = new Polygon();
        polygon.getPoints().setAll(points);
        return polygon;
    }

    // ===================== Helpers =====================

    /** Gives a shape its fill and a thin smooth outline, the "illustration" look. */
    private static <T extends Shape> T outlined(T shape, Paint fill, Color line) {
        shape.setFill(fill);
        shape.setStroke(line);
        shape.setStrokeWidth(OUTLINE);
        shape.setStrokeLineJoin(StrokeLineJoin.ROUND);
        return shape;
    }

    /** A fill that goes from `top` colour at the top of a shape to `bottom` colour at its bottom. */
    /** A fill that goes from `top` colour at the top of a shape to `bottom` colour at its bottom. */
    private static LinearGradient shading(Color top, Color bottom) {
        // proportional = true: 0 is the shape's top edge and 1 its bottom edge, whatever its size
        return new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE, new Stop(0, top), new Stop(1, bottom));
    }

    /**
     * A see-through "paper" texture laid over the whole background: soft light and dark blotches,
     * like watercolour soaking into paper, plus a fine grain. It has no direction, so no lines show.
     * The picture repeats every PAPER_SIZE pixels without a seam. It is made once and kept.
     */
    public static Image paperTexture() {
        if (paper == null) {
            paper = paintPaper();
        }
        return paper;
    }

    private static Image paintPaper() {
        int size = PAPER_SIZE;
        Random random = new Random(7); // the same texture every time
        // Blotches: smooth noise at three sizes, big soft ones plus smaller ones on top
        double[][] blotch = new double[size][size];
        int[] cells = {4, 8, 16};          // how many blotches across the picture
        double[] weights = {0.5, 0.3, 0.2};
        for (int octave = 0; octave < cells.length; octave++) {
            int n = cells[octave];
            double[][] grid = new double[n][n];
            for (double[] row : grid) {
                for (int i = 0; i < n; i++) {
                    row[i] = random.nextDouble() * 2 - 1;
                }
            }
            double cell = (double) size / n;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    // Blend the 4 grid values around this pixel; % n wraps round, so the picture tiles
                    int gx = (int) (x / cell);
                    int gy = (int) (y / cell);
                    double fx = smooth(x / cell - gx);
                    double fy = smooth(y / cell - gy);
                    double top = lerp(grid[gy % n][gx % n], grid[gy % n][(gx + 1) % n], fx);
                    double bottom = lerp(grid[(gy + 1) % n][gx % n], grid[(gy + 1) % n][(gx + 1) % n], fx);
                    blotch[y][x] += weights[octave] * lerp(top, bottom, fy);
                }
            }
        }
        WritableImage image = new WritableImage(size, size);
        PixelWriter pixels = image.getPixelWriter();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double v = 0.035 * blotch[y][x] + 0.025 * (random.nextDouble() - 0.5); // faint blotches + grain
                // Lighter spots are see-through white, darker spots see-through brown
                pixels.setColor(x, y, v >= 0 ? Color.color(1, 1, 1, Math.min(1, v))
                                             : Color.color(0.35, 0.25, 0.2, Math.min(1, -v)));
            }
        }
        return image;
    }

    /** Eases 0..1 so blotches blend smoothly instead of in straight lines. */
    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** A wave from -1 to 1 that fits `times` whole waves into one tile. */
    private static double wave(double x, int times, double shift) {
        return Math.sin(2 * Math.PI * times * x / TILE_WIDTH + shift);
    }
}
