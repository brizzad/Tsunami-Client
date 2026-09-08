<script lang="ts">
    import {onMount} from "svelte";
    import {scale} from "svelte/transition";
    import {cubicOut} from "svelte/easing";
    import type {OrphanPack, Pack, PackLibrary, PackVersion} from "../../../../integration/types";
    import {
        getPackLibrary,
        installPack,
        packLogin,
        packLogout,
        setPackApplied,
        uninstallPack
    } from "../../../../integration/rest";
    import ScaledClickGuiContent from "../../ScaledClickGuiContent.svelte";
    import PackCard from "./PackCard.svelte";
    import PackDetail from "./PackDetail.svelte";
    import {compatibilityLabel, formatBytes} from "./pack_visuals";

    let {onBack}: { onBack?: () => void } = $props();

    type Filter = "all" | "installed" | "on";

    let library = $state<PackLibrary | null>(null);
    let loading = $state(true);
    let query = $state("");
    let filter = $state<Filter>("all");
    let selectedSlug = $state<string | null>(null);

    /*
     * Which pack is mid-operation, and what went wrong last.
     *
     * Per-pack rather than global: installing one pack must not grey out the
     * whole grid, because the whole grid is what you are browsing while it
     * downloads.
     */
    let busySlug = $state<string | null>(null);
    let notice = $state<string | null>(null);
    let searchInput: HTMLInputElement;

    let packs = $derived(library?.packs ?? []);
    let orphans = $derived(library?.orphans ?? []);
    let account = $derived(library?.account ?? null);

    let installedCount = $derived(packs.filter((p) => p.installedVersion != null).length + orphans.length);
    let appliedCount = $derived(
        packs.filter((p) => p.applied).length + orphans.filter((o) => o.applied).length
    );

    let matching = $derived.by(() => {
        const needle = query.trim().toLowerCase();

        return packs.filter((pack) => {
            if (filter === "installed" && pack.installedVersion == null) {
                return false;
            }

            if (filter === "on" && !pack.applied) {
                return false;
            }

            if (!needle) {
                return true;
            }

            return pack.title.toLowerCase().includes(needle)
                || pack.slug.toLowerCase().includes(needle)
                || pack.summary.toLowerCase().includes(needle)
                || pack.author.toLowerCase().includes(needle);
        });
    });

    // Orphans are files, not catalogue entries: they only make sense while you
    // are looking at what is on disk.
    let visibleOrphans = $derived(filter === "all" && query.trim().length === 0 ? orphans : []);

    let selected = $derived(packs.find((p) => p.slug === selectedSlug) ?? null);

    async function refresh() {
        library = await getPackLibrary();

        /*
         * Never open on an empty detail pane. A third of the window explaining
         * that you have not clicked anything yet is a third of the window doing
         * nothing, and it made the first screenshot of this look unfinished.
         */
        if (selectedSlug === null) {
            selectedSlug = library.packs[0]?.slug ?? null;
        }
    }

    /**
     * Runs one write and reloads.
     *
     * Every action re-reads the whole library rather than patching the pack in
     * place, because applying a pack changes Minecraft's opinion of the others
     * too - and a grid that patches itself drifts away from what the game
     * actually has loaded.
     */
    async function run(slug: string, work: () => Promise<unknown>) {
        busySlug = slug;
        notice = null;

        try {
            await work();
            await refresh();
        } catch (error) {
            notice = error instanceof Error ? error.message : String(error);
        } finally {
            busySlug = null;
        }
    }

    /*
     * The card's single button: get it, or turn it on and off.
     *
     * Installing the newest version when one is already installed is what
     * "Update" means, and it is the same call - the file name carries the
     * version, so the old one stays until it is removed deliberately.
     */
    function primary(pack: Pack) {
        const latest = pack.versions[pack.versions.length - 1];
        const needsFile = pack.installedVersion == null || pack.installedVersion !== pack.latest;

        if (needsFile && latest) {
            install(pack, latest);
        } else {
            apply(pack, !pack.applied);
        }
    }

    function install(pack: Pack, version: PackVersion) {
        selectedSlug = pack.slug;
        run(pack.slug, () => installPack(pack.slug, version.version));
    }

    function apply(pack: Pack, applied: boolean) {
        if (!pack.installedFile) {
            return;
        }

        run(pack.slug, () => setPackApplied(pack.installedFile!, applied));
    }

    function remove(pack: Pack) {
        if (!pack.installedFile) {
            return;
        }

        run(pack.slug, () => uninstallPack(pack.installedFile!));
    }

    function applyOrphan(orphan: OrphanPack, applied: boolean) {
        run(orphan.file, () => setPackApplied(orphan.file, applied));
    }

    function removeOrphan(orphan: OrphanPack) {
        run(orphan.file, () => uninstallPack(orphan.file));
    }

    function signIn() {
        run("@account", () => packLogin());
    }

    function signOut() {
        run("@account", () => packLogout());
    }

    function clearFilters() {
        query = "";
        filter = "all";
    }

    onMount(async () => {
        try {
            await refresh();
        } finally {
            loading = false;
        }

        // Same reason as the module list: without this the first keystrokes go
        // to the game behind the window.
        searchInput?.focus();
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

                <span class="brand">Packs</span>

                <div class="search-wrap">
                    <input
                            class="search"
                            type="text"
                            placeholder="Search packs"
                            bind:value={query}
                            bind:this={searchInput}
                            spellcheck="false"
                            autocomplete="off"
                    />
                    {#if query.trim().length > 0}
                        <button class="clear" type="button" onclick={() => (query = "")} aria-label="Clear search">
                            &times;
                        </button>
                    {/if}
                </div>

                <!--
                    Signing in is not required to browse or install - the service
                    serves the catalogue to anyone. It is here because knowing
                    whether you are signed in should never require running a
                    command, and everything after Phase 2 needs it.
                -->
                {#if account}
                    <button class="account" type="button" onclick={signOut} title="Sign out">
                        <span class="who">{account.username}</span>
                        <span class="role">{account.role}</span>
                    </button>
                {:else}
                    <button class="account signin" type="button" onclick={signIn} disabled={busySlug === "@account"}>
                        {busySlug === "@account" ? "Verifying…" : "Sign in"}
                    </button>
                {/if}
            </header>

            <div class="layout">
                <nav class="sidebar">
                    <p class="nav-label">Library</p>

                    <button class="nav-item" class:active={filter === "all"} type="button"
                            onclick={() => (filter = "all")}>
                        <span>All packs</span>
                        <span class="count muted">{packs.length}</span>
                    </button>

                    <button class="nav-item" class:active={filter === "installed"} type="button"
                            onclick={() => (filter = "installed")}>
                        <span>Installed</span>
                        <span class="count muted">{installedCount}</span>
                    </button>

                    <button class="nav-item" class:active={filter === "on"} type="button"
                            onclick={() => (filter = "on")}>
                        <span>Turned on</span>
                        <span class="count" class:muted={appliedCount === 0}>{appliedCount}</span>
                    </button>

                    <div class="nav-spacer"></div>

                    <!--
                        The service address is shown because "no packs" and "the
                        service is not running" look identical otherwise, and the
                        first thing anyone needs to know is which one it is.
                    -->
                    {#if library}
                        <p class="nav-label">Service</p>
                        <p class="nav-note" class:down={!library.reachable}>
                            <span class="status-dot" class:down={!library.reachable}></span>
                            {library.reachable ? "Connected" : "Unreachable"}
                        </p>
                        <p class="nav-host">{library.baseUrl}</p>
                    {/if}
                </nav>

                <section class="content">
                    {#if notice}
                        <p class="notice">{notice}</p>
                    {/if}

                    {#if loading}
                        <div class="grid">
                            {#each Array(4) as _, i (i)}
                                <div class="skeleton"></div>
                            {/each}
                        </div>
                    {:else if library && !library.reachable && packs.length === 0}
                        <div class="empty" class:grow={visibleOrphans.length === 0}>
                            <p class="empty-title">The pack service is not reachable</p>
                            <p class="hint">{library.error ?? "No reason given."}</p>
                            <p class="hint">Packs you already installed still work and can be turned on below.</p>
                            <button class="empty-action" type="button" onclick={refresh}>Try again</button>
                        </div>
                    {:else if matching.length === 0 && visibleOrphans.length === 0}
                        <div class="empty" class:grow={visibleOrphans.length === 0}>
                            <p class="empty-title">Nothing matches</p>
                            <p class="hint">Try a different search, or clear the filters.</p>
                            <button class="empty-action" type="button" onclick={clearFilters}>Show everything</button>
                        </div>
                    {:else}
                        {#if query.trim().length > 0 || filter !== "all"}
                            <p class="hint count-line">Showing {matching.length} of {packs.length}</p>
                        {/if}

                        <div class="grid">
                            {#each matching as pack (pack.slug)}
                                <PackCard
                                        {pack}
                                        selected={selectedSlug === pack.slug}
                                        busy={busySlug === pack.slug}
                                        onSelect={(slug) => (selectedSlug = slug)}
                                        onPrimary={primary}
                                />
                            {/each}
                        </div>

                    {/if}

                    <!--
                        Outside every branch above, deliberately. When the service
                        is unreachable the panel says the packs you already have
                        still work - and it used to say that with nothing
                        underneath it, because this block lived inside the branch
                        that panel replaces.
                    -->
                    {#if !loading && visibleOrphans.length > 0}
                        <p class="section-title">Not in the catalogue</p>
                        <p class="hint">
                            Files in <code>resourcepacks/</code> that this service no longer lists.
                        </p>

                        <div class="orphans">
                            {#each visibleOrphans as orphan (orphan.file)}
                                <div class="orphan">
                                    <span class="orphan-name">{orphan.file}</span>
                                    <span class="orphan-meta">
                                        {formatBytes(orphan.sizeBytes)}
                                        {#if compatibilityLabel(orphan.compatibility)}
                                            · {compatibilityLabel(orphan.compatibility)}
                                        {/if}
                                    </span>
                                    <button
                                            class="orphan-action toggle"
                                            class:on={orphan.applied}
                                            type="button"
                                            disabled={busySlug === orphan.file}
                                            onclick={() => applyOrphan(orphan, !orphan.applied)}
                                    >
                                        {orphan.applied ? "Turn off" : "Turn on"}
                                    </button>
                                    <button
                                            class="orphan-action danger"
                                            type="button"
                                            disabled={busySlug === orphan.file}
                                            onclick={() => removeOrphan(orphan)}
                                    >
                                        Remove
                                    </button>
                                </div>
                            {/each}
                        </div>
                    {/if}
                </section>

                <aside class="detail">
                    <PackDetail
                            pack={selected}
                            busy={busySlug === selected?.slug}
                            onInstall={install}
                            onApply={apply}
                            onRemove={remove}
                    />
                </aside>
            </div>
        </div>
    </div>
</ScaledClickGuiContent>

<style lang="scss">
  /*
   * The same shell as the module list, deliberately. This is a second window in
   * a client that has exactly one window idiom, and a pack browser that framed
   * itself differently would read as a different program bolted on.
   */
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
    /* Percentages of the scaled stage, not vh - see the note in ClickGui. */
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

  .search-wrap {
    position: relative;
    flex: 1;
    display: flex;
  }

  .search {
    flex: 1;
    padding: 8px 32px 8px 12px;
    border: 1px solid transparent;
    border-radius: 8px;
    background-color: color-mix(in srgb, var(--text-color) 8%, transparent);
    color: var(--clickgui-text-color);
    font-family: inherit;
    font-size: 13px;
    transition: border-color 140ms ease, background-color 140ms ease;

    &::placeholder {
      color: var(--clickgui-text-dimmed-color);
    }

    &:focus {
      outline: none;
      border-color: var(--accent-color);
      background-color: color-mix(in srgb, var(--text-color) 12%, transparent);
    }
  }

  .clear {
    position: absolute;
    right: 6px;
    top: 50%;
    transform: translateY(-50%);
    width: 20px;
    height: 20px;
    border: none;
    border-radius: 50%;
    background-color: transparent;
    color: var(--clickgui-text-dimmed-color);
    font-size: 16px;
    line-height: 1;
    cursor: pointer;

    &:hover {
      color: var(--clickgui-text-color);
      background-color: var(--clickgui-module-hover-background-color);
    }
  }

  .account {
    display: flex;
    align-items: center;
    gap: 7px;
    padding: 6px 12px;
    border: 1px solid var(--clickgui-base-70-color);
    border-radius: 999px;
    background-color: transparent;
    color: var(--clickgui-text-color);
    font-family: inherit;
    font-size: 12px;
    cursor: pointer;
    white-space: nowrap;
    transition: border-color 120ms ease, background-color 120ms ease;

    &:hover:not(:disabled) {
      border-color: var(--accent-color);
    }

    &:disabled {
      cursor: progress;
      opacity: 0.75;
    }
  }

  .signin {
    border-color: var(--accent-color);
    color: var(--accent-color);
  }

  .who {
    font-weight: 600;
  }

  .role {
    padding: 1px 6px;
    border-radius: 999px;
    background-color: var(--accent-subtle-background-color);
    color: var(--accent-color);
    font-size: 10px;
    text-transform: uppercase;
    letter-spacing: 0.05em;
  }

  .layout {
    display: grid;
    grid-template-columns: 168px minmax(0, 1fr) 300px;
    flex: 1;
    min-height: 0;
  }

  .sidebar {
    display: flex;
    flex-direction: column;
    gap: 2px;
    padding: 12px 10px;
    border-right: 1px solid var(--clickgui-base-70-color);
    overflow: hidden;
  }

  .nav-spacer {
    flex: 1;
  }

  .nav-label {
    margin: 2px 12px 4px;
    font-size: 10px;
    font-weight: 600;
    letter-spacing: 0.09em;
    text-transform: uppercase;
    color: var(--clickgui-text-dimmed-color);
  }

  .nav-item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    padding: 8px 12px;
    border: none;
    border-radius: 8px;
    background-color: transparent;
    color: var(--clickgui-text-dimmed-color);
    font-family: inherit;
    font-size: 13px;
    text-align: left;
    cursor: pointer;
    transition: background-color 120ms ease, color 120ms ease;

    &:hover {
      background-color: var(--clickgui-module-hover-background-color);
      color: var(--clickgui-text-color);
    }

    &.active {
      background-color: var(--accent-subtle-background-color);
      color: var(--clickgui-text-color);
    }
  }

  .count {
    min-width: 18px;
    padding: 1px 6px;
    border-radius: 999px;
    background-color: var(--accent-color);
    color: #fff;
    font-size: 10px;
    font-variant-numeric: tabular-nums;
    text-align: center;

    &.muted {
      background-color: transparent;
      color: var(--clickgui-text-dimmed-color);
    }
  }

  .nav-note {
    display: flex;
    align-items: center;
    gap: 6px;
    margin: 0 12px 2px;
    font-size: 11.5px;
    color: var(--clickgui-text-color);
  }

  .status-dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background-color: var(--success-color);

    &.down {
      background-color: var(--error-color);
    }
  }

  .nav-host {
    margin: 0 12px;
    font-family: ui-monospace, "SFMono-Regular", Consolas, monospace;
    font-size: 10px;
    color: var(--clickgui-text-dimmed-color);
    word-break: break-all;
  }

  .content {
    display: flex;
    flex-direction: column;
    padding: 14px 14px 24px;
    overflow-y: auto;
  }

  /* Errors from an action belong next to the grid you were acting on, not in a
     toast that has gone by the time you look up. */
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

  .grid {
    display: grid;
    /* Three across in the standard window, two when the detail pane and a
       narrow screen squeeze it. Cards below ~160px stop being readable. */
    grid-template-columns: repeat(auto-fill, minmax(165px, 1fr));
    gap: 12px;
    align-content: start;
  }

  .skeleton {
    height: 210px;
    border-radius: 12px;
    background-color: var(--packs-card-background-color);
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

  .empty {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 4px;
    padding: 40px 20px;
    text-align: center;
  }

  /* Only claims the column when there is nothing under it to push away. */
  .grow {
    flex: 1;
  }

  .empty-title {
    margin: 0;
    font-size: 14px;
    font-weight: 500;
    color: var(--clickgui-text-color);
  }

  .empty-action {
    margin-top: 10px;
    padding: 7px 14px;
    border: 1px solid var(--accent-color);
    border-radius: 8px;
    background-color: transparent;
    color: var(--accent-color);
    font-family: inherit;
    font-size: 12px;
    cursor: pointer;

    &:hover {
      background-color: var(--accent-subtle-background-color);
    }
  }

  .hint {
    margin: 4px 0;
    font-size: 11.5px;
    line-height: 1.5;
    color: var(--clickgui-text-dimmed-color);
  }

  .count-line {
    margin: 0 2px 10px;
  }

  .section-title {
    margin: 22px 0 2px;
    font-size: 11px;
    font-weight: 600;
    letter-spacing: 0.09em;
    text-transform: uppercase;
    color: var(--clickgui-text-color);
  }

  .orphans {
    display: flex;
    flex-direction: column;
    gap: 6px;
    margin-top: 8px;
  }

  .orphan {
    display: grid;
    grid-template-columns: minmax(0, 1fr) max-content max-content;
    grid-template-areas: "name on remove" "meta on remove";
    align-items: center;
    column-gap: 8px;
    padding: 9px 12px;
    border-radius: 8px;
    background-color: var(--packs-card-background-color);
  }

  .orphan-name {
    grid-area: name;
    font-family: ui-monospace, "SFMono-Regular", Consolas, monospace;
    font-size: 11.5px;
    color: var(--clickgui-text-color);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .orphan-meta {
    grid-area: meta;
    font-size: 10.5px;
    color: var(--clickgui-text-dimmed-color);
  }

  .orphan-action {
    padding: 5px 11px;
    border: 1px solid var(--accent-color);
    border-radius: 999px;
    background-color: transparent;
    color: var(--accent-color);
    font-family: inherit;
    font-size: 11px;
    font-weight: 600;
    cursor: pointer;

    &:disabled {
      cursor: progress;
      opacity: 0.75;
    }

    &:hover:not(:disabled) {
      background-color: var(--accent-subtle-background-color);
    }

    &.toggle {
      grid-area: on;
    }

    &.on {
      border-color: var(--success-color);
      color: var(--success-color);
    }

    &.danger {
      grid-area: remove;
      border-color: color-mix(in srgb, var(--error-color) 55%, transparent);
      color: var(--error-color);

      &:hover:not(:disabled) {
        background-color: color-mix(in srgb, var(--error-color) 12%, transparent);
      }
    }
  }

  .detail {
    border-left: 1px solid var(--clickgui-base-70-color);
    background-color: var(--clickgui-base-70-color);
    min-height: 0;
  }

  code {
    font-family: ui-monospace, "SFMono-Regular", Consolas, monospace;
    font-size: 10.5px;
  }
</style>
