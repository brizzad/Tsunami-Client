/*
 * Look-and-feel helpers for the pack browser.
 *
 * The service publishes no artwork - `pack` carries a slug, a title, a summary
 * and an author, and nothing else - so a grid of packs has no image to show. The
 * honest options were a grid of grey rectangles or a generated mark, and a grid
 * of grey rectangles reads as a page that failed to load.
 *
 * So every pack gets a tile derived from its slug: the same pack is always the
 * same colour, on every machine, with no request and no cache. It is decoration
 * that happens to be stable, not data.
 */

/**
 * A small, stable hash of the slug.
 *
 * FNV-1a, because it is eight lines and spreads short similar strings well -
 * `tsunami-blue` and `tsunami-quiet` must not land on the same hue, and with a
 * naive character sum they very nearly do.
 */
function hash(value: string): number {
    let h = 0x811c9dc5;

    for (let i = 0; i < value.length; i++) {
        h ^= value.charCodeAt(i);
        h = Math.imul(h, 0x01000193);
    }

    return h >>> 0;
}

/**
 * The tile background for a pack.
 *
 * Hues are held to a 150-degree arc through blue, cyan and violet rather than
 * the whole wheel. A full-spectrum grid looks like a colour picker; this looks
 * like it belongs to a client called Tsunami, and still gives neighbouring packs
 * visibly different tiles.
 */
export function tileGradient(slug: string): string {
    const h = hash(slug);
    const hue = 186 + (h % 150);
    const shift = 24 + ((h >> 8) % 26);

    return `linear-gradient(140deg,
        hsl(${hue}deg 58% 54%) 0%,
        hsl(${(hue + shift) % 360}deg 62% 38%) 100%)`;
}

/** One or two letters, taken from the words a human would read out. */
export function monogram(title: string): string {
    const words = title
        .split(/[\s_-]+/)
        .filter((word) => word.length > 0);

    if (words.length === 0) {
        return "?";
    }

    if (words.length === 1) {
        return words[0].slice(0, 2).toUpperCase();
    }

    return (words[0][0] + words[words.length - 1][0]).toUpperCase();
}

/**
 * Sizes as a person reads them.
 *
 * Packs here are currently a few hundred bytes and will one day be tens of
 * megabytes, so this has to stay sensible across four orders of magnitude
 * without ever printing "0.0 MB".
 */
export function formatBytes(bytes: number): string {
    if (bytes < 1024) {
        return `${bytes} B`;
    }

    if (bytes < 1024 * 1024) {
        return `${(bytes / 1024).toFixed(1)} KB`;
    }

    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

/**
 * What Minecraft's verdict means, in words rather than an enum name.
 *
 * `null` is the common case - nothing installed, so nothing to judge - and gets
 * no badge at all rather than a reassuring one.
 */
export function compatibilityLabel(compatibility: string | null): string | null {
    switch (compatibility) {
        case "TOO_OLD":
            return "Built for an older Minecraft";
        case "TOO_NEW":
            return "Built for a newer Minecraft";
        case "UNKNOWN":
            return "Minecraft cannot place this version";
        case "MISSING":
            return "Minecraft did not accept this file";
        default:
            return null;
    }
}
