package org.example;

/**
 * Everything the game needs to know about one shape.
 * A record is a small class that only holds data: Java writes the constructor
 * and the getters (name(), level(), hint() ...) for us.
 *
 * @param name    what the player must type, e.g. "triangle" (also used by ShapeLibrary.draw)
 * @param level   1 (basic) to 5 (complex)
 * @param hint    shown after the 2nd wrong answer in a level; it must not give away the name
 * @param sides   how many straight sides it has (curved edges don't count)
 * @param corners how many corners (sharp points) it has
 * @param fact    a fun fact shown in the Shape Gallery's details panel
 */
public record ShapeInfo(String name, int level, String hint, int sides, int corners, String fact) {}
