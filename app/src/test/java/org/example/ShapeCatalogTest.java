package org.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Checks that the shape list matches the rules: 5 levels × 5 shapes, 4 picked per level. */
class ShapeCatalogTest {

    @Test
    void thereAre25Shapes() {
        assertEquals(25, ShapeCatalog.ALL.size());
    }

    @Test
    void namesAreUnique() {
        Set<String> seen = new HashSet<>();
        for (ShapeInfo shape : ShapeCatalog.ALL) {
            // Set.add returns false if the name was already there
            assertTrue(seen.add(shape.name()), "Duplicate shape name: " + shape.name());
        }
    }

    @Test
    void everyLevelHasAPoolOf5() {
        for (int level = 1; level <= ShapeCatalog.LEVEL_COUNT; level++) {
            assertEquals(5, ShapeCatalog.pool(level).size(), "Level " + level);
        }
    }

    @Test
    void namesAreLowercaseWithoutExtraSpaces() {
        // AnswerChecker compares against the name, so it must be tidy
        for (ShapeInfo shape : ShapeCatalog.ALL) {
            assertEquals(shape.name().trim().toLowerCase(), shape.name());
        }
    }

    @Test
    void hintsExistAndDoNotGiveAwayTheName() {
        for (ShapeInfo shape : ShapeCatalog.ALL) {
            assertFalse(shape.hint().isBlank(), "Missing hint for " + shape.name());
            assertFalse(shape.hint().toLowerCase().contains(shape.name()),
                    "Hint gives away the answer: " + shape.name());
        }
    }

    @Test
    void pickForLevelGives4DifferentShapesFromThatLevel() {
        List<ShapeInfo> picked = ShapeCatalog.pickForLevel(3, new Random());
        assertEquals(4, picked.size());
        assertEquals(4, new HashSet<>(picked).size());               // no shape twice
        assertTrue(ShapeCatalog.pool(3).containsAll(picked));       // all from level 3
    }

    @Test
    void sameSeedGivesSamePick() {
        // A fixed seed makes "random" repeatable, which is what lets us test it
        assertEquals(ShapeCatalog.pickForLevel(1, new Random(42)),
                     ShapeCatalog.pickForLevel(1, new Random(42)));
    }

    @Test
    void everyShapeCanBeDrawn() {
        // Catches a name in the catalog with no matching case in ShapeLibrary.draw
        for (ShapeInfo shape : ShapeCatalog.ALL) {
            ShapeLibrary.draw(shape.name()); // throws if the name is unknown
        }
    }

    @Test
    void everyShapeHasAFunFact() {
        for (ShapeInfo shape : ShapeCatalog.ALL) {
            assertFalse(shape.fact().isBlank(), shape.name() + " has no fun fact");
        }
    }

    @Test
    void sideAndCornerCountsMatchThePolygonNames() {
        String[] polygons = {"triangle", "square", "pentagon", "hexagon", "heptagon", "octagon", "nonagon", "decagon"};
        int[] counts = {3, 4, 5, 6, 7, 8, 9, 10};
        for (int i = 0; i < polygons.length; i++) {
            String name = polygons[i];
            ShapeInfo shape = ShapeCatalog.ALL.stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow();
            assertEquals(counts[i], shape.sides(), name + " sides");
            assertEquals(counts[i], shape.corners(), name + " corners");
        }
    }
}
