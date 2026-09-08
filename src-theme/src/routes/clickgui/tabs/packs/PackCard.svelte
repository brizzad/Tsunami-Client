<script lang="ts">
    import type {Pack} from "../../../../integration/types";
    import {monogram, tileGradient} from "./pack_visuals";

    let {pack, selected, busy, onSelect, onPrimary}: {
        pack: Pack;
        selected: boolean;
        busy: boolean;
        onSelect: (slug: string) => void;
        onPrimary: (pack: Pack) => void;
    } = $props();

    /*
     * A pack you installed before a newer version was published. Worth saying on
     * the card rather than only in the detail pane - it is the one piece of
     * state that asks the player to do something.
     */
    let outdated = $derived(
        // Loose null checks throughout: a field the API omits arrives as
        // undefined, and `!== null` would call that a version and mark every
        // installed pack out of date. Caught exactly that way.
        pack.installedVersion != null
        && pack.latest != null
        && pack.installedVersion !== pack.latest
    );

    /*
     * One button per card, and its label is the state.
     *
     * The alternative - Install, Apply and Remove all present at once - makes
     * every card a small form. The detail pane is where the full set lives; this
     * is the single thing you most likely came to do.
     */
    let action = $derived(
        busy ? {label: "Working…", kind: "quiet"}
            : outdated ? {label: "Update", kind: "primary"}
                : pack.installedVersion == null ? {label: "Install", kind: "primary"}
                    : pack.applied ? {label: "Applied", kind: "on"}
                        : {label: "Apply", kind: "secondary"}
    );

    function primary(event: Event) {
        event.stopPropagation();

        if (!busy) {
            onPrimary(pack);
        }
    }
</script>

<!-- svelte-ignore a11y_click_events_have_key_events -->
<div
        class="card"
        class:selected
        class:busy
        role="button"
        tabindex="0"
        onclick={() => onSelect(pack.slug)}
        onkeydown={(e) => (e.key === "Enter" || e.key === " ") && onSelect(pack.slug)}
>
    <div class="tile" style="background-image: {tileGradient(pack.slug)}">
        <span class="monogram">{monogram(pack.title)}</span>

        {#if pack.applied}
            <span class="badge on">On</span>
        {:else if outdated}
            <span class="badge update">Update</span>
        {:else if pack.installedVersion != null}
            <span class="badge installed">Installed</span>
        {/if}
    </div>

    <div class="body">
        <span class="title">{pack.title}</span>
        <span class="author">by {pack.author}</span>
        <p class="summary">{pack.summary}</p>
    </div>

    <div class="footer">
        <span class="version">{pack.latest ?? "—"}</span>

        <button
                class="action {action.kind}"
                type="button"
                disabled={busy}
                onclick={primary}
        >
            {action.label}
        </button>
    </div>
</div>

<style lang="scss">
  .card {
    display: flex;
    flex-direction: column;
    border: 1px solid transparent;
    border-radius: 12px;
    background-color: var(--packs-card-background-color);
    overflow: hidden;
    cursor: pointer;
    text-align: left;
    transition: border-color 130ms ease, transform 130ms ease, background-color 130ms ease;

    &:hover {
      background-color: var(--packs-card-hover-background-color);
      transform: translateY(-2px);
    }

    &.selected {
      border-color: var(--accent-color);
    }

    &.busy {
      cursor: progress;
    }
  }

  /* Fixed ratio so a row of cards lines up whatever the titles do. */
  .tile {
    position: relative;
    aspect-ratio: 16 / 9;
    display: flex;
    align-items: center;
    justify-content: center;
    background-size: cover;
  }

  .monogram {
    font-size: 30px;
    font-weight: 700;
    letter-spacing: 0.04em;
    /* Against a mid-tone tile, white alone can sit on a light stop and vanish. */
    color: #fff;
    text-shadow: 0 2px 10px rgba(0, 0, 0, 0.35);
  }

  .badge {
    position: absolute;
    top: 8px;
    right: 8px;
    padding: 2px 8px;
    border-radius: 999px;
    font-size: 10px;
    font-weight: 600;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    backdrop-filter: blur(6px);

    &.on {
      background-color: var(--success-color);
      color: #fff;
    }

    &.update {
      background-color: var(--warning-color);
      color: #000;
    }

    &.installed {
      background-color: rgba(0, 0, 0, 0.45);
      color: #fff;
    }
  }

  .body {
    display: flex;
    flex-direction: column;
    gap: 2px;
    padding: 10px 12px 4px;
    flex: 1;
  }

  .title {
    font-size: 13.5px;
    font-weight: 600;
    color: var(--clickgui-text-color);
  }

  .author {
    font-size: 11px;
    color: var(--clickgui-text-dimmed-color);
  }

  /* Two lines, so cards in a row stay the same height without truncating to
     uselessness. */
  .summary {
    margin: 6px 0 0;
    font-size: 11.5px;
    line-height: 1.45;
    color: var(--clickgui-text-dimmed-color);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }

  .footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    padding: 8px 12px 12px;
  }

  .version {
    font-size: 11px;
    font-variant-numeric: tabular-nums;
    color: var(--clickgui-text-dimmed-color);
  }

  .action {
    padding: 5px 12px;
    border: 1px solid transparent;
    border-radius: 999px;
    font-family: inherit;
    font-size: 11.5px;
    font-weight: 600;
    cursor: pointer;
    transition: background-color 120ms ease, border-color 120ms ease, color 120ms ease;

    &:disabled {
      cursor: progress;
      opacity: 0.75;
    }

    &.primary {
      background-color: var(--accent-color);
      color: #fff;

      &:hover:not(:disabled) {
        background-color: var(--accent-hover-color);
      }
    }

    &.secondary {
      background-color: transparent;
      border-color: var(--accent-color);
      color: var(--accent-color);

      &:hover:not(:disabled) {
        background-color: var(--accent-subtle-background-color);
      }
    }

    /* Applied is a state you can click to leave, not a disabled button - so it
       stays interactive and only stops shouting. */
    &.on {
      background-color: transparent;
      border-color: var(--success-color);
      color: var(--success-color);

      &:hover:not(:disabled) {
        background-color: color-mix(in srgb, var(--success-color) 14%, transparent);
      }
    }

    &.quiet {
      background-color: var(--clickgui-base-70-color);
      color: var(--clickgui-text-dimmed-color);
    }
  }
</style>
