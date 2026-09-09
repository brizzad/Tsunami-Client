<script lang="ts">
    import {onMount} from "svelte";
    import {scale} from "svelte/transition";
    import {cubicOut} from "svelte/easing";
    import type {Profile, ProfileLibrary} from "../../../../integration/types";
    import {
        deleteProfile,
        getProfileLibrary,
        loadProfile,
        openProfileFolder,
        saveProfile
    } from "../../../../integration/rest";
    import ScaledClickGuiContent from "../../ScaledClickGuiContent.svelte";

    let {onBack}: { onBack?: () => void } = $props();

    let library = $state<ProfileLibrary | null>(null);
    let loading = $state(true);
    let newName = $state("");
    let nameInput: HTMLInputElement;

    /*
     * Which profile is mid-operation, and what went wrong last. Per-profile
     * rather than global, so saving one does not grey out the list you are
     * reading while it writes.
     */
    let busy = $state<string | null>(null);
    let notice = $state<string | null>(null);

    /*
     * Delete and overwrite both ask, and they ask in the row rather than in a
     * modal - a profile is somebody's whole setup and a misclick that replaces
     * it has no undo, but a dialog over a game window is a worse answer than a
     * second click on the button you already reached for.
     */
    let confirming = $state<string | null>(null);

    let profiles = $derived(library?.profiles ?? []);
    let active = $derived(library?.active ?? "");

    let trimmedName = $derived(newName.trim());
    let overwrites = $derived(
        trimmedName.length > 0 && profiles.some((p) => p.name.toLowerCase() === trimmedName.toLowerCase())
    );

    async function refresh() {
        library = await getProfileLibrary();
    }

    /** Runs one write, then re-reads. Never patches the list in place. */
    async function run(key: string, work: () => Promise<unknown>) {
        busy = key;
        notice = null;
        confirming = null;

        try {
            await work();
            await refresh();
        } catch (error) {
            notice = error instanceof Error ? error.message : String(error);
        } finally {
            busy = null;
        }
    }

    async function save() {
        if (trimmedName.length === 0) {
            return;
        }

        // Overwriting is the common case - it is how you update a profile you
        // are still tuning - so it asks once rather than being refused.
        if (overwrites && confirming !== `save:${trimmedName}`) {
            confirming = `save:${trimmedName}`;
            return;
        }

        const name = trimmedName;
        await run(`save:${name}`, () => saveProfile(name));
        newName = "";
    }

    function load(profile: Profile) {
        run(`load:${profile.name}`, () => loadProfile(profile.name));
    }

    function remove(profile: Profile) {
        if (confirming !== `delete:${profile.name}`) {
            confirming = `delete:${profile.name}`;
            return;
        }

        run(`delete:${profile.name}`, () => deleteProfile(profile.name));
    }

    function saveOver(profile: Profile) {
        if (confirming !== `over:${profile.name}`) {
            confirming = `over:${profile.name}`;
            return;
        }

        run(`over:${profile.name}`, () => saveProfile(profile.name));
    }

    function onKey(event: KeyboardEvent) {
        if (event.key === "Enter") {
            save();
        }
    }

    onMount(async () => {
        try {
            await refresh();
        } catch (error) {
            notice = error instanceof Error ? error.message : String(error);
        } finally {
            loading = false;
        }

        // Same reason as the module list: without this the first keystrokes go
        // to the game behind the window.
        nameInput?.focus();
    });
</script>

<ScaledClickGuiContent>
    <div class="stage">
        <div class="window" transition:scale|global={{duration: 170, start: 0.97, opacity: 0, easing: cubicOut}}>
            <header class="titlebar">
                {#if onBack}
                    <button class="back" type="button" onclick={onBack} aria-label="Back to modules">
                        <span class="chevron"></span>
                        Modules
                    </button>
                {/if}

                <span class="brand">Profiles</span>

                <span class="tagline">Your modules, settings and HUD in one file</span>

                <!--
                    The whole of import and export. A profile arrives as a file
                    and leaves as a file, so the useful thing a button can do is
                    put you in front of the folder - and it is the one thing a
                    page inside the game cannot do for itself.
                -->
                <button class="folder" type="button" onclick={() => run("@folder", openProfileFolder)}>
                    Open folder
                </button>
            </header>

            <div class="layout">
                <aside class="side">
                    <p class="side-label">Save current setup</p>

                    <input
                            class="name"
                            type="text"
                            placeholder="e.g. PvP"
                            maxlength="48"
                            bind:value={newName}
                            bind:this={nameInput}
                            onkeydown={onKey}
                            spellcheck="false"
                            autocomplete="off"
                    />

                    <button
                            class="save"
                            class:warn={confirming === `save:${trimmedName}`}
                            type="button"
                            disabled={trimmedName.length === 0 || busy !== null}
                            onclick={save}
                    >
                        {#if confirming === `save:${trimmedName}`}
                            Replace {trimmedName}?
                        {:else if overwrites}
                            Save over {trimmedName}
                        {:else}
                            Save
                        {/if}
                    </button>

                    <p class="side-note">
                        Everything the ClickGUI can change: which modules are on, every setting inside
                        them, your keybinds and where your HUD sits.
                    </p>

                    <p class="side-note dim">
                        Your command prefix, language and accounts stay yours — they never travel
                        with a profile.
                    </p>

                    <div class="side-spacer"></div>

                    {#if active}
                        <p class="side-label">Currently on</p>
                        <p class="active-name">{active}</p>
                    {/if}

                    <p class="side-label">Sharing</p>
                    <p class="side-note dim">
                        One file each. Send it to a friend, or drop one they sent you into the
                        folder — it shows up here.
                    </p>
                </aside>

                <section class="content">
                    {#if notice}
                        <p class="notice">{notice}</p>
                    {/if}

                    {#if loading}
                        <div class="list">
                            {#each Array(3) as _, i (i)}
                                <div class="skeleton"></div>
                            {/each}
                        </div>
                    {:else if profiles.length === 0}
                        <div class="empty">
                            <p class="empty-title">No profiles yet</p>
                            <p class="hint">
                                Set the client up how you like it, then give it a name on the left and
                                save. You can keep as many as you want — one for survival, one for PvP.
                            </p>
                        </div>
                    {:else}
                        <div class="list">
                            {#each profiles as profile (profile.name)}
                                <article class="profile" class:current={profile.name === active}
                                         class:broken={Boolean(profile.error)}>
                                    <div class="head">
                                        <span class="title">{profile.name}</span>
                                        {#if profile.name === active}
                                            <span class="badge">Active</span>
                                        {/if}
                                    </div>

                                    {#if profile.error}
                                        <p class="meta error">Not a readable profile — {profile.error}</p>
                                    {:else}
                                        <p class="meta">
                                            {profile.enabledCount} of {profile.moduleCount} modules on
                                            {#if profile.savedAt}· saved {profile.savedAt}{/if}
                                        </p>
                                        <p class="meta dim">
                                            {#if profile.author}by {profile.author}{/if}
                                            {#if profile.clientVersion}· Tsunami {profile.clientVersion}{/if}
                                        </p>

                                        <!--
                                            A sample of what is on, alphabetical. It reads a profile
                                            built for something at a glance - but note what it does
                                            not do: two profiles saved minutes apart from one setup
                                            share their first eight names, so the count above is
                                            what actually tells those apart. Seen in a live run.
                                        -->
                                        {#if profile.enabledModules.length > 0}
                                            <p class="modules">
                                                {profile.enabledModules.slice(0, 8).join(", ")}{profile.enabledModules.length > 8 ? `, +${profile.enabledModules.length - 8} more` : ""}
                                            </p>
                                        {/if}
                                    {/if}

                                    <div class="actions">
                                        {#if !profile.error}
                                            <button
                                                    class="action primary"
                                                    type="button"
                                                    disabled={busy !== null}
                                                    onclick={() => load(profile)}
                                            >
                                                {busy === `load:${profile.name}` ? "Loading…" : "Load"}
                                            </button>

                                            <button
                                                    class="action"
                                                    class:warn={confirming === `over:${profile.name}`}
                                                    type="button"
                                                    disabled={busy !== null}
                                                    onclick={() => saveOver(profile)}
                                            >
                                                {confirming === `over:${profile.name}` ? "Replace?" : "Update"}
                                            </button>
                                        {/if}

                                        <button
                                                class="action danger"
                                                class:warn={confirming === `delete:${profile.name}`}
                                                type="button"
                                                disabled={busy !== null}
                                                onclick={() => remove(profile)}
                                        >
                                            {confirming === `delete:${profile.name}` ? "Delete?" : "Delete"}
                                        </button>
                                    </div>
                                </article>
                            {/each}
                        </div>
                    {/if}
                </section>
            </div>
        </div>
    </div>
</ScaledClickGuiContent>

<style lang="scss">
  /* The same shell as the module list and the pack browser - see the note in
     PackBrowser. One window idiom, three views. */
  .stage {
    position: absolute;
    inset: 0;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .window {
    display: flex;
    flex-direction: column;
    width: min(1040px, 92%);
    height: min(640px, 88%);
    border-radius: 16px;
    overflow: hidden;
    background-color: var(--clickgui-base-90-color);
    box-shadow: 0 24px 60px rgba(0, 0, 0, 0.55);
    backdrop-filter: blur(18px);
  }

  .titlebar {
    display: flex;
    align-items: center;
    gap: 14px;
    padding: 14px 18px;
    border-bottom: 1px solid var(--clickgui-base-70-color);
  }

  .back {
    display: flex;
    align-items: center;
    gap: 7px;
    padding: 5px 11px 5px 8px;
    border: none;
    border-radius: 999px;
    background-color: var(--clickgui-base-70-color);
    color: var(--clickgui-text-dimmed-color);
    font-family: inherit;
    font-size: 12px;
    font-weight: 500;
    cursor: pointer;
    transition: background-color 120ms ease, color 120ms ease;

    &:hover {
      background-color: var(--clickgui-module-hover-background-color);
      color: var(--clickgui-text-color);
    }
  }

  .chevron {
    width: 7px;
    height: 7px;
    border-left: 1.5px solid currentColor;
    border-bottom: 1.5px solid currentColor;
    transform: rotate(45deg);
  }

  .brand {
    font-size: 15px;
    font-weight: 700;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--accent-color);
  }

  .tagline {
    flex: 1;
    font-size: 12px;
    color: var(--clickgui-text-dimmed-color);
  }

  .folder {
    padding: 6px 12px;
    border: 1px solid var(--clickgui-base-70-color);
    border-radius: 999px;
    background-color: transparent;
    color: var(--clickgui-text-color);
    font-family: inherit;
    font-size: 12px;
    cursor: pointer;
    white-space: nowrap;
    transition: border-color 120ms ease;

    &:hover {
      border-color: var(--accent-color);
    }
  }

  .layout {
    display: grid;
    grid-template-columns: 236px minmax(0, 1fr);
    flex: 1;
    min-height: 0;
  }

  .side {
    display: flex;
    flex-direction: column;
    gap: 8px;
    padding: 14px 14px 16px;
    border-right: 1px solid var(--clickgui-base-70-color);
    overflow-y: auto;
  }

  .side-spacer {
    flex: 1;
    min-height: 8px;
  }

  .side-label {
    margin: 0;
    font-size: 10px;
    font-weight: 600;
    letter-spacing: 0.09em;
    text-transform: uppercase;
    color: var(--clickgui-text-dimmed-color);
  }

  .side-note {
    margin: 0;
    font-size: 11.5px;
    line-height: 1.5;
    color: var(--clickgui-text-color);

    &.dim {
      color: var(--clickgui-text-dimmed-color);
    }
  }

  .active-name {
    margin: 0;
    font-size: 14px;
    font-weight: 600;
    color: var(--accent-color);
    word-break: break-word;
  }

  .name {
    padding: 8px 12px;
    border: 1px solid transparent;
    border-radius: 8px;
    background-color: color-mix(in srgb, var(--text-color) 8%, transparent);
    color: var(--clickgui-text-color);
    font-family: inherit;
    font-size: 13px;

    &::placeholder {
      color: var(--clickgui-text-dimmed-color);
    }

    &:focus {
      outline: none;
      border-color: var(--accent-color);
      background-color: color-mix(in srgb, var(--text-color) 12%, transparent);
    }
  }

  .save {
    padding: 9px 12px;
    border: none;
    border-radius: 8px;
    background-color: var(--accent-color);
    color: #fff;
    font-family: inherit;
    font-size: 12.5px;
    font-weight: 600;
    cursor: pointer;
    transition: opacity 120ms ease, background-color 120ms ease;

    &:disabled {
      opacity: 0.4;
      cursor: default;
    }

    &.warn {
      background-color: var(--error-color);
    }
  }

  .content {
    display: flex;
    flex-direction: column;
    padding: 14px 14px 24px;
    overflow-y: auto;
  }

  .notice {
    margin: 0 0 12px;
    padding: 9px 12px;
    border-left: 2px solid var(--error-color);
    border-radius: 4px;
    background-color: color-mix(in srgb, var(--error-color) 12%, transparent);
    font-size: 11.5px;
    line-height: 1.45;
    color: var(--clickgui-text-color);
  }

  .list {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
    gap: 12px;
    align-content: start;
  }

  .skeleton {
    height: 150px;
    border-radius: 12px;
    background-color: var(--clickgui-base-70-color);
    animation: pulse 1.4s ease-in-out infinite;
  }

  @keyframes pulse {
    0%, 100% {
      opacity: 0.45;
    }
    50% {
      opacity: 0.8;
    }
  }

  .profile {
    display: flex;
    flex-direction: column;
    gap: 5px;
    padding: 13px 14px 12px;
    border: 1px solid transparent;
    border-radius: 12px;
    background-color: var(--clickgui-base-70-color);

    &.current {
      border-color: var(--accent-color);
    }

    &.broken {
      border-color: color-mix(in srgb, var(--error-color) 45%, transparent);
    }
  }

  .head {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .title {
    flex: 1;
    font-size: 14.5px;
    font-weight: 650;
    color: var(--clickgui-text-color);
    word-break: break-word;
  }

  .badge {
    padding: 2px 7px;
    border-radius: 999px;
    background-color: var(--accent-subtle-background-color);
    color: var(--accent-color);
    font-size: 9.5px;
    font-weight: 600;
    letter-spacing: 0.05em;
    text-transform: uppercase;
  }

  .meta {
    margin: 0;
    font-size: 11.5px;
    color: var(--clickgui-text-color);

    &.dim {
      color: var(--clickgui-text-dimmed-color);
    }

    &.error {
      color: var(--error-color);
    }
  }

  /* Two lines, then it stops. The point is a glance, not the full list - that
     is what loading it is for. */
  .modules {
    margin: 3px 0 0;
    font-size: 11px;
    line-height: 1.45;
    color: var(--clickgui-text-dimmed-color);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }

  .actions {
    display: flex;
    gap: 6px;
    margin-top: 9px;
  }

  .action {
    flex: 1;
    padding: 7px 10px;
    border: 1px solid var(--clickgui-base-70-color);
    border-radius: 7px;
    background-color: color-mix(in srgb, var(--text-color) 7%, transparent);
    color: var(--clickgui-text-color);
    font-family: inherit;
    font-size: 11.5px;
    font-weight: 550;
    cursor: pointer;
    white-space: nowrap;
    transition: background-color 120ms ease, border-color 120ms ease, color 120ms ease;

    &:hover:not(:disabled) {
      border-color: var(--accent-color);
    }

    &:disabled {
      opacity: 0.45;
      cursor: default;
    }

    &.primary {
      background-color: var(--accent-color);
      border-color: var(--accent-color);
      color: #fff;
    }

    &.danger {
      flex: 0 0 auto;
      color: var(--clickgui-text-dimmed-color);

      &:hover:not(:disabled) {
        border-color: var(--error-color);
        color: var(--error-color);
      }
    }

    &.warn {
      border-color: var(--error-color);
      background-color: color-mix(in srgb, var(--error-color) 20%, transparent);
      color: var(--error-color);
    }
  }

  .empty {
    display: flex;
    flex: 1;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 6px;
    padding: 40px 20px;
    text-align: center;
  }

  .empty-title {
    margin: 0;
    font-size: 15px;
    font-weight: 600;
    color: var(--clickgui-text-color);
  }

  .hint {
    margin: 0;
    max-width: 380px;
    font-size: 12px;
    line-height: 1.55;
    color: var(--clickgui-text-dimmed-color);
  }
</style>
