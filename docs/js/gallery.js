/**
 * Shape Gallery (GalleryScreen.java): every shape in the game with its name.
 * Click a shape to open its details: level, sides, corners, the in-game hint and a fun fact.
 */
import { ALL } from "./catalog.js";
import { ScoreHistory } from "./history.js";
import { draw, drawFilled, fillAll, randomSoftColour } from "./shapes.js";
import { svg, html, menuButton, backButton } from "./dom.js";

export class GalleryScreen {

    constructor(nav) {
        this.nav = nav;
        this.discovered = ScoreHistory.discoveredNames(ScoreHistory.load()); // shapes answered correctly
        this.colours = [];   // each shape's colour, picked at random when the gallery opens
        this.shownIndex = 0; // which shape the details panel is showing
    }

    build() {
        const grid = html("div", "gallery-grid");
        ALL.forEach((shape, index) => grid.append(this.createCard(index)));

        const page = html("div", "page");
        const top = html("div", "page-top");
        top.append(html("h2", "screen-title", "Shape Gallery"),
            html("div", "hint-label", "Click a shape to learn more about it"));
        page.append(top, grid, backButton(() => this.nav.menu()));

        const root = html("div", "screen");
        root.append(page, this.createDetailsPanel()); // the panel sits on top, hidden at first

        // Keyboard: Esc closes the panel, the arrow keys move to the previous or next shape
        this.keyHandler = e => {
            if (this.detailsOverlay.classList.contains("hidden")) {
                return;
            }
            if (e.key === "Escape") this.hideDetails();
            else if (e.key === "ArrowLeft") this.step(-1);
            else if (e.key === "ArrowRight") this.step(1);
            else return; // any other key works as normal
            e.preventDefault();
        };
        document.addEventListener("keydown", this.keyHandler);
        return root;
    }

    destroy() {
        document.removeEventListener("keydown", this.keyHandler);
    }

    /** One shape with its name underneath. It grows and fills with colour under the mouse, and opens the details when clicked. */
    createCard(index) {
        const name = ALL[index].name;
        const drawing = draw(name); // black and white until the mouse is over it
        const picture = svg("svg", { width: 110, height: 110, viewBox: "-55 -55 110 110" }, [drawing]);

        const card = html("button", "gallery-card");
        card.type = "button";
        card.append(picture, html("span", "shape-name", name));
        // Under the mouse: grow a little and fill with this shape's soft colour; back to black and white after
        card.addEventListener("mouseenter", () => fillAll(drawing, this.colourOf(index)));
        card.addEventListener("mouseleave", () => fillAll(drawing, null));
        card.addEventListener("click", () => this.showDetails(index));
        return card;
    }

    // ===================== Details panel =====================

    createDetailsPanel() {
        this.detailsPicture = html("div", "details-picture");
        this.detailsName = html("div", "details-title");
        this.detailsLevel = html("div", "details-text");
        this.detailsCounts = html("div", "details-text");
        this.detailsHint = html("div", "details-text");
        this.detailsFact = html("div", "details-text");
        this.detailsFound = html("div", "details-found");

        // The facts as a two-column table: a short heading on the left, the text on the right.
        // Long text wraps inside its own column, so every line starts in the same place.
        const facts = html("div", "details-table");
        for (const [heading, text] of [["Level", this.detailsLevel], ["Sides", this.detailsCounts],
            ["Hint", this.detailsHint], ["Fun fact", this.detailsFact]]) {
            facts.append(html("div", "details-heading", heading), text);
        }

        const buttons = html("div", "details-buttons");
        buttons.append(menuButton("<  Previous", () => this.step(-1)),
            menuButton("Close", () => this.hideDetails()),
            menuButton("Next  >", () => this.step(1)));

        this.detailsCard = html("div", "details-card");
        this.detailsCard.append(this.detailsPicture, this.detailsName, facts, this.detailsFound, buttons);
        this.detailsCard.addEventListener("click", e => e.stopPropagation()); // clicks on the card don't close it

        this.detailsOverlay = html("div", "overlay pause-overlay hidden");
        this.detailsOverlay.append(this.detailsCard);
        this.detailsOverlay.addEventListener("click", () => this.hideDetails()); // click outside the card to close
        return this.detailsOverlay;
    }

    /** Fills the panel with one shape and pops it open. */
    showDetails(index) {
        this.fillDetails(index);
        this.detailsOverlay.classList.remove("hidden");
        document.activeElement?.blur();
        // Pop in: fade the background in while the card grows from slightly smaller
        this.detailsOverlay.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 150 });
        this.detailsCard.animate([{ transform: "scale(0.85)" }, { transform: "scale(1)" }], { duration: 180 });
    }

    fillDetails(index) {
        this.shownIndex = index;
        const shape = ALL[index];
        const drawing = drawFilled(shape.name, this.colourOf(index));
        // Twice the gallery size: the same drawing in a box twice as big
        this.detailsPicture.replaceChildren(svg("svg", { width: 200, height: 200, viewBox: "-50 -50 100 100" }, [drawing]));

        this.detailsName.textContent = shape.name[0].toUpperCase() + shape.name.slice(1);
        this.detailsLevel.textContent = String(shape.level);
        this.detailsCounts.textContent = `${shape.sides} straight ${shape.sides === 1 ? "side" : "sides"},  `
            + `${shape.corners} ${shape.corners === 1 ? "corner" : "corners"}`;
        this.detailsHint.textContent = shape.hint;
        this.detailsFact.textContent = shape.fact;
        this.detailsFound.textContent = this.discovered.has(shape.name)
            ? "You've answered this one correctly!"
            : `Not discovered yet: find it in level ${shape.level}.`;
    }

    /** Moves the panel to the previous (-1) or next (+1) shape, wrapping around at the ends. */
    step(direction) {
        this.fillDetails((this.shownIndex + direction + ALL.length) % ALL.length);
    }

    hideDetails() {
        this.detailsOverlay.classList.add("hidden");
    }

    /** Each shape's colour, picked at random the first time, so the same shape keeps it in the details panel. */
    colourOf(index) {
        while (this.colours.length <= index) {
            const previous = this.colours.length === 0 ? null : this.colours[this.colours.length - 1];
            this.colours.push(randomSoftColour(previous)); // neighbours never share a colour
        }
        return this.colours[index];
    }
}
