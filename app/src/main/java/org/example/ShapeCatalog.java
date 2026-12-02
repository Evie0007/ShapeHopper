package org.example;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * All 25 shapes in the game: 5 levels with a pool of 5 shapes each.
 * Plain Java with no JavaFX, so the engine and the tests can use it without a window.
 * To change a shape's level, hint or gallery details, edit the list below.
 * Each entry: name, level, hint, straight sides, corners, fun fact (shown in the Shape Gallery).
 */
public class ShapeCatalog {

    public static final int LEVEL_COUNT = 5;
    public static final int SHAPES_PER_LEVEL = 4; // the game picks 4 of the 5 in each pool

    /** Every shape, from basic to complex. The gallery shows them in this order. */
    public static final List<ShapeInfo> ALL = List.of(
            // Level 1: everyday basics
            new ShapeInfo("circle",         1, "Perfectly round, with no corners",
                    0, 0, "Every point on its edge is the same distance from the centre."),
            new ShapeInfo("square",         1, "4 equal sides and 4 right angles",
                    4, 4, "A square is a special rectangle and a special rhombus at the same time."),
            new ShapeInfo("triangle",       1, "3 straight sides",
                    3, 3, "Its three angles always add up to 180 degrees."),
            new ShapeInfo("rectangle",      1, "4 square corners, with one pair of sides longer",
                    4, 4, "Doors, phones and books are usually rectangles."),
            new ShapeInfo("oval",           1, "Round but stretched, like an egg",
                    0, 0, "Planets travel around the Sun on oval-shaped paths."),

            // Level 2: familiar symbols
            new ShapeInfo("star",           2, "5 points sticking out",
                    10, 10, "This star has 5 points sticking out and 5 corners pointing in."),
            new ShapeInfo("heart",          2, "The symbol people use for love",
                    0, 2, "The heart symbol looks nothing like a real heart!"),
            new ShapeInfo("cross",          2, "Two bars meeting in the middle, like a plus sign",
                    12, 12, "It can be built from 5 equal squares."),
            new ShapeInfo("semicircle",     2, "Half of a round shape, with one flat side",
                    1, 2, "Two of them put together make a full circle."),
            new ShapeInfo("arrow",          2, "Points the way to go",
                    7, 7, "It is a rectangle with a triangle stuck on the end."),

            // Level 3: counting sides and curves
            new ShapeInfo("ring",           3, "Round, with a hole in the middle",
                    0, 0, "Mathematicians call this shape an annulus."),
            new ShapeInfo("crescent",       3, "The moon when it is thin",
                    0, 2, "You can make it by cutting one circle out of another."),
            new ShapeInfo("rhombus",        3, "4 equal sides, tilted like a diamond",
                    4, 4, "Its two diagonals always cross at a right angle."),
            new ShapeInfo("pentagon",       3, "5 equal sides",
                    5, 5, "The Pentagon building in the USA is named after its shape."),
            new ShapeInfo("hexagon",        3, "6 equal sides, like a honeycomb cell",
                    6, 6, "Bees build hexagon cells because they fit together with no gaps."),

            // Level 4: four-sided look-alikes and slices
            new ShapeInfo("trapezium",      4, "4 sides, but only one pair is parallel",
                    4, 4, "In the USA it is called a trapezoid."),
            new ShapeInfo("parallelogram",  4, "4 sides; opposite sides are parallel and it leans over",
                    4, 4, "Rectangles, squares and rhombuses are all parallelograms too."),
            new ShapeInfo("kite",           4, "4 sides: two short ones on top, two long ones below",
                    4, 4, "It is named after the flying toy it looks like."),
            new ShapeInfo("right triangle", 4, "3 sides, with one square corner",
                    3, 3, "Its longest side is called the hypotenuse."),
            new ShapeInfo("quarter circle", 4, "A slice of a round shape with one square corner",
                    2, 3, "Four of them put together make a full circle."),

            // Level 5: many sides
            new ShapeInfo("heptagon",       5, "7 equal sides",
                    7, 7, "The UK 50p coin is a heptagon with slightly curved sides."),
            new ShapeInfo("octagon",        5, "8 equal sides, like a stop sign",
                    8, 8, "Stop signs in most countries are octagons."),
            new ShapeInfo("nonagon",        5, "9 equal sides",
                    9, 9, "It is also called an enneagon, from the Greek word for nine."),
            new ShapeInfo("decagon",        5, "10 equal sides",
                    10, 10, "Its name comes from deka, the Greek word for ten."),
            new ShapeInfo("chevron",        5, "Like a > sign drawn thick",
                    6, 6, "Chevron signs on roads show drivers which way a bend goes."));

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
