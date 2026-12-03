/** Gameplay History (HistoryScreen.java): stats and recent games, with the cheering square mascot. */
import { ALL } from "./catalog.js";
import { ScoreHistory, shortDate } from "./history.js";
import { sketch } from "./shapes.js";
import { svg, html, backButton, easeBoth } from "./dom.js";

const PUPIL_REACH = 5;        // how far a pupil can move from the eye's centre, in pixels
const MASCOT_BOX_WIDTH = 300; // room kept for the mascot, so its hops never move the text
const MASCOT_BOX_HEIGHT = 320;
const SPIN_TIME = 0.6;        // seconds for the spinning jump when clicked

export class HistoryScreen {

    constructor(nav) {
        this.nav = nav;
    }

    build() {
        const results = ScoreHistory.load();

        const content = html("div", "history-content");
        content.append(this.createStats(results), this.createMascot(results.length > 0));

        const page = html("div", "page");
        const top = html("div", "page-top");
        top.append(html("h2", "screen-title", "Gameplay History"));
        page.append(top, content, backButton(() => this.nav.menu()));

        const root = html("div", "screen");
        root.append(page);
        // The mascot's eyes follow the mouse anywhere on this screen
        root.addEventListener("pointermove", e => this.lookAt(e.clientX, e.clientY));
        this.startAnimations();
        return root;
    }

    /** Stops the endless animations, so they don't keep running after leaving this screen. */
    destroy() {
        cancelAnimationFrame(this.frame);
    }

    /** The stats on the left. */
    createStats(results) {
        const stats = html("div", "stats");
        stats.append(
            html("div", "stat-label", `Highest score:  ${ScoreHistory.highestScore(results)}`),
            html("div", "stat-label", `Shapes discovered:  ${ScoreHistory.discoveredNames(results).size} / ${ALL.length}`),
            html("div", "stat-label", `Challenges:  ${results.length}`), // games played
            html("div", "stat-label", "Record:"));
        if (results.length === 0) {
            stats.append(html("div", "record-label", "No games played yet"));
        }
        for (const result of ScoreHistory.mostRecent(results, 5)) {
            // e.g. "Dec 1, 14:05   Level 3   150 pts"
            const reached = result.won ? "All 5 levels!" : `Level ${result.levelReached}`;
            stats.append(html("div", "record-label", `${shortDate(result.playedAt)}   ${reached}   ${result.score} pts`));
        }
        return stats;
    }

    // ===================== The cheering square =====================

    /**
     * The cheering square, animated: it hops, waves both arms, blinks now and then, follows the
     * mouse with its eyes, and does a spinning jump when clicked. The speech text never moves.
     */
    createMascot(hasPlayed) {
        // Each arm turns around its shoulder, so it can wave
        this.leftArm = sketch(svg("path", { d: "M -50 0 Q -85 -5 -75 -50" }));
        this.rightArm = sketch(svg("path", { d: "M 50 0 Q 85 -5 75 -50" }));

        // Eyes and pupils together, so squashing the group flat makes a blink.
        // The pupils start in the middle of each eye; lookAt() slides them towards the mouse.
        this.leftEye = whiteEye(-18);
        this.rightEye = whiteEye(18);
        this.leftPupil = svg("circle", { cx: -18, cy: -15, r: 4 });
        this.rightPupil = svg("circle", { cx: 18, cy: -15, r: 4 });
        this.eyes = svg("g", {}, [this.leftEye, this.rightEye, this.leftPupil, this.rightPupil]);

        const square = sketch(svg("rect", { x: -50, y: -50, width: 100, height: 100 }));
        square.style.fill = "#ffe27a"; // yellow (an inline style wins over the see-through fill in style.css)

        this.body = svg("g", { class: "mascot-body" }, [
            square,
            this.eyes,
            sketch(svg("path", { d: "M -18 12 A 18 14 0 0 0 18 12 Z" })), // the smile: bottom half of an oval
            this.leftArm, this.rightArm,
            sketch(svg("line", { x1: -20, y1: 50, x2: -32, y2: 115 })),   // left leg
            sketch(svg("line", { x1: 20, y1: 50, x2: 30, y2: 115 })),     // right leg
        ]);
        // Click: a big spinning jump (only the character moves; the words stay put)
        this.body.addEventListener("click", () => { this.spinStart = performance.now(); });

        const speech = svg("text", { x: 45, y: -115, class: "mascot-text", "dominant-baseline": "hanging" });
        speech.textContent = hasPlayed ? "Yay!" : "Let's play!";

        const mascot = svg("g", { transform: `translate(${MASCOT_BOX_WIDTH / 2 - 20} ${MASCOT_BOX_HEIGHT / 2 - 20})` },
            [this.body, speech]);
        return svg("svg", { class: "mascot-box", width: MASCOT_BOX_WIDTH, height: MASCOT_BOX_HEIGHT }, [mascot]);
    }

    /** One loop moves everything: the wave, the hop, the blink and the spinning jump. */
    startAnimations() {
        const start = performance.now();
        this.spinStart = -Infinity;
        const loop = now => {
            const t = (now - start) / 1000;

            // Wave: both arms swing out 25 degrees and back, mirrored, every 0.7 seconds
            const wavePhase = (t % 0.7) / 0.35;
            const wave = 25 * easeBoth(wavePhase <= 1 ? wavePhase : 2 - wavePhase);
            this.leftArm.setAttribute("transform", `rotate(${wave} -50 0)`);
            this.rightArm.setAttribute("transform", `rotate(${-wave} 50 0)`);

            // Hop: up quickly, down again, then rest on the ground, every 1.4 seconds
            const hopTime = t % 1.4;
            let hop = 0;
            if (hopTime < 0.25) {
                const f = hopTime / 0.25;
                hop = -22 * (1 - (1 - f) * (1 - f)); // slowing down near the top
            } else if (hopTime < 0.5) {
                const f = (hopTime - 0.25) / 0.25;
                hop = -22 * (1 - f * f);             // speeding up on the way down
            }

            // Blink: eyes squash flat for a moment every 3 seconds
            const blinkTime = t % 3;
            let eyeScale = 1;
            if (blinkTime >= 2.8 && blinkTime < 2.88) {
                eyeScale = 1 - 0.9 * (blinkTime - 2.8) / 0.08;
            } else if (blinkTime >= 2.88) {
                eyeScale = 0.1 + 0.9 * (blinkTime - 2.88) / 0.12;
            }
            this.eyes.setAttribute("transform", `translate(0 -15) scale(1 ${eyeScale}) translate(0 15)`);

            // The spinning jump after a click: one full turn while jumping 60px up and back down
            let spin = 0;
            let jump = 0;
            const spinTime = (now - this.spinStart) / 1000;
            if (spinTime < SPIN_TIME) {
                spin = 360 * easeBoth(spinTime / SPIN_TIME);
                const half = spinTime / (SPIN_TIME / 2);
                jump = -60 * easeBoth(half <= 1 ? half : 2 - half);
            }
            // Turns around the middle of the body (arms to legs)
            this.body.setAttribute("transform", `translate(0 ${hop + jump}) rotate(${spin} 0 32.5)`);

            this.frame = requestAnimationFrame(loop);
        };
        this.frame = requestAnimationFrame(loop);
    }

    /** Moves both pupils towards a point on the screen (the mouse), staying inside the eyes. */
    lookAt(screenX, screenY) {
        aimPupil(this.leftEye, this.leftPupil, screenX, screenY);
        aimPupil(this.rightEye, this.rightPupil, screenX, screenY);
    }
}

/** A white eye with a black outline. */
function whiteEye(x) {
    const eye = sketch(svg("circle", { cx: x, cy: -15, r: 10 }));
    eye.style.fill = "white";
    return eye;
}

function aimPupil(eye, pupil, screenX, screenY) {
    const toEye = eye.getScreenCTM()?.inverse();
    if (!toEye) {
        return;
    }
    // Where the mouse is, measured from the eye's centre, in the eye's own coordinates
    const mouse = new DOMPoint(screenX, screenY).matrixTransform(toEye);
    const dx = mouse.x - Number(eye.getAttribute("cx"));
    const dy = mouse.y - Number(eye.getAttribute("cy"));
    const distance = Math.hypot(dx, dy);
    // Move up to 5px towards the mouse (less when the mouse is right on top of the eye)
    const move = Math.min(PUPIL_REACH, distance * 0.2);
    const [mx, my] = distance < 0.001 ? [0, 0] : [dx / distance * move, dy / distance * move];
    pupil.setAttribute("transform", `translate(${mx} ${my})`);
}
