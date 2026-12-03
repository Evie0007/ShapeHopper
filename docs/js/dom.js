/** Small helpers for making page elements, used by every screen. */

const SVG_NS = "http://www.w3.org/2000/svg";

/** An SVG element, e.g. svg("circle", { r: 10, fill: "white" }). */
export function svg(tag, attrs = {}, children = []) {
    const element = document.createElementNS(SVG_NS, tag);
    for (const [name, value] of Object.entries(attrs)) {
        element.setAttribute(name, value);
    }
    element.append(...children);
    return element;
}

/** An HTML element with an optional class and text, e.g. html("button", "menu-button", "Start"). */
export function html(tag, className = "", text = "") {
    const element = document.createElement(tag);
    if (className) {
        element.className = className;
    }
    if (text) {
        element.textContent = text;
    }
    return element;
}

/**
 * A menu button. Clicking it doesn't move the keyboard focus onto it, so Space never presses
 * a button by accident (like setFocusTraversable(false) in JavaFX).
 */
export function menuButton(text, action) {
    const button = html("button", "menu-button", text);
    button.type = "button";
    button.tabIndex = -1;
    button.addEventListener("mousedown", e => e.preventDefault()); // keep the focus where it was
    button.addEventListener("click", action);
    return button;
}

/** "Back" in the corner of the Gallery and History screens. */
export function backButton(action) {
    const button = html("button", "back-button", "Back");
    button.type = "button";
    button.addEventListener("click", action);
    return button;
}

/** Changes an element's text only when it is different, so the page doesn't redo its layout every frame. */
export function setText(element, text) {
    if (element.textContent !== text) {
        element.textContent = text;
    }
}

/** Slow at both ends, like Interpolator.EASE_BOTH. t goes from 0 to 1. */
export function easeBoth(t) {
    return (1 - Math.cos(Math.PI * t)) / 2;
}
