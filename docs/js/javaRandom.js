/**
 * The same random number generator as Java's java.util.Random.
 * The background uses fixed seeds (new Random(1), new Random(5), ...), so with this the web
 * version places every cloud, mountain, tree and pebble exactly where the desktop version does.
 * BigInt is used because the generator needs 48-bit whole-number maths.
 */
const MULTIPLIER = 0x5DEECE66Dn;
const MASK = (1n << 48n) - 1n;

export class JavaRandom {
    constructor(seed) {
        this.seed = (BigInt(seed) ^ MULTIPLIER) & MASK;
    }

    /** The next `bits` random bits, as a Java int. */
    next(bits) {
        this.seed = (this.seed * MULTIPLIER + 0xBn) & MASK;
        return Number(BigInt.asIntN(32, this.seed >> BigInt(48 - bits)));
    }

    /** A number from 0 (included) to 1 (not included). */
    nextDouble() {
        return (this.next(26) * 134217728 + this.next(27)) / 9007199254740992; // 2^27 and 2^53
    }

    /** A whole number from 0 to bound - 1. */
    nextInt(bound) {
        if ((bound & -bound) === bound) { // a power of 2
            return Number((BigInt(bound) * BigInt(this.next(31))) >> 31n);
        }
        let bits, value;
        do {
            bits = this.next(31);
            value = bits % bound;
        } while (((bits - value + (bound - 1)) | 0) < 0); // Java's check for an uneven last block
        return value;
    }
}
