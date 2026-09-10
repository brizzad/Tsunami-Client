# Known issues

Defects found and reproduced here, not yet fixed. Each entry says how to
reproduce it and how it was confirmed, so nobody has to rediscover it.

---

## The BungeeCord spoofer is a player-impersonation exploit

**Found 2026-09-08 while removing the client-brand spoofer. Not acted on — it
needs Nathan's call. It is now the only one of these left: the ScriptAPI, the
other finding of this shape, was deleted on 2026-09-10.**

`SpooferBungeeCord` rewrites the handshake address to
`"<address>\u0000<host>\u0000<uuid>"`, and `SpooferBungeeCord.CustomUuid` lets
you put **any UUID you like** in that last field. On a proxy that trusts
handshake-forwarded identity and is not firewalled off from the internet — which
is the classic BungeeCord misconfiguration — that is logging in as somebody else.

It is not what Nathan asked to remove; he pointed at the client-brand spoofer and
the "Auto Config" switch, which are gone. But it is squarely in the category the
fork exists to be rid of, and it is worse than the thing that was reported: a
brand spoofer lies about what you are running, this one lies about who you are.

Its UI went with the spoofer widget on the multiplayer screen, so nothing exposes
it any more — but the code still runs off `spoofer.json`, which a user can edit.

---

## ClickGUI commits only the first setting change per module selection

**Fixed and committed (`035a0d046`); not yet checked in a running client.**
Kept here until someone confirms it in game, because that is this project's bar
for done.

After you selected a module in the ClickGUI, the **first** setting you changed
was applied and persisted. Every change after that flipped the switch on screen
but never reached the backend. Selecting another module and coming back
resynced it, and the next single change worked again.

So a player who opened a module and adjusted four things got one of them, and
the UI told them all four took. Nothing was logged.

### The cause

Two things had to be true at once, which is why it survived review.

**One — the settings each-block bound into a copy.** `SettingsPane.svelte` did:

```svelte
$: settings = configurable?.value.filter((v) => v.name !== "Bind" && v.name !== "Hidden") ?? [];

{#each settings as setting (setting.name)}
    <GenericSetting bind:setting={setting} on:change={save}/>
{/each}
```

`filter()` returns a **new array** holding the same object references. A
`bind:` writeback assigns into that array, not into `configurable.value`, and
`save()` sends `configurable`. So any child that *reassigns* its prop writes
into a dead end.

**Two — every setting editor reassigns its prop, from a stale capture.** The
upstream idiom, here in `BooleanSetting.svelte`, is:

```js
const cSetting = setting as BooleanSetting;   // captured once, at init
function handleChange() {
    setting = { ...cSetting };                // reassignment, not mutation
    dispatch("change");
}
```

`cSetting` is a `const` grabbed when the component mounts. The inner control
mutates *that object*.

Together they produce exactly the observed behaviour:

1. First change — `cSetting` still **is** `configurable.value[i]`, so mutating
   it in place reaches `configurable` despite the dead-end writeback.
   `save()` sends it. It commits.
2. `save()` then refetches: `configurable = await getModuleSettings(name)`,
   which replaces every setting object with a fresh one from the server.
3. The keyed each sees unchanged keys, so it **reuses** the child components
   rather than recreating them — and `cSetting` still points at the discarded
   object from step 1.
4. Every later change mutates that orphan. The writeback goes to the filtered
   copy. `configurable.value` is untouched, and `save()` sends it unchanged.

That is why the doc's earlier note was right that `Value.set` was innocent: the
change never arrived at it.

It also explains the resync. Selecting another module sets `configurable = null`,
which empties the list and destroys the children; coming back rebuilds them, so
`cSetting` is captured fresh and one more change gets through.

### The fix

Bind to the real array by index, so the writeback lands where `save()` reads:

```svelte
$: settingIndices = configurable
    ? configurable.value.flatMap((v, i) =>
        v.name === "Bind" || v.name === "Hidden" ? [] : [i])
    : [];

{#each settingIndices as i (configurable.value[i].name)}
    <GenericSetting bind:setting={configurable.value[i]} on:change={save}/>
{/each}
```

The Bind row had the same fault, from `find()`, and is fixed the same way.

This is not a new idea — `tabs/GlobalSettings.svelte` and
`menu/common/setting/WrappedSetting.svelte` both already bind
`something.value[i]`, and neither has ever shown the bug. `SettingsPane.svelte`
was the only place binding into a derived value, and it was the one file the
single-window rework (`1e8b9f2a`) added that touches settings.

### How it was verified

Compiled the real before-and-after shapes with the project's own Svelte 5.33.9
and drove them in jsdom, clicking one setting three times and then a second
setting, without reselecting — the reproduction below, as code. Committed
values per click:

| | AirWalker | SwingSpeed |
| --- | --- | --- |
| before | `true, true, true, true` | `false, false, false, false` |
| after | `true, false, true, true` | `false, false, false, true` |

Before, clicks 2 and 3 never move the value and the fourth click is lost too.
After, every click commits. `npx vite build` is clean.

**Still to do: confirm it in game**, with the reproduction below.

### Reproducing it

1. `./gradlew runClient`, load a world, open the ClickGUI.
2. Render → **Animations** → toggle **AirWalker**. It commits.
3. Toggle **AirWalker** again, and again.
4. Read the stored value:

```sh
node -e "const fs=require('fs');const j=JSON.parse(fs.readFileSync('run/Tsunami/modules.json','utf8'));const f=(n,name)=>{if(n&&typeof n==='object'){if(n.name===name)return n;for(const v of Object.values(n)){const r=f(v,name);if(r)return r;}}return null;};console.log(f(j,'Animations').value.find(v=>v.name==='AirWalker'));"
```

The switch on screen and the stored value should now agree at every step.

`run/Tsunami/modules.json` is the authority here, not the screen. Force a save
first by toggling something on a *different* module, since the config is written
on a change rather than continuously.

### The latent half, deliberately left alone

The stale `const cSetting` capture is still there, in all 22 setting editors.
With the writeback repaired it no longer loses changes — the `{...cSetting}`
spread carries the new value into the real array — but it does mean a child goes
on displaying its own copy after a refetch. If the backend ever answers with a
value different from the one sent (a clamped int, a choice that resets its
siblings), the row will show the sent value rather than the stored one.

Not fixed here because it is upstream's idiom across 22 files, and this fork
keeps upstream's structure so merges stay possible. Worth doing as its own
piece of work, with `const` becoming `$:` and each editor re-checked.

