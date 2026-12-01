package org.example;

/**
 * Everything the game needs to know about one shape.
 * A record is a small class that only holds data: Java writes the constructor
 * and the name(), level() and hint() getters for us.
 *
 * @param name  what the player must type, e.g. "triangle" (also used by ShapeLibrary.draw)
 * @param level 1 (basic) to 5 (complex)
 * @param hint  shown after the 2nd wrong answer in a level; it must not give away the name
 */
public record ShapeInfo(String name, int level, String hint) {}
