/**
 * All 25 shapes (ShapeCatalog.java) and the answer check (AnswerChecker.java).
 * Each entry: name, level, hint, straight sides, corners, fun fact (shown in the Shape Gallery).
 */

export const LEVEL_COUNT = 5;
export const SHAPES_PER_LEVEL = 4; // the game picks 4 of the 5 in each pool

const shape = (name, level, hint, sides, corners, fact) => ({ name, level, hint, sides, corners, fact });

/** Every shape, from basic to complex. The gallery shows them in this order. */
export const ALL = [
    // Level 1: everyday basics
    shape("circle", 1, "Perfectly round, with no corners",
        0, 0, "Every point on its edge is the same distance from the centre."),
    shape("square", 1, "4 equal sides and 4 right angles",
        4, 4, "A square is a special rectangle and a special rhombus at the same time."),
    shape("triangle", 1, "3 straight sides",
        3, 3, "Its three angles always add up to 180 degrees."),
    shape("rectangle", 1, "4 square corners, with one pair of sides longer",
        4, 4, "Doors, phones and books are usually rectangles."),
    shape("oval", 1, "Round but stretched, like an egg",
        0, 0, "Planets travel around the Sun on oval-shaped paths."),

    // Level 2: familiar symbols
    shape("star", 2, "5 points sticking out",
        10, 10, "This star has 5 points sticking out and 5 corners pointing in."),
    shape("heart", 2, "The symbol people use for love",
        0, 2, "The heart symbol looks nothing like a real heart!"),
    shape("cross", 2, "Two bars meeting in the middle, like a plus sign",
        12, 12, "It can be built from 5 equal squares."),
    shape("semicircle", 2, "Half of a round shape, with one flat side",
        1, 2, "Two of them put together make a full circle."),
    shape("arrow", 2, "Points the way to go",
        7, 7, "It is a rectangle with a triangle stuck on the end."),

    // Level 3: counting sides and curves
    shape("ring", 3, "Round, with a hole in the middle",
        0, 0, "Mathematicians call this shape an annulus."),
    shape("crescent", 3, "The moon when it is thin",
        0, 2, "You can make it by cutting one circle out of another."),
    shape("rhombus", 3, "4 equal sides, tilted like a diamond",
        4, 4, "Its two diagonals always cross at a right angle."),
    shape("pentagon", 3, "5 equal sides",
        5, 5, "The Pentagon building in the USA is named after its shape."),
    shape("hexagon", 3, "6 equal sides, like a honeycomb cell",
        6, 6, "Bees build hexagon cells because they fit together with no gaps."),

    // Level 4: four-sided look-alikes and slices
    shape("trapezium", 4, "4 sides, but only one pair is parallel",
        4, 4, "In the USA it is called a trapezoid."),
    shape("parallelogram", 4, "4 sides; opposite sides are parallel and it leans over",
        4, 4, "Rectangles, squares and rhombuses are all parallelograms too."),
    shape("kite", 4, "4 sides: two short ones on top, two long ones below",
        4, 4, "It is named after the flying toy it looks like."),
    shape("right triangle", 4, "3 sides, with one square corner",
        3, 3, "Its longest side is called the hypotenuse."),
    shape("quarter circle", 4, "A slice of a round shape with one square corner",
        2, 3, "Four of them put together make a full circle."),

    // Level 5: many sides
    shape("heptagon", 5, "7 equal sides",
        7, 7, "The UK 50p coin is a heptagon with slightly curved sides."),
    shape("octagon", 5, "8 equal sides, like a stop sign",
        8, 8, "Stop signs in most countries are octagons."),
    shape("nonagon", 5, "9 equal sides",
        9, 9, "It is also called an enneagon, from the Greek word for nine."),
    shape("decagon", 5, "10 equal sides",
        10, 10, "Its name comes from deka, the Greek word for ten."),
    shape("chevron", 5, "Like a > sign drawn thick",
        6, 6, "Chevron signs on roads show drivers which way a bend goes."),
];

/** The 5 shapes in one level's pool. */
export function pool(level) {
    return ALL.filter(s => s.level === level);
}

/** The 4 shapes for one play of a level, in random order (one shape of the 5 is left out). */
export function pickForLevel(level) {
    const shuffled = [...pool(level)];
    for (let i = shuffled.length - 1; i > 0; i--) { // Fisher-Yates shuffle, like Collections.shuffle
        const j = Math.floor(Math.random() * (i + 1));
        [shuffled[i], shuffled[j]] = [shuffled[j], shuffled[i]];
    }
    return shuffled.slice(0, SHAPES_PER_LEVEL);
}

/** True if the typed answer names the shape, ignoring capitals and spaces at the ends. */
export function isCorrect(typed, shapeName) {
    return typed != null && typed.trim().toLowerCase() === shapeName.toLowerCase();
}

/** True if the answer is empty or only spaces, so the engine can ignore it. */
export function isBlank(typed) {
    return typed == null || typed.trim() === "";
}
