/**
 * The scrolling background behind the game (Scenery.java), drawn like a storybook illustration:
 * solid shapes with smooth curves, soft top-to-bottom shading, a thin darker outline,
 * and a paper texture over everything so it looks painted rather than printed.
 *
 * It is made of layers that move at different speeds (parallax): far things like clouds move
 * slowly and the ground moves fastest, which makes the world look deep.
 *
 * Each layer is drawn once as a "tile" TILE_WIDTH pixels wide, and copies of it (SVG <use>) sit
 * side by side and slide left. Everything in a tile repeats exactly every TILE_WIDTH pixels,
 * so you never see where two copies meet.
 */
import { svg } from "./dom.js";
import { JavaRandom } from "./javaRandom.js";

/** Where the track is, as a fraction of the play area's height. */
export const GROUND_LINE = 0.72;
/** Where the grass ends and the brown ground (with the wavy black line) begins. */
export const GRASS_BOTTOM = 0.86;

const TILE_WIDTH = 1600; // pixels
const OUTLINE = 2;       // width of the outlines, in pixels
const PAPER_SIZE = 256;  // the paper texture repeats every 256 pixels

// Colours. Each thing has a lighter top, a darker bottom and an outline colour.
export const SKY_TOP = "#cdeef3"; // the game screen paints the bar above the play area with it too
const SKY_LOW = "#f4fbf2";
const SUN = "#ffe08a";
const SUN_LINE = "#f2b84b";
const CLOUD_LINE = "#b9d6e0";
const MOUNTAIN_TOP = "#b8d9dc";
const MOUNTAIN_LOW = "#d3e8e2";
const MOUNTAIN_LINE = "#8fb5b8";
const HILL_TOP = "#a8e0a0";
const HILL_LOW = "#8fd08f";
const HILL_LINE = "#62a96a";
const LEAVES_TOP = "#7fcf7a";
const LEAVES_LOW = "#58b562";
const LEAVES_LINE = "#3c8a4a";
const TRUNK = "#a07a62";
const TRUNK_LINE = "#6e4f3e";
const GRASS_TOP = "#9fdc9a";
const GRASS_LOW = "#bfe9b8";
const GRASS_LINE = "#5fae67";
export const GROUND = "#9c7f80"; // the game screen paints the bar under the answer box with it too
const PEBBLE = "#b39a9a";
const PEBBLE_LIGHT = "#ffdbdb";  // Color.brighter() of PEBBLE in JavaFX
const PEBBLE_LINE = "#7a6264";

let paperUrl = null; // the paper texture as a picture, made the first time it is needed

export class Scenery {

    constructor() {
        this.defs = svg("defs");  // gradients, clip shapes and the tiles; rebuilt on every resize
        this.sky = svg("rect");
        this.sun = svg("g");       // stays still: it is very far away
        this.paperOverlay = svg("rect", { fill: "url(#paper)" }); // the paper texture, on top of everything
        this.root = svg("g", { class: "scenery" }, [this.defs, this.sky, this.sun]);
        this.layers = [
            { speed: 0.05, maker: h => this.clouds(h) },   // far away: slowest
            { speed: 0.15, maker: h => this.mountains(h) },
            { speed: 0.3, maker: h => this.hills(h) },
            { speed: 0.55, maker: h => this.trees(h) },
            { speed: 1.0, maker: h => this.ground(h) },    // same speed as the shapes and cracks
        ];
        for (const layer of this.layers) {
            layer.copies = svg("g");
            this.root.append(layer.copies); // first added = furthest back
        }
        this.root.append(this.paperOverlay); // last added = in front
    }

    /** Redraws every layer for the new size and puts enough copies side by side to fill the width. */
    resize(width, height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        this.defs.replaceChildren(paperPattern(),
            // A soft blur for the sun's glow
            svg("filter", { id: "sun-glow", x: "-50%", y: "-50%", width: "200%", height: "200%" },
                [svg("feGaussianBlur", { stdDeviation: height * 0.065 * 0.5 / 3 })]));
        this.gradientCount = 0;
        this.gradients = new Map();

        setAttrs(this.sky, { width, height, fill: this.shading(SKY_TOP, SKY_LOW) });
        setAttrs(this.paperOverlay, { width, height });
        this.drawSun(width * 0.85, height * 0.16, height * 0.065);

        const count = Math.ceil(width / TILE_WIDTH) + 1; // one extra to cover the gap while sliding
        this.layers.forEach((layer, index) => {
            // Draw the tile once, then show it several times side by side
            const tile = layer.maker(height);
            tile.id = "tile-" + index;
            this.defs.append(tile);
            layer.copies.replaceChildren();
            // Start one tile to the left, so something hanging over a tile's edge is never cut off
            for (let i = -1; i < count; i++) {
                layer.copies.append(svg("use", { href: "#tile-" + index, x: i * TILE_WIDTH }));
            }
        });
    }

    /** Moves every layer for a world that has scrolled `distance` pixels so far. */
    scrollTo(distance) {
        for (const layer of this.layers) {
            const offset = (distance * layer.speed) % TILE_WIDTH; // wraps back to 0 after one tile
            layer.copies.setAttribute("transform", `translate(${-offset} 0)`);
        }
    }

    // ===================== Sun and clouds =====================

    /** A round sun with a soft glow around it. */
    drawSun(x, y, r) {
        const glow = svg("circle", { cx: x, cy: y, r: r * 1.6, fill: "#fff3c4", "fill-opacity": 0.6,
            filter: "url(#sun-glow)" });
        const disc = outlined(svg("circle", { cx: x, cy: y, r }), this.shading("#fff0b0", SUN), SUN_LINE);
        this.sun.replaceChildren(glow, disc);
    }

    /** Puffy clouds: a few circles joined into one shape, flat along the bottom, with a pale blue outline. */
    clouds(h) {
        const random = new JavaRandom(1); // same seed every time, so the clouds don't jump on resize
        const group = svg("g");
        for (let i = 0; i < 4; i++) {
            const x = TILE_WIDTH * (i + random.nextDouble() * 0.6) / 4;
            const y = h * (0.12 + random.nextDouble() * 0.18);
            const size = h * (0.035 + random.nextDouble() * 0.02);

            const parts = [svg("rect", { x, y: y - size * 0.6, width: size * 4.2, height: size * 0.6 })]; // the flat base
            [0.8, 1.25, 1.0, 0.7].forEach((bump, b) => {                                                  // puffs, left to right
                const r = size * bump;
                parts.push(svg("circle", { cx: x + size * (0.6 + b), cy: y - r * 0.6, r }));
            });
            const top = y - size * 2; // the top of the biggest puff
            group.append(this.union(parts, this.shadingBetween("#ffffff", "#eef7fa", top, y), CLOUD_LINE));
        }
        return group;
    }

    // ===================== Mountains and hills =====================

    /** Far-away mountains: pale, with smooth peaks and snow caps on the tallest ones. */
    mountains(h) {
        const random = new JavaRandom(5);
        const group = svg("g");
        const base = h * GROUND_LINE + 8;
        for (let i = 0; i < 4; i++) {
            const x = TILE_WIDTH * (i + random.nextDouble() * 0.5) / 4;
            const height = h * (0.36 + random.nextDouble() * 0.18);
            const width = 380 + random.nextDouble() * 180;
            const d = peak(x, base, width, height);
            group.append(outlined(svg("path", { d }), this.shading(MOUNTAIN_TOP, MOUNTAIN_LOW), MOUNTAIN_LINE));

            if (height > h * 0.40) {
                // Snow: the top part of the mountain, cut off by a wavy line.
                // The wavy shape is clipped to the mountain's outline (Shape.intersect in Java).
                const snowLine = base - height * 0.78;
                const cut = [x - width, base - height - 10, x + width, base - height - 10];
                for (let k = 8; k >= -8; k--) { // the wavy bottom edge, right to left
                    cut.push(x + k * width / 32, snowLine + (k % 2 === 0 ? 6 : -4));
                }
                const clipId = `snow-${i}`;
                this.defs.append(svg("clipPath", { id: clipId }, [svg("path", { d })]));
                const snow = svg("polygon", { points: pairs(cut), "clip-path": `url(#${clipId})` });
                // A double-width outline: the clip cuts off the outer half, leaving a normal one on the wavy edge
                outlined(snow, this.shadingBetween("#ffffff", "#eef6f7", base - height, snowLine + 6), MOUNTAIN_LINE);
                snow.setAttribute("stroke-width", OUTLINE * 2);
                group.append(snow);
                // Draw the mountain's outline again on top, where the snow covered half of it
                group.append(svg("path", { d, fill: "none", stroke: MOUNTAIN_LINE, "stroke-width": OUTLINE,
                    "stroke-linejoin": "round" }));
            }
        }
        return group;
    }

    /** Gentle rolling hills between the mountains and the trees. */
    hills(h) {
        const random = new JavaRandom(2);
        const group = svg("g");
        const base = h * GROUND_LINE + 8; // feet hidden behind the grass
        const count = 5;
        for (let i = 0; i < count; i++) {
            const x = TILE_WIDTH * (i + random.nextDouble() * 0.6) / count;
            const height = h * (0.08 + random.nextDouble() * 0.12);
            const width = 320 + random.nextDouble() * 200;
            group.append(outlined(svg("path", { d: mound(x, base, width, height) }),
                this.shading(HILL_TOP, HILL_LOW), HILL_LINE));
        }
        return group;
    }

    // ===================== Trees =====================

    /** Round trees and pine trees along the track, in groups of 1 to 3 with gaps between. */
    trees(h) {
        const random = new JavaRandom(6);
        const group = svg("g");
        const base = h * GROUND_LINE + 4;
        let x = 60;
        while (x < TILE_WIDTH - 120) { // stop early, so no tree is cut at the tile's edge
            const inGroup = 1 + random.nextInt(3);
            for (let i = 0; i < inGroup; i++) {
                const size = h * (0.11 + random.nextDouble() * 0.06);
                group.append(random.nextDouble() < 0.35 ? this.pineTree(x, base, size) : this.roundTree(x, base, size));
                x += size * (0.75 + random.nextDouble() * 0.4);
            }
            x += 180 + random.nextDouble() * 260; // a gap before the next group
        }
        return group;
    }

    /** A trunk with a fluffy top: overlapping circles joined into one outlined shape. */
    roundTree(x, base, size) {
        const r = size * 0.3;
        const top = base - size * 0.55; // the middle of the leaves
        const trunk = outlined(svg("rect", { x: x - size * 0.05, y: top, width: size * 0.1, height: base - top }),
            TRUNK, TRUNK_LINE);
        const leaves = this.union([
            svg("circle", { cx: x - r * 0.75, cy: top, r: r * 0.8 }),
            svg("circle", { cx: x + r * 0.75, cy: top, r: r * 0.8 }),
            svg("circle", { cx: x, cy: top - r * 0.6, r }),
        ], this.shadingBetween(LEAVES_TOP, LEAVES_LOW, top - r * 1.6, top + r * 0.8), LEAVES_LINE);
        // A small curved line on the leaves, like an illustrator's highlight stroke
        const shine = svg("path", {
            d: `M ${x - r * 0.7} ${top - r * 0.6} Q ${x - r * 0.5} ${top - r * 1.2} ${x} ${top - r * 1.25}`,
            fill: "none", stroke: "#ffffff", "stroke-opacity": 0.55, "stroke-width": 2.5, "stroke-linecap": "round",
        });
        return svg("g", {}, [trunk, leaves, shine]);
    }

    /** A pine tree: a short trunk and three stacked triangles joined into one outlined shape. */
    pineTree(x, base, size) {
        const trunk = outlined(svg("rect", { x: x - size * 0.04, y: base - size * 0.2, width: size * 0.08, height: size * 0.2 }),
            TRUNK, TRUNK_LINE);
        const layers = [];
        for (let i = 0; i < 3; i++) {
            const w = size * (0.55 - i * 0.12);
            const bottom = base - size * (0.15 + i * 0.25);
            layers.push(svg("polygon", { points: pairs([x - w / 2, bottom, x + w / 2, bottom, x, bottom - size * 0.4]) }));
        }
        const needles = this.union(layers,
            this.shadingBetween(LEAVES_TOP, LEAVES_LOW, base - size * 1.05, base - size * 0.15), LEAVES_LINE);
        return svg("g", {}, [trunk, needles]);
    }

    // ===================== Ground =====================

    /** The grass strip under the track, the wavy black line, and the brown ground below it. */
    ground(h) {
        // Each edge is a sum of waves that fit a whole number of times into the tile, so it repeats seamlessly
        const grassTop = x => h * GROUND_LINE - 6 + 3 * wave(x, 4, 0) + 2 * wave(x, 9, 2);
        const line = x => h * GRASS_BOTTOM + 4 * wave(x, 3, 1) + 2 * wave(x, 13, 0);

        const grass = svg("polygon", { points: band(grassTop, line), fill: GRASS_LOW });
        // The top of the grass is a little darker: a see-through green fading out towards the bottom
        const shadeId = "grass-shade";
        this.defs.append(svg("linearGradient", { id: shadeId, gradientUnits: "userSpaceOnUse",
            x1: 0, y1: h * GROUND_LINE, x2: 0, y2: h * GRASS_BOTTOM }, [
            svg("stop", { offset: 0, "stop-color": GRASS_TOP }),
            svg("stop", { offset: 1, "stop-color": GRASS_TOP, "stop-opacity": 0 }),
        ]));
        const grassShade = svg("polygon", { points: band(grassTop, line), fill: `url(#${shadeId})` });
        const dirt = svg("polygon", { points: band(line, () => h + 2), fill: GROUND });

        const details = svg("g");
        const random = new JavaRandom(4);
        // Little tufts of grass: three short curved blades each
        for (let i = 0; i < 14; i++) {
            const x = 40 + random.nextDouble() * (TILE_WIDTH - 80);
            const y = h * GROUND_LINE + 12 + random.nextDouble() * (h * (GRASS_BOTTOM - GROUND_LINE) - 24);
            for (let blade = -1; blade <= 1; blade++) {
                details.append(svg("path", {
                    d: `M ${x + blade * 4} ${y} Q ${x + blade * 5} ${y - 6} ${x + blade * 9} ${y - 11 + Math.abs(blade) * 3}`,
                    fill: "none", stroke: GRASS_LINE, "stroke-width": 1.8, "stroke-linecap": "round",
                }));
            }
        }
        // Pebbles in the dirt
        for (let i = 0; i < 10; i++) {
            const x = 30 + random.nextDouble() * (TILE_WIDTH - 60);
            const y = h * GRASS_BOTTOM + 18 + random.nextDouble() * (h * (1 - GRASS_BOTTOM) - 26);
            const r = 4 + random.nextDouble() * 5;
            const pebble = outlined(svg("ellipse", { cx: x, cy: y, rx: r * 1.4, ry: r }),
                this.shading(PEBBLE_LIGHT, PEBBLE), PEBBLE_LINE);
            pebble.setAttribute("stroke-width", 1.5);
            details.append(pebble);
        }

        // The wavy line between the grass and the dirt
        const edge = [];
        for (let x = -8; x <= TILE_WIDTH + 8; x += 8) { // a little past both ends, so tiles join without a gap
            edge.push(x, line(x));
        }
        const edgeLine = svg("polyline", { points: pairs(edge), fill: "none", stroke: "black", "stroke-width": 3,
            "stroke-linecap": "round", "stroke-linejoin": "round" });

        return svg("g", {}, [grass, grassShade, dirt, details, edgeLine]);
    }

    // ===================== Helpers =====================

    /**
     * Several parts drawn as one joined-up shape with a single outline (Shape.union in Java).
     * The trick: first every part with a thick outline, then every part again with only its fill on top.
     * The fills cover the outlines inside the shape, so only the outer edge is left.
     */
    union(parts, fill, line) {
        const under = parts.map(p => {
            const copy = p.cloneNode();
            setAttrs(copy, { fill: line, stroke: line, "stroke-width": OUTLINE * 1.5, "stroke-linejoin": "round" });
            return copy;
        });
        parts.forEach(p => p.setAttribute("fill", fill));
        return svg("g", {}, [...under, ...parts]);
    }

    /** A fill that goes from `top` colour at the top of a shape to `bottom` colour at its bottom. */
    shading(top, bottom) {
        const key = `${top}|${bottom}`;
        if (!this.gradients.has(key)) {
            const id = "shade-" + this.gradientCount++;
            // The default units: 0 is the shape's top edge and 1 its bottom edge, whatever its size
            this.defs.append(svg("linearGradient", { id, x1: 0, y1: 0, x2: 0, y2: 1 }, [
                svg("stop", { offset: 0, "stop-color": top }),
                svg("stop", { offset: 1, "stop-color": bottom }),
            ]));
            this.gradients.set(key, `url(#${id})`);
        }
        return this.gradients.get(key);
    }

    /** Like shading(), but between two fixed heights; used for joined-up shapes made of several parts. */
    shadingBetween(top, bottom, y1, y2) {
        const id = "shade-" + this.gradientCount++;
        this.defs.append(svg("linearGradient", { id, gradientUnits: "userSpaceOnUse", x1: 0, y1, x2: 0, y2 }, [
            svg("stop", { offset: 0, "stop-color": top }),
            svg("stop", { offset: 1, "stop-color": bottom }),
        ]));
        return `url(#${id})`;
    }
}

/** A mountain: the sides curve in to a smooth, fairly narrow top. */
function peak(x, base, width, height) {
    const left = x - width / 2, right = x + width / 2, topY = base - height;
    return `M ${left} ${base} `
        + `C ${left + width * 0.25} ${base - height * 0.4} ${x - width * 0.08} ${topY} ${x} ${topY} `
        + `C ${x + width * 0.08} ${topY} ${right - width * 0.25} ${base - height * 0.4} ${right} ${base} Z`;
}

/** A smooth rounded hill standing on `base`, centred on `x`. */
function mound(x, base, width, height) {
    const left = x - width / 2, right = x + width / 2, topY = base - height;
    return `M ${left} ${base} `
        + `C ${left + width * 0.12} ${base - height * 0.85} ${x - width * 0.25} ${topY} ${x} ${topY} `
        + `C ${x + width * 0.25} ${topY} ${right - width * 0.12} ${base - height * 0.85} ${right} ${base} Z`;
}

/** The area between a top edge and a bottom edge across the whole tile. */
function band(top, bottom) {
    const numbers = [];
    // Go 8px past both ends of the tile so neighbouring tiles overlap a little and no thin seam shows
    for (let x = -8; x <= TILE_WIDTH + 8; x += 8) {   // along the top, left to right
        numbers.push(x, top(x));
    }
    for (let x = TILE_WIDTH + 8; x >= -8; x -= 8) {   // back along the bottom, right to left
        numbers.push(x, bottom(x));
    }
    return pairs(numbers);
}

/** Gives a shape its fill and a thin smooth outline, the "illustration" look. */
function outlined(element, fill, line) {
    return setAttrs(element, { fill, stroke: line, "stroke-width": OUTLINE, "stroke-linejoin": "round" });
}

function setAttrs(element, attrs) {
    for (const [name, value] of Object.entries(attrs)) {
        element.setAttribute(name, value);
    }
    return element;
}

/** [x1, y1, x2, y2, ...] → "x1,y1 x2,y2 ...", the form SVG polygons use. */
function pairs(numbers) {
    const out = [];
    for (let i = 0; i < numbers.length; i += 2) {
        out.push(`${numbers[i].toFixed(1)},${numbers[i + 1].toFixed(1)}`);
    }
    return out.join(" ");
}

/** A wave from -1 to 1 that fits `times` whole waves into one tile. */
function wave(x, times, shift) {
    return Math.sin(2 * Math.PI * times * x / TILE_WIDTH + shift);
}

/** The paper texture as an SVG pattern that repeats every PAPER_SIZE pixels. */
function paperPattern() {
    return svg("pattern", { id: "paper", patternUnits: "userSpaceOnUse", width: PAPER_SIZE, height: PAPER_SIZE }, [
        svg("image", { href: paperTexture(), width: PAPER_SIZE, height: PAPER_SIZE }),
    ]);
}

/**
 * A see-through "paper" texture: soft light and dark blotches, like watercolour soaking into paper,
 * plus a fine grain. It has no direction, so no lines show. It repeats without a seam, and is made
 * once and kept (as a picture address that CSS and SVG can both use).
 */
export function paperTexture() {
    if (paperUrl === null) {
        paperUrl = paintPaper();
    }
    return paperUrl;
}

function paintPaper() {
    const size = PAPER_SIZE;
    const random = new JavaRandom(7); // the same texture every time, and the same as the desktop version
    // Blotches: smooth noise at three sizes, big soft ones plus smaller ones on top
    const blotch = new Float64Array(size * size);
    const cells = [4, 8, 16];          // how many blotches across the picture
    const weights = [0.5, 0.3, 0.2];
    cells.forEach((n, octave) => {
        const grid = [];
        for (let row = 0; row < n; row++) {
            grid.push([]);
            for (let i = 0; i < n; i++) {
                grid[row].push(random.nextDouble() * 2 - 1);
            }
        }
        const cell = size / n;
        for (let y = 0; y < size; y++) {
            for (let x = 0; x < size; x++) {
                // Blend the 4 grid values around this pixel; % n wraps round, so the picture tiles
                const gx = Math.floor(x / cell), gy = Math.floor(y / cell);
                const fx = smooth(x / cell - gx), fy = smooth(y / cell - gy);
                const top = lerp(grid[gy % n][gx % n], grid[gy % n][(gx + 1) % n], fx);
                const bottom = lerp(grid[(gy + 1) % n][gx % n], grid[(gy + 1) % n][(gx + 1) % n], fx);
                blotch[y * size + x] += weights[octave] * lerp(top, bottom, fy);
            }
        }
    });
    const canvas = document.createElement("canvas");
    canvas.width = canvas.height = size;
    const context = canvas.getContext("2d");
    const image = context.createImageData(size, size);
    for (let i = 0; i < size * size; i++) {
        const v = 0.035 * blotch[i] + 0.025 * (random.nextDouble() - 0.5); // faint blotches + grain
        // Lighter spots are see-through white, darker spots see-through brown
        const [r, g, b] = v >= 0 ? [255, 255, 255] : [89, 64, 51];
        image.data.set([r, g, b, Math.round(Math.min(1, Math.abs(v)) * 255)], i * 4);
    }
    context.putImageData(image, 0, 0);
    return canvas.toDataURL();
}

/** Eases 0..1 so blotches blend smoothly instead of in straight lines. */
function smooth(t) {
    return t * t * (3 - 2 * t);
}

function lerp(a, b, t) {
    return a + (b - a) * t;
}
