package org.example;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * All 25 shapes in the game: 5 levels with a pool of 5 shapes each.
 * Plain Java with no JavaFX, so the engine and the tests can use it without a window.
 * To change a shape's level or hint, edit the list below.
 */
public class ShapeCatalog {

    public static final int LEVEL_COUNT = 5;
    public static final int SHAPES_PER_LEVEL = 4; // the game picks 4 of the 5 in each pool

    /** Every shape, from basic to complex. The gallery shows them in this order. */
    public static final List<ShapeInfo> ALL = List.of(
            // Level 1: everyday basics
            new ShapeInfo("circle",         1, "Perfectly round, with no corners"),
            new ShapeInfo("square",         1, "4 equal sides and 4 right angles"),
            new ShapeInfo("triangle",       1, "3 straight sides"),
            new ShapeInfo("rectangle",      1, "4 square corners, with one pair of sides longer"),
            new ShapeInfo("oval",           1, "Round but stretched, like an egg"),

            // Level 2: familiar symbols
            new ShapeInfo("star",           2, "5 points sticking out"),
            new ShapeInfo("heart",          2, "The symbol people use for love"),
            new ShapeInfo("cross",          2, "Two bars meeting in the middle, like a plus sign"),
            new ShapeInfo("semicircle",     2, "Half of a round shape, with one flat side"),
            new ShapeInfo("arrow",          2, "Points the way to go"),

            // Level 3: counting sides and curves
            new ShapeInfo("ring",           3, "Round, with a hole in the middle"),
            new ShapeInfo("crescent",       3, "The moon when it is thin"),
            new ShapeInfo("rhombus",        3, "4 equal sides, tilted like a diamond"),
            new ShapeInfo("pentagon",       3, "5 equal sides"),
            new ShapeInfo("hexagon",        3, "6 equal sides, like a honeycomb cell"),

            // Level 4: four-sided look-alikes and slices
            new ShapeInfo("trapezium",      4, "4 sides, but only one pair is parallel"),
            new ShapeInfo("parallelogram",  4, "4 sides; opposite sides are parallel and it leans over"),
            new ShapeInfo("kite",           4, "4 sides: two short ones on top, two long ones below"),
            new ShapeInfo("right triangle", 4, "3 sides, with one square corner"),
            new ShapeInfo("quarter circle", 4, "A slice of a round shape with one square corner"),

            // Level 5: many sides
            new ShapeInfo("heptagon",       5, "7 equal sides"),
            new ShapeInfo("octagon",        5, "8 equal sides, like a stop sign"),
            new ShapeInfo("nonagon",        5, "9 equal sides"),
            new ShapeInfo("decagon",        5, "10 equal sides"),
            new ShapeInfo("chevron",        5, "Like a > sign drawn thick"));

    // Only static members, so nobody needs to create a ShapeCatalog object.
    private ShapeCatalog() {}

    /** The 5 shapes in one level's pool, e.g. pool(1) is circle, square, triangle, rectangle, oval. */
    public static List<ShapeInfo> pool(int level) {
        return ALL.stream()
                .filter(shape -> shape.level() == level) // keep only this level's shapes
                .toList();
    }

    /**
     * The 4 shapes for one play of a level, in random order.
     * The Random is passed in so tests can use a fixed seed and get the same result every time.
     */
    public static List<ShapeInfo> pickForLevel(int level, Random random) {
        List<ShapeInfo> shuffled = new ArrayList<>(pool(level)); // a copy we are allowed to change
        Collections.shuffle(shuffled, random);                    // random order
        return List.copyOf(shuffled.subList(0, SHAPES_PER_LEVEL)); // first 4; one shape is left out
    }
}
