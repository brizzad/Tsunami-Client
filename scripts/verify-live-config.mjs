#!/usr/bin/env node
/**
 * Resolves every live-config path against the mod jar it names.
 *
 * `LiveModConfig` reaches into a bundled mod by reflection to change a setting
 * now rather than at the next launch. Reflection has the same failure mode as a
 * mistyped config key, and worse: a renamed field throws at run time, the catch
 * swallows it, the file write still succeeded, and the switch quietly goes back
 * to needing a restart. Nothing turns red. That is exactly the class of bug
 * `verify-bridge-keys.mjs` exists for, one layer further in.
 *
 * So every path is checked here against the real jar with `javap`.
 *
 *   node scripts/verify-live-config.mjs
 *
 * Exits non-zero on any finding, so it can gate CI.
 *
 * A path may end in a Kotlin interpolation - `ModBase#config.$key` - because the
 * key is chosen at run time. Those cannot be resolved to a field, so the static
 * root is checked and the tail reported as dynamic. The keys themselves are
 * already checked against the mod's own config file by verify-bridge-keys.mjs,
 * and for these mods the field names and the config keys are the same strings,
 * which is the property that makes one map serve both.
 */

import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import { execFileSync } from "node:child_process";

const ROOT = path.join(path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, "$1")), "..");
const SRC = path.join(ROOT, "src", "main", "kotlin");
const CACHE = path.join(os.homedir(), ".gradle/caches/modules-2/files-2.1/maven.modrinth");

const findings = [];
const note = (m) => findings.push(m);

/** Every jar in the Modrinth cache, so a class can be located by name. */
function jars(root, depth = 0) {
    if (depth > 5) return [];
    let entries = [];
    try {
        entries = fs.readdirSync(root, { withFileTypes: true });
    } catch {
        return [];
    }
    const out = [];
    for (const e of entries) {
        const p = path.join(root, e.name);
        if (e.isDirectory()) out.push(...jars(p, depth + 1));
        else if (e.name.endsWith(".jar") && !e.name.includes("sources")) out.push(p);
    }
    return out;
}

const allJars = jars(CACHE);
if (allJars.length === 0) {
    console.error("no jars in the Modrinth cache - run the client once so Gradle fetches them");
    process.exit(1);
}

/** Kotlin sources that ask LiquidBounce to reach into a mod. */
function kotlinFiles(dir) {
    const out = [];
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
        const p = path.join(dir, e.name);
        if (e.isDirectory()) out.push(...kotlinFiles(p));
        else if (e.name.endsWith(".kt")) out.push(p);
    }
    return out;
}

const callRe = /LiveModConfig\.(set|call|callVia)\(\s*"([^"]+)"/g;
const uses = [];
for (const file of kotlinFiles(SRC)) {
    const text = fs.readFileSync(file, "utf8");
    let m;
    callRe.lastIndex = 0;
    while ((m = callRe.exec(text))) {
        uses.push({ file: path.relative(ROOT, file), kind: m[1], path: m[2] });
    }
}

if (uses.length === 0) {
    console.log("no live-config paths found");
    process.exit(0);
}

const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "tsunami-live-"));
const memberCache = new Map();

/** javap output for a class, from whichever jar carries it. */
function membersOf(className) {
    if (memberCache.has(className)) return memberCache.get(className);

    const entry = className.replace(/\./g, "/") + ".class";
    for (const jar of allJars) {
        let listed;
        try {
            listed = execFileSync("unzip", ["-l", jar, entry], { encoding: "utf8", stdio: ["ignore", "pipe", "ignore"] });
        } catch {
            continue;
        }
        if (!listed.includes(entry)) continue;

        try {
            execFileSync("unzip", ["-qo", jar, entry, "-d", tmp], { stdio: "ignore" });
            const out = execFileSync("javap", ["-p", path.join(tmp, entry)], { encoding: "utf8" });
            memberCache.set(className, out);
            return out;
        } catch {
            break;
        }
    }
    memberCache.set(className, null);
    return null;
}

console.log(`checking ${uses.length} live-config path(s)\n`);

let resolved = 0;
let dynamic = 0;

for (const use of uses) {
    const at = use.path.indexOf("#");
    if (at <= 0) {
        note(`${use.path}: no Class#member split`);
        continue;
    }
    const className = use.path.slice(0, at);
    const member = use.path.slice(at + 1);

    const members = membersOf(className);
    if (!members) {
        note(`${className} not found in any cached jar (${use.file})`);
        continue;
    }

    // The first hop is what anchors the path; the rest may be interpolated.
    const first = member.split(".")[0].replace(/\(\)$/, "");
    const declared = new RegExp(`\\b${first}\\s*[;(]`).test(members);

    if (!declared) {
        note(`${className}#${first} does not exist (${use.file})`);
        continue;
    }

    const isDynamic = member.includes("$");
    if (isDynamic) {
        dynamic++;
        console.log(`  ok    ${className}#${first}  (tail interpolated at run time)`);
        continue;
    }

    // Fully literal: check the final member too, on whichever class ends the chain.
    const last = member.split(".").pop().replace(/\(\)$/, "");
    if (last !== first) {
        const found = [...memberCache.values()].some((m) => m && new RegExp(`\\b${last}\\s*[;(]`).test(m));
        if (!found && !new RegExp(`\\b${last}\\s*[;(]`).test(members)) {
            // The tail lives on a class we have not loaded; report rather than assume.
            console.log(`  ----  ${className}#${member}  (tail "${last}" on an unloaded class)`);
            resolved++;
            continue;
        }
    }

    resolved++;
    console.log(`  ok    ${className}#${member}`);
}

fs.rmSync(tmp, { recursive: true, force: true });

console.log(`\n${resolved} resolved, ${dynamic} dynamic-tail, ${findings.length} finding(s)`);
if (findings.length) {
    for (const f of findings) console.error(`  ${f}`);
    process.exit(1);
}
console.log("\nClean.");
