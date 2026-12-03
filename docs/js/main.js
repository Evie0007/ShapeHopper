/**
 * Starts the web version and switches between screens (App.java and Navigator.java).
 * Each screen is a class with build() (makes its page) and destroy() (stops its loops when leaving).
 */
import { LandingScreen } from "./landing.js";
import { GameScreen } from "./game.js";
import { GalleryScreen } from "./gallery.js";
import { HistoryScreen } from "./historyScreen.js";

const app = document.getElementById("app");
let current = null; // the screen on show

function show(screen) {
    current?.destroy();
    current = screen;
    app.replaceChildren(screen.build());
}

/** Passed to every screen so its buttons can move to another screen. */
const nav = {
    menu: () => show(new LandingScreen(nav)),
    game: () => show(new GameScreen(nav)),
    gallery: () => show(new GalleryScreen(nav)),
    history: () => show(new HistoryScreen(nav)),
};

nav.menu();
