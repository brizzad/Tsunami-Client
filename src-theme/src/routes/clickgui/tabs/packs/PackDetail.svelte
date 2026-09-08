<script lang="ts">
    import type {Pack, PackVersion} from "../../../../integration/types";
    import {compatibilityLabel, formatBytes, monogram, tileGradient} from "./pack_visuals";

    let {pack, busy, onInstall, onApply, onRemove}: {
        pack: Pack | null;
        busy: boolean;
        onInstall: (pack: Pack, version: PackVersion) => void;
        onApply: (pack: Pack, applied: boolean) => void;
        onRemove: (pack: Pack) => void;
    } = $props();

    let chosen = $state<string | null>(null);

    /*
     * The version the buttons act on.
     *
     * Defaults to the newest and resets whenever the selected pack changes -
     * carrying a chosen version across packs is how you install 1.0.0 of
     * something whose only version is 1.1.0.
     */
    let version = $derived.by((): PackVersion | null => {
        if (!pack || pack.versions.length === 0) {
            return null;
        }

        return pack.versions.find((v) => v.version === chosen)
            ?? pack.versions[pack.versions.length - 1];
    });

    $effect(() => {
        // Referenced so the effect re-runs on a pack change, then cleared.
        pack?.slug;
        chosen = null;
    });

    let installedThis = $derived(
        pack != null && version != null && pack.installedVersion === version.version
    );

    let warning = $derived(compatibilityLabel(pack?.compatibility ?? null));
</script>

<div class="detail">
    {#if !pack}
        <div class="empty">
            <p class="empty-title">No pack selected</p>
            <p class="hint">Pick one to see its versions, size and what Minecraft makes of it.</p>
        </div>
    {:else}
        <div class="hero" style="background-image: {tileGradient(pack.slug)}">
            <span class="monogram">{monogram(pack.title)}</span>
        </div>

        <div class="head">
            <span class="title">{pack.title}</span>
            <span class="author">by {pack.author}</span>
        </div>

        <p class="summary">{pack.summary}</p>

        {#if warning}
            <p class="warning">{warning}</p>
        {/if}

        <p class="label">Versions</p>
        <div class="versions">
            {#each [...pack.versions].reverse() as candidate (candidate.version)}
                <button
                        class="version"
                        class:active={version?.version === candidate.version}
                        type="button"
                        onclick={() => (chosen = candidate.version)}
                >
                    <span class="version-name">
                        {candidate.version}
                        {#if pack.installedVersion === candidate.version}
                            <span class="dot" title="Installed"></span>
                        {/if}
                    </span>
                    <span class="version-meta">
                        {formatBytes(candidate.sizeBytes)} · MC {candidate.mcVersions}
                    </span>
                </button>
            {/each}
        </div>

        {#if version}
            <!--
                The digest is shown because it is the thing that makes an install
                safe, and a number nobody can see is a promise rather than a
                check. It is verified before a byte is written; this is the value
                it was verified against.
            -->
            <p class="label">Verified against</p>
            <p class="digest" title={version.sha256}>sha256 {version.sha256.slice(0, 24)}…</p>
        {/if}

        <div class="actions">
            {#if version && !installedThis}
                <button class="primary" type="button" disabled={busy} onclick={() => onInstall(pack, version)}>
                    {busy ? "Working…" : pack.installedVersion == null ? "Install" : `Install ${version.version}`}
                </button>
            {/if}

            {#if pack.installedVersion != null}
                <button
                        class:on={pack.applied}
                        class="secondary"
                        type="button"
                        disabled={busy}
                        onclick={() => onApply(pack, !pack.applied)}
                >
                    {pack.applied ? "Turn off" : "Turn on"}
                </button>

                <button class="danger" type="button" disabled={busy} onclick={() => onRemove(pack)}>
                    Remove
                </button>
            {/if}
        </div>

        {#if pack.installedVersion != null}
            <p class="hint foot">
                Installed as <code>{pack.installedFile}</code> in <code>resourcepacks/</code>.
            </p>
        {/if}
    {/if}
</div>

<style lang="scss">
  .detail {
    display: flex;
    flex-direction: column;
    height: 100%;
    padding: 14px 16px 18px;
    overflow-y: auto;
  }

  .empty {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 4px;
    flex: 1;
    text-align: center;
  }

  .empty-title {
    margin: 0;
    font-size: 14px;
    font-weight: 500;
    color: var(--clickgui-text-color);
  }

  .hero {
    display: flex;
    align-items: center;
    justify-content: center;
    height: 96px;
    border-radius: 10px;
    background-size: cover;
    flex-shrink: 0;
  }

  .monogram {
    font-size: 34px;
    font-weight: 700;
    color: #fff;
    text-shadow: 0 2px 12px rgba(0, 0, 0, 0.35);
  }

  .head {
    display: flex;
    flex-direction: column;
    gap: 2px;
    margin-top: 12px;
  }

  .title {
    font-size: 15px;
    font-weight: 600;
    color: var(--clickgui-text-color);
  }

  .author {
    font-size: 11.5px;
    color: var(--clickgui-text-dimmed-color);
  }

  .summary {
    margin: 10px 0 0;
    font-size: 12px;
    line-height: 1.5;
    color: var(--clickgui-text-dimmed-color);
  }

  /* Minecraft's verdict, not ours - and the one thing here that can mean the
     pack will not actually draw, so it does not get to look like a caption. */
  .warning {
    margin: 12px 0 0;
    padding: 8px 10px;
    border-left: 2px solid var(--warning-color);
    border-radius: 4px;
    background-color: color-mix(in srgb, var(--warning-color) 12%, transparent);
    font-size: 11.5px;
    line-height: 1.45;
    color: var(--clickgui-text-color);
  }

  .label {
    margin: 16px 0 6px;
    font-size: 10px;
    font-weight: 600;
    letter-spacing: 0.09em;
    text-transform: uppercase;
    color: var(--clickgui-text-dimmed-color);
  }

  .versions {
    display: flex;
    flex-direction: column;
    gap: 4px;
  }

  .version {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    padding: 7px 10px;
    border: 1px solid transparent;
    border-radius: 8px;
    background-color: var(--packs-card-background-color);
    color: var(--clickgui-text-color);
    font-family: inherit;
    font-size: 12px;
    text-align: left;
    cursor: pointer;
    transition: border-color 120ms ease, background-color 120ms ease;

    &:hover {
      background-color: var(--packs-card-hover-background-color);
    }

    &.active {
      border-color: var(--accent-color);
    }
  }

  .version-name {
    display: flex;
    align-items: center;
    gap: 6px;
    font-variant-numeric: tabular-nums;
  }

  .dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background-color: var(--success-color);
  }

  .version-meta {
    font-size: 10.5px;
    color: var(--clickgui-text-dimmed-color);
    font-variant-numeric: tabular-nums;
  }

  .digest {
    margin: 0;
    font-family: ui-monospace, "SFMono-Regular", Consolas, monospace;
    font-size: 10.5px;
    color: var(--clickgui-text-dimmed-color);
    word-break: break-all;
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 18px;
  }

  .actions button {
    padding: 7px 14px;
    border: 1px solid transparent;
    border-radius: 999px;
    font-family: inherit;
    font-size: 12px;
    font-weight: 600;
    cursor: pointer;
    transition: background-color 120ms ease, border-color 120ms ease, color 120ms ease;

    &:disabled {
      cursor: progress;
      opacity: 0.75;
    }
  }

  .primary {
    background-color: var(--accent-color);
    color: #fff;

    &:hover:not(:disabled) {
      background-color: var(--accent-hover-color);
    }
  }

  .secondary {
    background-color: transparent;
    border-color: var(--accent-color);
    color: var(--accent-color);

    &:hover:not(:disabled) {
      background-color: var(--accent-subtle-background-color);
    }

    &.on {
      border-color: var(--success-color);
      color: var(--success-color);

      &:hover:not(:disabled) {
        background-color: color-mix(in srgb, var(--success-color) 14%, transparent);
      }
    }
  }

  /* Deleting a file gets a destructive colour, but not a confirmation dialog:
     the pack is one click away from being downloaded again, and the digest is
     checked either way. */
  .danger {
    background-color: transparent;
    border-color: color-mix(in srgb, var(--error-color) 55%, transparent);
    color: var(--error-color);

    &:hover:not(:disabled) {
      background-color: color-mix(in srgb, var(--error-color) 12%, transparent);
    }
  }

  .hint {
    font-size: 11px;
    line-height: 1.5;
    color: var(--clickgui-text-dimmed-color);
  }

  .foot {
    margin-top: 14px;
  }

  code {
    font-family: ui-monospace, "SFMono-Regular", Consolas, monospace;
    font-size: 10.5px;
  }
</style>
