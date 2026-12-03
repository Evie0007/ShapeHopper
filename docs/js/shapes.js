/**
 * Drawings of all 25 shapes (ShapeLibrary.java), as SVG.
 * Each is centred at (0, 0) and about 80px across, with the black "sketch" outline from style.css.
 */
import { svg } from "./dom.js";

/** Soft pastel colours for filling shapes. */
export const SOFT_COLOURS = [
    "#ffd6d6", // pink
    "#ffe2bf", // peach
    "#fff1a8", // butter yellow
    "#d3f2c4", // mint
    "#c9e6ff", // sky blue
    "#dccdff", // lavender
    "#ffd0ea", // rose
    "#c6efe9", // aqua
];

/** Gives a shape the black-outline look (Theme.sketch in Java). */
export function sketch(element) {
    element.classList.add("sketch");
    return element;
}

/** "x1,y1 x2,y2 ..." from a flat list of numbers, the form SVG polygons use. */
function points(...numbers) {
    const pairs = [];
    for (let i = 0; i < numbers.length; i += 2) {
        pairs.push(`${numbers[i]},${numbers[i + 1]}`);
    }
    return pairs.join(" ");
}

const polygon = (...numbers) => sketch(svg("polygon", { points: points(...numbers) }));
const path = d => sketch(svg("path", { d }));

/** Returns the named shape's drawing. */
export function draw(name) {
    switch (name) {
        case "triangle": return polygon(0, -40, 42, 32, -42, 32);
        case "circle": return sketch(svg("circle", { r: 38 }));
        case "square": return sketch(svg("rect", { x: -35, y: -35, width: 70, height: 70 }));
        case "star": return sketch(svg("polygon", { points: star(42, 18) }));
        case "trapezium": return polygon(-24, -28, 24, -28, 44, 28, -44, 28);
        case "oval": return sketch(svg("ellipse", { rx: 30, ry: 40 }));
        case "rhombus": return polygon(0, -44, 32, 0, 0, 44, -32, 0);
        case "hexagon": return sketch(svg("polygon", { points: regularPolygon(6, 40) }));
        case "rectangle": return sketch(svg("rect", { x: -48, y: -28, width: 96, height: 56 }));
        case "pentagon": return sketch(svg("polygon", { points: regularPolygon(5, 42) }));
        case "cross": return polygon(-12, -40, 12, -40, 12, -12, 40, -12, 40, 12, 12, 12,
            12, 40, -12, 40, -12, 12, -40, 12, -40, -12, -12, -12);
        // Two circles in one path; "evenodd" leaves the inner one as a real hole that the fill skips
        case "ring": {
            const ring = path("M 38 0 A 38 38 0 1 0 -38 0 A 38 38 0 1 0 38 0 Z "
                + "M 18 0 A 18 18 0 1 0 -18 0 A 18 18 0 1 0 18 0 Z");
            ring.setAttribute("fill-rule", "evenodd");
            return ring;
        }
        // Top half of a circle (centre 0, 18), closed with a straight bottom edge
        case "semicircle": return path("M 44 18 A 44 44 0 0 0 -44 18 Z");
        case "parallelogram": return polygon(-22, -28, 50, -28, 22, 28, -50, 28);

        // Added for the 25-shape game
        // M = move to the bottom point, C = curve (two control points, then the end point), Z = close
        case "heart": return path("M 0 38 C -62 0 -34 -48 0 -20 C 34 -48 62 0 0 38 Z");
        case "arrow": return polygon(-44, -12, 8, -12, 8, -32, 44, 0, 8, 32, 8, 12, -44, 12);
        case "crescent": return path(crescent(38, 18, -10, 32)); // a circle with a bite taken out
        case "kite": return polygon(0, -44, 30, -12, 0, 44, -30, -12);
        case "right triangle": return polygon(-36, -36, -36, 36, 36, 36);
        // A pizza slice: the square corner at bottom left (-36, 36), the curve at top right
        case "quarter circle": return path("M -36 36 L 36 36 A 72 72 0 0 0 -36 -36 Z");
        case "heptagon": return sketch(svg("polygon", { points: regularPolygon(7, 42) }));
        case "octagon": return sketch(svg("polygon", { points: regularPolygon(8, 42) }));
        case "nonagon": return sketch(svg("polygon", { points: regularPolygon(9, 42) }));
        case "decagon": return sketch(svg("polygon", { points: regularPolygon(10, 42) }));
        case "chevron": return polygon(-36, -38, -6, -38, 34, 0, -6, 38, -36, 38, 4, 0);
        default: throw new Error("Unknown shape: " + name);
    }
}

/** The named shape, filled with `fill` inside its black outline. */
export function drawFilled(name, fill) {
    const drawing = draw(name);
    fillAll(drawing, fill);
    return drawing;
}

/** A random soft colour that is different from `notThis` (pass null to allow any). */
export function randomSoftColour(notThis) {
    let colour;
    do {
        colour = SOFT_COLOURS[Math.floor(Math.random() * SOFT_COLOURS.length)];
    } while (colour === notThis);
    return colour;
}

/**
 * Fills a shape, or every shape inside a group (null = no fill). An inline style is used because
 * the "sketch" style in style.css makes the fill transparent, and inline styles win over the stylesheet.
 */
export function fillAll(element, fill) {
    if (element.tagName === "g") {
        [...element.children].forEach(child => fillAll(child, fill));
    } else {
        element.style.fill = fill ?? "";
    }
}

/** Equal sides, one corner pointing up (pentagon, hexagon, ...). */
function regularPolygon(sides, radius) {
    const numbers = [];
    for (let i = 0; i < sides; i++) {
        const angle = (i * 360 / sides - 90) * Math.PI / 180;
        numbers.push(radius * Math.cos(angle), radius * Math.sin(angle));
    }
    return points(...numbers);
}

/** 10 corners alternating between far from and close to the centre. */
function star(outer, inner) {
    const numbers = [];
    for (let i = 0; i < 10; i++) {
        const radius = i % 2 === 0 ? outer : inner;
        const angle = (i * 36 - 90) * Math.PI / 180;
        numbers.push(radius * Math.cos(angle), radius * Math.sin(angle));
    }
    return points(...numbers);
}

/**
 * A circle of radius R at (0, 0) with a circle of radius r at (cx, cy) cut out of it.
 * Java uses Shape.subtract; SVG has no such thing, so this works out the two points where the
 * circles cross and draws the outline as two arcs: round the big circle, then back along the small one.
 */
function crescent(R, cx, cy, r) {
    const d = Math.hypot(cx, cy);                 // distance between the centres
    const a = (R * R - r * r + d * d) / (2 * d);  // from the big centre to the line joining the crossing points
    const h = Math.sqrt(R * R - a * a);           // half the distance between the crossing points
    const ux = cx / d, uy = cy / d;               // direction from the big centre to the small one
    const baseX = a * ux, baseY = a * uy;
    const p1 = [baseX - h * uy, baseY + h * ux];
    const p2 = [baseX + h * uy, baseY - h * ux];
    // The part of the small circle inside the big one is less than half the small circle when
    // the crossing line is beyond the small centre (a > d)
    const smallLarge = a > d ? 1 : 0;
    const f = n => n.toFixed(2);
    return `M ${f(p2[0])} ${f(p2[1])} A ${R} ${R} 0 1 0 ${f(p1[0])} ${f(p1[1])} `
        + `A ${r} ${r} 0 ${smallLarge} 1 ${f(p2[0])} ${f(p2[1])} Z`;
}
