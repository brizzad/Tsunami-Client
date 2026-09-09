#!/usr/bin/env node
/**
 * Checks the client social DTOs still match the service view classes.
 *
 * Gson binds by field name, so a rename on either side of this boundary is
 * *silent*: the field simply arrives null and a friends list quietly shows
 * blank usernames. Nothing at compile time connects the two repos, so this is
 * the only thing that would notice.
 *
 *   node scripts/verify-social-wire.mjs
 *
 * The service is a sibling checkout; with it absent the script says so and
 * exits 0, because a launcher-only machine has nothing to compare against.
 *
 * Exits non-zero on a real mismatch, so it can gate CI.
 */
import fs from "node:fs";

/**
 * The client deserialises the service's JSON with Gson by field name. A rename
 * on either side is silent - the field just arrives null - so the two sets of
 * data classes are compared here.
 */
import path from "node:path";

const here = path.dirname(new URL(import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, "$1"));
const clientRoot = path.join(here, "..");

const servicePath = path.join(
    clientRoot, "..", "tsunami-service",
    "src/main/kotlin/net/tsunami/service/social/SocialRoutes.kt");

const clientPath = path.join(
    clientRoot,
    "src/main/kotlin/net/ccbluex/liquidbounce/features/tsunamiservice/SocialApi.kt");

if (!fs.existsSync(servicePath)) {
    console.log("tsunami-service is not checked out beside this repo - nothing to compare");
    process.exit(0);
}

const svc = fs.readFileSync(servicePath, "utf8");
const cli = fs.readFileSync(clientPath, "utf8");

/** Field names of a `data class Name(...)` block. */
function fieldsOf(source, name) {
    const start = source.indexOf(`data class ${name}(`);
    if (start < 0) return null;

    let depth = 0, i = source.indexOf("(", start), end = -1;
    for (; i < source.length; i++) {
        if (source[i] === "(") depth++;
        else if (source[i] === ")") { depth--; if (depth === 0) { end = i; break; } }
    }

    return [...source.slice(start, end).matchAll(/\bval\s+([A-Za-z_][A-Za-z0-9_]*)\s*:/g)].map(m => m[1]);
}

// service type -> client type
const pairs = [
    ["PersonView", "Person"],
    ["MessageView", "Message"],
    ["FriendView", "Friend"],
    ["RequestView", "PendingRequest"],
    ["SocialView", "Graph"],
    ["AttachmentView", "Attachment"],
];

let bad = 0;

for (const [serverName, clientName] of pairs) {
    const a = fieldsOf(svc, serverName);
    const b = fieldsOf(cli, clientName);

    if (!a || !b) {
        console.log(`MISSING ${serverName} -> ${clientName}  (server:${!!a} client:${!!b})`);
        bad++;
        continue;
    }

    const missing = a.filter(f => !b.includes(f));
    const extra = b.filter(f => !a.includes(f));

    // The client renames nothing; it may legitimately omit fields it ignores.
    if (extra.length) {
        console.log(`EXTRA   ${clientName}: ${extra.join(", ")} (server does not send these)`);
        bad++;
    }
    if (missing.length) {
        console.log(`note    ${clientName} ignores: ${missing.join(", ")}`);
    }
    if (!extra.length && !missing.length) {
        console.log(`ok      ${serverName} -> ${clientName}  (${a.length} fields)`);
    } else if (!extra.length) {
        console.log(`ok      ${serverName} -> ${clientName}  (${b.length}/${a.length} fields read)`);
    }
}

console.log(bad === 0 ? "\nWire shapes agree." : `\n${bad} mismatch(es).`);
process.exit(bad === 0 ? 0 : 1);
