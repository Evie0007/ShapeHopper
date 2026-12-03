/**
 * The playing screen (GameScreen.java): info bar on top, the track in the middle, the answer box below.
 *
 * This file only draws the game and passes the player's actions to the GameEngine; all the rules
 * live in the engine. About 60 times a second the game loop moves time forward in the engine (tick)
 * and redraws the screen from the engine's state (render).
 *
 * The character never moves left or right. Instead the world scrolls past it:
 * the shapes, the ground and the background all move left together while it runs.
 */
import {
    GameEngine, State, isPlaying, AnswerResult,
    LEVEL_TIME, SLIDE_IN_TIME, JUMP_TIME, GAP_TIME, WRONG_ANSWERS_TO_FALL,
} from "./engine.js";
import { SHAPES_PER_LEVEL } from "./catalog.js";
import { ScoreHistory, nowText } from "./history.js";
import { Scenery, GROUND_LINE, SKY_TOP, GROUND, paperTexture } from "./scenery.js";
import { drawFilled, randomSoftColour, sketch } from "./shapes.js";
import { svg, html, menuButton, setText, easeBoth } from "./dom.js";

// Where things sit, as fractions of the play area's width or height (0.5 = middle)
const TRACK_Y = GROUND_LINE;   // the top of the drawn ground
const CHARACTER_X = 0.25;
const SHAPE_START_X = 1.05;    // just off the right edge
const SHAPE_STOP_X = 0.36;     // where it waits in front of the character

// How fast the world scrolls, in play-area widths per second. Worked out from the slide-in,
// so the shape, the ground and the background all move at exactly the same speed.
const WORLD_SPEED = (SHAPE_START_X - SHAPE_STOP_X) / SLIDE_IN_TIME;

const JUMP_HEIGHT = 150;   // pixels
const STRIDE_SPEED = 12;   // how fast the legs swing while running
const POSE_SMOOTHING = 18; // how quickly limbs move to a new pose (higher = snappier)
const HOLE_WIDTH = 100;    // pixels, when the ground breaks
const HOVER_TIME = 1.5;    // seconds for the shape to float up (and the same back down)

// A pose is 8 numbers in radians. The first 4 are where each thigh / upper arm points, measured
// from straight down (negative = backwards, to the left; the character faces right).
// The last 4 are how much each knee and elbow bends. Knees bend backwards, elbows forwards.
//                      left leg, right leg, left arm, right arm, l knee, r knee, l elbow, r elbow
const STANDING_POSE = [-0.12, 0.12, -0.25, 0.25, 0.05, 0.05, 0.2, 0.2];
const JUMPING_POSE = [0.9, 0.5, -2.5, 2.3, 1.9, 1.6, 0.3, 0.3];   // knees up, arms up
const FALLING_POSE = [-0.3, 0.3, -2.6, 2.6, 0.3, 0.3, 0.2, 0.2];  // arms flung up

// Sizes of the body parts, in pixels. The feet are at y = 0 and up is negative.
const HIP_Y = -30;
const SHOULDER_Y = -54;
const THIGH = 16;
const SHIN = 14;
const UPPER_ARM = 14;
const FOREARM = 13;

export class GameScreen {

    constructor(nav) {
        this.nav = nav;
        this.engine = new GameEngine();
        this.scenery = new Scenery();
        this.runTime = 0;         // seconds spent running, for the stride
        this.scrollDistance = 0;  // pixels the world has scrolled so far
        this.hoverTime = 0;       // seconds the current shape has been floating
        this.width = 0;           // size of the play area, kept up to date by a ResizeObserver
        this.height = 0;
        this.limbAngles = [...STANDING_POSE]; // where the limbs are right now
        this.drawnShape = null;   // which shape the shape holder is showing
        this.shapeColour = null;  // the soft colour it is filled with
    }

    build() {
        const root = html("div", "screen game-screen paper");
        root.style.backgroundColor = SKY_TOP; // sky colour behind the top bar, matching the play area
        root.append(this.createTopBar(), this.createPlayArea(), this.createBottomBar());

        this.pauseMenu = this.createPauseMenu();
        this.endPanel = this.createEndPanel();
        this.howToPlay = this.createHowToPlay(); // shown first, every time the game screen opens
        root.append(this.pauseMenu, this.endPanel, this.howToPlay); // later layers sit on top
        this.root = root;

        // Every key press on the page comes here first (like an event filter in JavaFX)
        this.keyHandler = e => this.handleKey(e);
        document.addEventListener("keydown", this.keyHandler, true);
        this.engine.listener = this.createListener();
        this.startGameLoop();
        return root;
    }

    /** Called when leaving the screen: stop the loop and stop listening. */
    destroy() {
        cancelAnimationFrame(this.frame);
        document.removeEventListener("keydown", this.keyHandler, true);
        this.resizeObserver.disconnect();
    }

    // ===================== Top: level, title, score, time, progress =====================

    createTopBar() {
        this.levelLabel = html("span", "hud-label");
        this.scoreLabel = html("span", "hud-label");
        this.timeLabel = html("span", "hud-label");
        this.progressLabel = html("span", "hud-label");
        const title = html("span", "", "ShapeHopper");
        title.id = "game-title";

        const right = html("div", "hud-right");
        right.append(this.scoreLabel, this.timeLabel, this.progressLabel);
        const topBar = html("div", "top-bar");
        topBar.append(this.levelLabel, title, right);
        return topBar;
    }

    // ===================== Middle: background, track, character, shape =====================

    createPlayArea() {
        this.playArea = svg("svg", { class: "play-area" }); // clips anything outside it, e.g. the falling character
        const defs = svg("defs", {}, [
            // A soft shadow down and to the right, used on the character and the shapes
            svg("filter", { id: "shadow", x: "-50%", y: "-50%", width: "200%", height: "200%" }, [
                svg("feDropShadow", { dx: 3, dy: 4, stdDeviation: 3, "flood-color": "#000", "flood-opacity": 0.35 }),
            ]),
            svg("filter", { id: "soft", x: "-50%", y: "-50%", width: "200%", height: "200%" }, [
                svg("feGaussianBlur", { stdDeviation: 1.5 }),
            ]),
        ]);

        this.track = sketch(svg("line", { x1: 0 })); // the full width: the ground carries on past both edges
        this.cracks = svg("g");
        this.hole = svg("rect", { fill: "#4a3a3b", visibility: "hidden" }); // a dark pit in the ground
        this.shapeGroundShadow = groundShadow();
        this.characterGroundShadow = groundShadow();
        this.hover = svg("g");                                         // floats the shape up and down
        this.shapeHolder = svg("g", { filter: "url(#shadow)" }, [this.hover]);
        this.character = this.createCharacter();

        // Back to front: background, ground, cracks, hole, shadows on the ground, shape, character
        this.playArea.append(defs, this.scenery.root, this.track, this.cracks, this.hole,
            this.shapeGroundShadow, this.characterGroundShadow, this.shapeHolder, this.character);

        // A touch screen has no Space bar, so the message also works as a button
        const touch = window.matchMedia("(pointer: coarse)").matches;
        this.startMessage = html("div", "start-message", touch ? "Tap here to start" : "Press Space to start");
        this.startMessage.addEventListener("click", () => this.engine.start());

        const wrap = html("div", "play-wrap");
        wrap.append(this.playArea, this.startMessage);

        // Refit the background whenever the window changes size
        this.resizeObserver = new ResizeObserver(() => {
            this.width = wrap.clientWidth;
            this.height = wrap.clientHeight;
            const groundY = this.height * TRACK_Y;
            this.track.setAttribute("x2", this.width);
            this.track.setAttribute("y1", groundY);
            this.track.setAttribute("y2", groundY);
            this.scenery.resize(this.width, this.height);
            this.scenery.scrollTo(this.scrollDistance);
        });
        this.resizeObserver.observe(wrap);
        return wrap;
    }

    /**
     * Stick figure with its feet at (0, 0), facing right. Each arm and leg has two parts
     * (thigh + shin, upper arm + forearm), so knees and elbows bend while it runs and jumps.
     * It is drawn bolder than the background and casts a soft shadow, so it stands out.
     */
    createCharacter() {
        this.leftLeg = limb();
        this.rightLeg = limb();
        this.leftArm = limb();
        this.rightArm = limb();

        const body = svg("line", { x1: 0, y1: SHOULDER_Y - 4, x2: 0, y2: HIP_Y - 1, // a thick rounded body
            stroke: "black", "stroke-width": 10, "stroke-linecap": "round" });
        const head = svg("circle", { cx: 0, cy: -72, r: 11, fill: "white", stroke: "black", "stroke-width": 3.5 });
        const eye = svg("circle", { cx: 4.5, cy: -73, r: 2, fill: "black" }); // looking the way it runs

        // The far arm and leg go behind the body, the near ones in front
        this.figure = svg("g", { filter: "url(#shadow)" },
            [this.leftArm, this.leftLeg, body, this.rightLeg, this.rightArm, head, eye]);
        this.applyPose();
        return svg("g", {}, [this.figure]);
    }

    // ===================== Cracks =====================

    /**
     * A crack opens in the ground under the character: it draws itself in a quarter of a second
     * and the play area shakes. The 2nd crack is bigger. Cracks belong to the ground, so they
     * scroll away with it once the character runs on.
     */
    addCrack(wrongCount) {
        const s = 22 + 12 * wrongCount; // size
        //        the main crack going down, zig-zagging                    then a small branch to the left
        const numbers = [0, 0, -s * 0.3, s * 0.4, s * 0.1, s * 0.65, -s * 0.15, s,
            s * 0.1, s * 0.65, -s * 0.3, s * 0.4, -s * 0.75, s * 0.55];
        const crack = sketch(svg("polyline", { points: numbers.join(" ") }));
        // Remember where on the ground it is (in world pixels), so render() can scroll it
        const offset = this.width * (0.02 + 0.05 * (wrongCount - 1));
        crack.worldX = this.scrollDistance + this.width * CHARACTER_X + offset;
        this.cracks.append(crack);

        // "Draw" the line: a dash as long as the whole crack, slid from hidden to fully shown
        let length = 0;
        for (let i = 2; i < numbers.length; i += 2) {
            length += Math.hypot(numbers[i] - numbers[i - 2], numbers[i + 1] - numbers[i - 1]);
        }
        crack.style.strokeDasharray = `${length} ${length}`;
        crack.animate([{ strokeDashoffset: length }, { strokeDashoffset: 0 }],
            { duration: 250, easing: "ease-out", fill: "forwards" });
        this.shake(6);
    }

    /** Wobbles the play area left and right, getting smaller each time. */
    shake(strength) {
        const moves = [0, -1, 0.8, -0.5, 0.3, 0]; // fractions of the strength
        this.playArea.animate(moves.map(m => ({ transform: `translateX(${m * strength}px)` })), { duration: 250 });
    }

    // ===================== Bottom: pause, answer box, hint =====================

    createBottomBar() {
        this.answerInput = html("input", "answer-input");
        this.answerInput.placeholder = "Type the shape's name...";
        this.answerInput.autocomplete = "off";
        this.answerInput.autocapitalize = "off";
        this.answerInput.spellcheck = false;
        this.answerInput.addEventListener("keydown", e => {
            if (e.key === "Enter") {
                this.submitAnswer(); // Enter key
            }
        });

        const submitButton = html("button", "submit-button");
        submitButton.type = "button";
        submitButton.setAttribute("aria-label", "Check answer");
        submitButton.append(svg("svg", { width: 20, height: 18, viewBox: "-2 -2 20 18" },
            [svg("polyline", { class: "check-icon", points: "0,8 6,14 16,0" })]));
        submitButton.addEventListener("mousedown", e => e.preventDefault()); // keep the focus in the box
        submitButton.addEventListener("click", () => this.submitAnswer());

        // The hint appears here by itself after the 2nd wrong answer (see the engine)
        this.hintLabel = html("div", "hint-label");

        const pauseButton = menuButton("II", () => this.pause());
        pauseButton.className = "pause-button";
        pauseButton.setAttribute("aria-label", "Pause");

        const inputRow = html("div", "input-row");
        inputRow.append(this.answerInput, submitButton);
        const inputArea = html("div", "input-area");
        inputArea.append(inputRow, this.hintLabel);

        // The same brown and paper texture as the dirt, so the ground carries on under the answer box
        const bottomBar = html("div", "bottom-bar ground-bar paper");
        bottomBar.style.backgroundColor = GROUND;
        bottomBar.append(pauseButton, inputArea);
        return bottomBar;
    }

    // ===================== Overlays: pause menu, how to play, end panel =====================

    createPauseMenu() {
        const menu = html("div", "overlay pause-overlay hidden");
        menu.append(html("div", "overlay-title", "Paused"),
            menuButton("Resume", () => this.resume()),
            menuButton("Restart", () => this.restart()),
            menuButton("Home", () => this.nav.menu()));
        return menu;
    }

    /** The "How to play" pop-up: a short list of the rules, closed with the button, Space, Enter or Esc. */
    createHowToPlay() {
        const card = html("div", "details-card how-to-card");
        const steps = html("div", "how-to-steps");
        for (const text of [
            "1.  Press Space to start running.",
            "2.  A shape slides in and stops in front of you. Type its name and press Enter to jump over it.",
            "3.  Each shape is worth 10 points. Get 3 in a row for +10 bonus, and 4 in a row for +20 more.",
            "4.  A wrong answer cracks the ground. After 2 wrong answers you get a hint. The 3rd one and you fall!",
            "5.  Get past 4 shapes in 2 minutes to finish a level. Finish all 5 levels to win.",
            "Press Esc any time to pause.",
        ]) {
            steps.append(html("p", "how-to-text", text));
        }
        card.append(html("div", "details-title", "How to play"), steps,
            menuButton("Let's go!", () => this.closeHowToPlay()));
        const overlay = html("div", "overlay pause-overlay");
        overlay.append(card);
        return overlay;
    }

    closeHowToPlay() {
        this.howToPlay.classList.add("hidden");
        document.activeElement?.blur(); // so the next Space starts the game
    }

    /** One panel for Level finished, Game over and Congratulations; showEndPanel fills it in. */
    createEndPanel() {
        this.endTitle = html("div", "overlay-title");
        this.endInfo = html("div", "overlay-info");
        this.nextLevelButton = menuButton("Next level", () => this.engine.nextLevel());
        this.endRestartButton = menuButton("Restart", () => this.restart());
        const panel = html("div", "overlay pause-overlay hidden");
        panel.append(this.endTitle, this.endInfo, this.nextLevelButton, this.endRestartButton,
            menuButton("Home", () => this.nav.menu()));
        return panel;
    }

    /** Fills in the end panel. Which buttons show follows the transition table. */
    showEndPanel(from, to) {
        const score = this.engine.score;
        if (to === State.LEVEL_FINISHED) {
            const timeUsed = LEVEL_TIME - this.engine.timeLeft;
            this.endTitle.textContent = `Level ${this.engine.level} done!`;
            this.endInfo.textContent = `Time: ${formatTime(timeUsed)}     Score: ${score}`;
        } else if (to === State.GAME_OVER) {
            this.endTitle.textContent = "Game over";
            const reason = from === State.FALLING ? "The ground broke!" : "Time's up!";
            this.endInfo.textContent = `${reason}     Score: ${score}`;
        } else if (to === State.CONGRATULATIONS) {
            this.endTitle.textContent = "Congratulations!";
            this.endInfo.textContent = `You finished all 5 levels.     Final score: ${score}\n`
                + historySummary(score);
        }
        this.nextLevelButton.hidden = to !== State.LEVEL_FINISHED;
        this.endRestartButton.hidden = to !== State.GAME_OVER;
    }

    // ===================== Player actions → engine =====================

    handleKey(e) {
        if (!this.howToPlay.classList.contains("hidden")) {
            // While the pop-up is open, Space, Enter or Esc only closes it (so Space doesn't start the game yet)
            if (e.key === " " || e.key === "Enter" || e.key === "Escape") {
                this.closeHowToPlay();
                e.preventDefault();
                e.stopPropagation();
            }
            return;
        }
        if (e.key === " " && this.engine.state === State.WAITING_TO_START) {
            this.engine.start();
            e.preventDefault(); // the Space has been used; don't type it anywhere
        } else if (e.key === "Escape") {
            if (this.engine.state === State.PAUSED) {
                this.resume();
            } else {
                this.pause();
            }
            e.preventDefault();
        }
    }

    submitAnswer() {
        const result = this.engine.submit(this.answerInput.value);
        if (result === AnswerResult.CORRECT) {
            this.answerInput.value = "";
        } else if (result === AnswerResult.WRONG) {
            this.answerInput.select(); // typing replaces the wrong answer
        } // IGNORED: keep the text, e.g. the shape hasn't arrived yet
    }

    pause() {
        this.engine.pause(); // the shape's float freezes too, because hoverTime only moves while not paused
    }

    resume() {
        if (this.engine.state !== State.PAUSED) {
            return;
        }
        this.engine.resume();
        if (this.engine.state === State.WAITING_TO_START) {
            document.activeElement?.blur(); // paused before starting: so Space starts the game
        } else {
            this.answerInput.disabled = false;
            this.answerInput.focus();
        }
    }

    restart() {
        this.engine.restart();
        this.cracks.replaceChildren();
        this.answerInput.value = "";
        document.activeElement?.blur(); // so the next Space starts the game
    }

    // ===================== Engine → screen =====================

    /** The one-off events the engine tells us about. Everything else is read in render(). */
    createListener() {
        return {
            stateChanged: (from, to) => {
                if (to === State.RUNNING) {          // a level is starting
                    this.cracks.replaceChildren();
                    this.answerInput.value = "";
                    this.answerInput.disabled = false;
                    this.answerInput.focus();        // ready to type
                }
                if (to === State.FALLING) {
                    this.shake(10);                  // a bigger shake as the ground gives way
                }
                if (to === State.GAME_OVER || to === State.CONGRATULATIONS) {
                    // Saved before showEndPanel, so the history it shows includes this game
                    ScoreHistory.save(this.engine.toResult(nowText()));
                }
                if (to === State.LEVEL_FINISHED || to === State.GAME_OVER || to === State.CONGRATULATIONS) {
                    this.showEndPanel(from, to);
                }
            },
            groundCracked: wrongCount => this.addCrack(wrongCount),
        };
    }

    // ===================== Game loop =====================

    startGameLoop() {
        let lastFrame = null;
        const loop = now => { // called about 60 times a second; now is in milliseconds
            let seconds = 0;
            if (lastFrame !== null) {
                // Seconds since the last frame, capped so a hiccup (or a hidden tab) doesn't skip half a jump
                seconds = Math.min((now - lastFrame) / 1000, 0.1);
                this.engine.tick(seconds);
                if (isWorldMoving(this.engine.state)) {
                    this.runTime += seconds;
                    this.scrollDistance += seconds * WORLD_SPEED * this.width;
                }
                if (this.engine.state !== State.PAUSED) {
                    this.hoverTime += seconds;
                }
            }
            lastFrame = now;
            this.render(seconds);
            this.frame = requestAnimationFrame(loop);
        };
        this.frame = requestAnimationFrame(loop);
    }

    /**
     * Redraws the screen from the engine. The engine is the only place the game's state is kept.
     * `seconds` is the time since the last frame, used to move the limbs smoothly.
     */
    render(seconds) {
        const engine = this.engine;
        const state = engine.state;

        // Labels
        setText(this.levelLabel, `Level ${engine.level}`);
        setText(this.scoreLabel, `Score ${engine.score}`);
        setText(this.timeLabel, formatTime(engine.timeLeft));
        setText(this.progressLabel, `${engine.shapeNumber()}/${SHAPES_PER_LEVEL}`);
        setText(this.hintLabel, engine.hint() === null ? "" : `Hint: ${engine.hint()}`);

        // Which layers show
        const howToOpen = !this.howToPlay.classList.contains("hidden");
        this.startMessage.hidden = !(state === State.WAITING_TO_START && !howToOpen);
        this.pauseMenu.classList.toggle("hidden", state !== State.PAUSED);
        this.endPanel.classList.toggle("hidden", !(state === State.LEVEL_FINISHED || state === State.GAME_OVER
            || state === State.CONGRATULATIONS));
        this.answerInput.disabled = !isPlaying(state);

        if (state === State.PAUSED || this.width === 0) {
            return; // leave everything where it was
        }

        const width = this.width;
        const height = this.height;
        const groundY = height * TRACK_Y;
        const progress = engine.stateProgress(); // 0 to 1 through the current timed state
        const fell = engine.wrongCount >= WRONG_ANSWERS_TO_FALL;

        // Background and cracks scroll with the world
        this.scenery.scrollTo(this.scrollDistance);
        for (const crack of this.cracks.children) {
            crack.setAttribute("transform", `translate(${crack.worldX - this.scrollDistance} ${groundY})`);
        }

        // The shape: slides in, waits, then scrolls away under the jumping character
        const shapeOnScreen = [State.OBSTACLE_APPROACHING, State.WAITING_FOR_ANSWER, State.JUMPING,
            State.BETWEEN_OBSTACLES, State.FALLING].includes(state);
        this.shapeHolder.style.visibility = shapeOnScreen ? "visible" : "hidden";
        let shapeX = 0;
        if (shapeOnScreen) {
            this.updateShapeDrawing();
            let x = SHAPE_STOP_X;
            if (state === State.OBSTACLE_APPROACHING) {
                x = between(SHAPE_START_X, SHAPE_STOP_X, progress);
            } else if (state === State.JUMPING) { // after the stop it moves at world speed for the jump...
                x = SHAPE_STOP_X - WORLD_SPEED * JUMP_TIME * progress;
            } else if (state === State.BETWEEN_OBSTACLES) { // ...then for the gap
                x = SHAPE_STOP_X - WORLD_SPEED * (JUMP_TIME + GAP_TIME * progress);
            }
            shapeX = width * x;
            this.shapeHolder.setAttribute("transform", `translate(${shapeX} ${groundY})`);
            // Shapes are drawn around their centre, so lift them 50 to 65px to clear the track, floating gently
            const phase = (this.hoverTime / HOVER_TIME) % 2;           // 0 to 2: up, then back down
            const lift = 50 + 15 * easeBoth(phase <= 1 ? phase : 2 - phase);
            this.hover.setAttribute("transform", `translate(0 ${-lift})`);
        }

        // The hole: opens under the character as it falls, and stays open behind the Game over panel
        const holeOpen = fell && (state === State.FALLING || state === State.GAME_OVER);
        this.hole.style.visibility = holeOpen ? "visible" : "hidden";
        const holeWidth = HOLE_WIDTH * (state === State.FALLING ? Math.min(1, progress * 3) : 1);
        this.hole.setAttribute("x", width * CHARACTER_X - holeWidth / 2);
        this.hole.setAttribute("y", groundY - 2);
        this.hole.setAttribute("width", holeWidth);
        this.hole.setAttribute("height", height - groundY + 2); // all the way down: a pit the character drops into

        // The character: bobs while running, jumps in an arc, falls faster and faster
        let y = 0;
        if (state === State.RUNNING || state === State.OBSTACLE_APPROACHING || state === State.BETWEEN_OBSTACLES) {
            y = -Math.abs(Math.cos(this.runTime * STRIDE_SPEED)) * 4;
        } else if (state === State.JUMPING) {
            y = -Math.sin(Math.PI * progress) * JUMP_HEIGHT;
        } else if (state === State.FALLING) {
            y = progress * progress * height;
        } else if (state === State.GAME_OVER) {
            y = fell ? height : 0; // stay out of sight after falling
        }
        this.character.setAttribute("transform", `translate(${width * CHARACTER_X} ${groundY + y})`);
        this.poseCharacter(state, seconds);

        // Shadows on the ground: smaller and lighter the higher the character jumps; gone once it falls
        const lift = Math.max(0, -y) / JUMP_HEIGHT; // 0 on the ground, 1 at the top of a jump
        setShadow(this.characterGroundShadow, width * CHARACTER_X, groundY + 2, 20 * (1 - 0.5 * lift),
            holeOpen ? 0 : 1 - 0.6 * lift);
        setShadow(this.shapeGroundShadow, shapeX, groundY + 2, 34, shapeOnScreen ? 1 : 0);
    }

    /** Moves the limbs a little closer to the pose for this state each frame, so changes look smooth. */
    poseCharacter(state, seconds) {
        let target;
        if (state === State.RUNNING || state === State.OBSTACLE_APPROACHING || state === State.BETWEEN_OBSTACLES) {
            const swing = Math.sin(this.runTime * STRIDE_SPEED); // -1 to 1 and back, over and over
            const leftLegAngle = 0.7 * swing;
            const rightLegAngle = -0.7 * swing;
            // Legs swing opposite each other, and each arm swings opposite its leg.
            // A knee bends most when its leg is behind the body, so the foot kicks up like a runner's.
            target = [leftLegAngle, rightLegAngle, -0.2 - 0.7 * swing, 0.2 + 0.7 * swing,
                kneeBend(leftLegAngle), kneeBend(rightLegAngle), 1.4, 1.4];
        } else if (state === State.JUMPING) {
            target = JUMPING_POSE;
        } else if (state === State.FALLING) {
            target = FALLING_POSE;
        } else {
            target = STANDING_POSE;
        }
        // Move a fraction of the way there; the fraction depends on the frame time,
        // so the motion looks the same on fast and slow computers
        const blend = 1 - Math.exp(-seconds * POSE_SMOOTHING);
        for (let i = 0; i < this.limbAngles.length; i++) {
            this.limbAngles[i] += (target[i] - this.limbAngles[i]) * blend;
        }
        this.applyPose();
    }

    /** Places every limb from the angles and bends in limbAngles. */
    applyPose() {
        const a = this.limbAngles;
        // Knees bend backwards (the shin turns back), elbows forwards (the forearm turns forward)
        bendLimb(this.leftLeg, HIP_Y, a[0], -a[4], THIGH, SHIN);
        bendLimb(this.rightLeg, HIP_Y, a[1], -a[5], THIGH, SHIN);
        bendLimb(this.leftArm, SHOULDER_Y, a[2], a[6], UPPER_ARM, FOREARM);
        bendLimb(this.rightArm, SHOULDER_Y, a[3], a[7], UPPER_ARM, FOREARM);
    }

    /** Swaps in the drawing for the engine's current shape when it changes. */
    updateShapeDrawing() {
        const shape = this.engine.currentShape();
        if (shape === this.drawnShape) {
            return; // already showing it
        }
        this.drawnShape = shape;
        this.shapeColour = randomSoftColour(this.shapeColour); // never the same colour twice in a row
        this.hover.replaceChildren(drawFilled(shape.name, this.shapeColour));
        this.hoverTime = 0; // start floating from the bottom
    }
}

// ===================== Helpers =====================

/** The world scrolls while the character runs or jumps, and stops while it waits for an answer. */
function isWorldMoving(state) {
    return state === State.RUNNING || state === State.OBSTACLE_APPROACHING
        || state === State.JUMPING || state === State.BETWEEN_OBSTACLES;
}

/** One thick black limb: three points (shoulder or hip, elbow or knee, hand or foot). */
function limb() {
    return svg("polyline", { fill: "none", stroke: "black", "stroke-width": 5,
        "stroke-linecap": "round", "stroke-linejoin": "round" });
}

/** A dark blurred oval on the ground under something, to show where it is when it jumps or floats. */
function groundShadow() {
    return svg("ellipse", { rx: 20, ry: 5, fill: "rgba(0,0,0,0.25)", filter: "url(#soft)" });
}

function setShadow(ellipse, x, y, radiusX, opacity) {
    ellipse.setAttribute("cx", x);
    ellipse.setAttribute("cy", y);
    ellipse.setAttribute("rx", Math.max(0, radiusX));
    ellipse.setAttribute("opacity", opacity);
}

/** How much a running leg's knee bends: a little when it is in front, a lot when it is behind. */
function kneeBend(legAngle) {
    return 0.3 + 1.2 * Math.max(0, -legAngle / 0.7);
}

/**
 * Sets the 3 points of a limb. It starts at (0, startY); the first part points at `angle`
 * from straight down, and the second part turns a further `bend` at the joint.
 */
function bendLimb(limb, startY, angle, bend, firstLength, secondLength) {
    const jointX = Math.sin(angle) * firstLength;
    const jointY = startY + Math.cos(angle) * firstLength;
    const endX = jointX + Math.sin(angle + bend) * secondLength;
    const endY = jointY + Math.cos(angle + bend) * secondLength;
    limb.setAttribute("points", `0,${startY} ${jointX},${jointY} ${endX},${endY}`);
}

/** The point a fraction of the way from start to end, e.g. between(0, 10, 0.3) is 3. */
function between(start, end, fraction) {
    return start + (end - start) * fraction;
}

/** 75.2 seconds → "1:16" (rounded up, so the clock shows 0:00 only when time is really up). */
function formatTime(seconds) {
    const whole = Math.ceil(seconds);
    return `${Math.floor(whole / 60)}:${String(whole % 60).padStart(2, "0")}`;
}

/** The score history for the Congratulations screen, e.g. "New best score!  Games played: 4". */
function historySummary(score) {
    const results = ScoreHistory.load();
    const best = ScoreHistory.highestScore(results);
    const bestText = score >= best ? "New best score!" : `Best ever: ${best}`;
    const recent = ScoreHistory.mostRecent(results, 3).map(r => `${r.score} pts`).join(",  ");
    return `${bestText}     Games played: ${results.length}\nLatest games: ${recent}`;
}

// The paper texture is also used as a CSS background on the bars above and below the play area
document.documentElement.style.setProperty("--paper", `url(${paperTexture()})`);
