/** The main menu (LandingScreen.java): title and buttons in front, floating shapes behind. */
import { svg, html, menuButton } from "./dom.js";
import { sketch } from "./shapes.js";

export class LandingScreen {

    constructor(nav) {
        this.nav = nav;
    }

    build() {
        const root = html("div", "screen landing");
        root.append(this.createBackground(), this.createMenu()); // the first one sits at the back
        return root;
    }

    destroy() {
        this.resizeObserver.disconnect();
    }

    // --- Menu (front layer) ---

    createMenu() {
        const title = html("h1", "", "ShapeHopper");
        title.id = "title";
        const menu = html("div", "menu");
        // The desktop version also has Exit; a web page can't close its own tab, so it is left out
        menu.append(title,
            menuButton("Start", () => this.nav.game()),
            menuButton("Shapes Gallery", () => this.nav.gallery()),
            menuButton("History", () => this.nav.history()));
        return menu;
    }

    // --- Background (back layer) ---

    createBackground() {
        const pane = svg("svg", { class: "landing-background" });
        const ground = sketch(svg("polyline"));
        pane.append(ground);

        // x and y are fractions of the window (0.1 = 10% from the left/top),
        // so the shapes stay in place on any screen size
        const shapes = [
            //   shape                                                                x     y    tilt  seconds
            [cylinder(),                                                             0.14, 0.18,  0, 3.4],
            [sketch(svg("circle", { r: 45 })),                                       0.86, 0.20,  0, 4.0],
            [sketch(svg("rect", { x: -38, y: -38, width: 76, height: 76 })),         0.11, 0.46, -8, 3.0],
            [sketch(svg("rect", { x: -55, y: -32, width: 110, height: 64 })),        0.83, 0.47, 22, 3.7],
            [sketch(svg("polygon", { points: "0,-45 45,38 -45,38" })),               0.10, 0.74,  0, 3.2],
            [star(),                                                                 0.78, 0.72, 12, 4.4],
        ];
        const placed = shapes.map(([shape, x, y, tilt, seconds]) => {
            // Three layers: position on the screen, the float up and down (a CSS animation), then the tilt
            const floating = svg("g", { class: "floating" }, [svg("g", { transform: `rotate(${tilt})` }, [shape])]);
            floating.style.animationDuration = `${seconds}s`;
            const position = svg("g", {}, [floating]);
            pane.append(position);
            return { position, x, y };
        });

        // Move the shapes and redraw the ground whenever the window changes size
        this.resizeObserver = new ResizeObserver(() => {
            const width = pane.clientWidth;
            const height = pane.clientHeight;
            for (const { position, x, y } of placed) {
                position.setAttribute("transform", `translate(${width * x} ${height * y})`);
            }
            drawGround(ground, width, height);
        });
        this.resizeObserver.observe(pane);
        return pane;
    }
}

/** A cylinder: an oval on top, two straight sides and the bottom half of an oval. */
function cylinder() {
    return svg("g", {}, [
        sketch(svg("ellipse", { cy: -35, rx: 26, ry: 9 })),
        sketch(svg("line", { x1: -26, y1: -35, x2: -26, y2: 35 })),
        sketch(svg("line", { x1: 26, y1: -35, x2: 26, y2: 35 })),
        sketch(svg("path", { d: "M -26 35 A 26 9 0 0 0 26 35" })), // bottom half of an oval
    ]);
}

function star() {
    const numbers = [];
    for (let i = 0; i < 10; i++) {
        const radius = i % 2 === 0 ? 42 : 18;
        const angle = (i * 36 - 90) * Math.PI / 180; // -90 starts at the top point
        numbers.push(`${radius * Math.cos(angle)},${radius * Math.sin(angle)}`);
    }
    return sketch(svg("polygon", { points: numbers.join(" ") }));
}

/** The wavy ground line near the bottom of the screen. */
function drawGround(ground, width, height) {
    const baseY = height * 0.88;
    const numbers = [];
    for (let x = 0; x <= width; x += 8) {
        // Two waves mixed together look more hand-drawn than one
        numbers.push(`${x},${baseY + Math.sin(x / 90) * 6 + Math.sin(x / 35) * 2}`);
    }
    ground.setAttribute("points", numbers.join(" "));
}
