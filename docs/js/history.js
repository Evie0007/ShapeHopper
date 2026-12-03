/**
 * Finished games (GameResult.java) and the score history (ScoreHistory.java).
 * The desktop version saves to a text file; in the browser the same lines are kept in localStorage,
 * so the history stays on this device and browser.
 */

const STORAGE_KEY = "shapehopper.history";
const SEPARATOR = "|"; // shape names never contain | or ,
const MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];

/** One finished game. playedAt is a local time like "2026-12-01T14:05", the same text Java writes. */
export class GameResult {
    constructor(playedAt, score, levelReached, won, shapesPassed) {
        this.playedAt = playedAt;
        this.score = score;
        this.levelReached = levelReached;
        this.won = won;
        this.shapesPassed = shapesPassed;
    }

    /** One line of the history, e.g. 2026-12-01T14:05|150|3|false|circle,square,triangle */
    toLine() {
        return [this.playedAt, this.score, this.levelReached, this.won, this.shapesPassed.join(",")]
            .join(SEPARATOR);
    }

    /** Reads a line written by toLine(). Throws an Error if the line is broken. */
    static fromLine(line) {
        const parts = line.split(SEPARATOR);
        if (parts.length !== 5 || !/^\d{4}-\d\d-\d\dT\d\d:\d\d/.test(parts[0])
                || !/^\d+$/.test(parts[1]) || !/^\d+$/.test(parts[2])) {
            throw new Error("Broken line: " + line);
        }
        return new GameResult(parts[0], Number(parts[1]), Number(parts[2]), parts[3] === "true",
            parts[4] === "" ? [] : parts[4].split(","));
    }
}

/** The time now as "2026-12-01T14:05" (local time, no seconds), like LocalDateTime in Java. */
export function nowText() {
    const d = new Date();
    const two = n => String(n).padStart(2, "0");
    return `${d.getFullYear()}-${two(d.getMonth() + 1)}-${two(d.getDate())}T${two(d.getHours())}:${two(d.getMinutes())}`;
}

/** "2026-12-01T14:05" → "Dec 1, 14:05". */
export function shortDate(playedAt) {
    const [date, time] = playedAt.split("T");
    const [, month, day] = date.split("-").map(Number);
    return `${MONTHS[month - 1]} ${day}, ${time.slice(0, 5)}`;
}

export const ScoreHistory = {

    /** Every saved game, oldest first. Broken lines are skipped; no storage means no games. */
    load() {
        let text = "";
        try {
            text = localStorage.getItem(STORAGE_KEY) ?? "";
        } catch (e) {
            return []; // storage blocked (e.g. some private windows): show an empty history
        }
        const results = [];
        for (const line of text.split("\n")) {
            if (line.trim() === "") {
                continue;
            }
            try {
                results.push(GameResult.fromLine(line));
            } catch (e) {
                console.warn("Skipping a broken line in the history:", line);
            }
        }
        return results;
    },

    /** Adds one game to the end of the history. A failed save is reported but doesn't stop the game. */
    save(result) {
        try {
            const old = localStorage.getItem(STORAGE_KEY) ?? "";
            localStorage.setItem(STORAGE_KEY, old + result.toLine() + "\n");
        } catch (e) {
            console.warn("Could not save the score:", e);
        }
    },

    /** The best score, or 0 if no games have been played. */
    highestScore(results) {
        return results.reduce((best, r) => Math.max(best, r.score), 0);
    },

    /** The names of every shape the player has ever answered correctly, each once. */
    discoveredNames(results) {
        return new Set(results.flatMap(r => r.shapesPassed));
    },

    /** The most recent games first, at most `count` of them. */
    mostRecent(results, count) {
        return [...results]
            .sort((a, b) => b.playedAt.localeCompare(a.playedAt)) // the text sorts in time order
            .slice(0, count);
    },
};
