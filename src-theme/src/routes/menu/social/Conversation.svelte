<script lang="ts">
    /*
     * One conversation with one Tsunami friend.
     *
     * ## Reads win over local edits
     *
     * A sent message is not pushed into the list optimistically. The POST
     * returns the stored row and the list is re-read, so what is on screen is
     * always what the server has - which matters most for the two cases that
     * are easy to get wrong: a send that failed, and a pack that has been
     * withdrawn since it was shared.
     */
    import {onDestroy, onMount} from "svelte";
    import type {DirectMessage, Person} from "../../../integration/types";
    import {
        getMessages,
        getSocialRevision,
        sendImageMessage,
        sendMessage,
        uploadImage
    } from "../../../integration/rest";
    import PlayerHead from "../common/header/account/PlayerHead.svelte";

    export let person: Person;
    /** Bumped by the parent when the server says something changed. */
    export let revision = 0;

    let messages: DirectMessage[] = [];
    let draft = "";
    let notice: string | null = null;
    let busy = false;
    let loading = true;
    let list: HTMLElement;
    let filePicker: HTMLInputElement;

    let lastLoadedFor = "";
    let lastRevision = -1;

    // Switching friend, or a live event, re-reads. Both go through one path so
    // the two cannot race into showing one person's messages under another's name.
    $: if (person && (person.uuid !== lastLoadedFor || revision !== lastRevision)) {
        lastLoadedFor = person.uuid;
        lastRevision = revision;
        load();
    }

    async function load() {
        const forUuid = person.uuid;

        try {
            const fetched = await getMessages(forUuid);

            // The friend may have changed while this was in flight.
            if (forUuid !== person.uuid) {
                return;
            }

            messages = fetched;
            notice = null;
        } catch (error) {
            notice = error instanceof Error ? error.message : String(error);
        } finally {
            loading = false;
            queueMicrotask(scrollToEnd);
        }
    }

    function scrollToEnd() {
        if (list) {
            list.scrollTop = list.scrollHeight;
        }
    }

    async function run(work: () => Promise<unknown>) {
        busy = true;
        notice = null;

        try {
            await work();
            await load();
        } catch (error) {
            notice = error instanceof Error ? error.message : String(error);
        } finally {
            busy = false;
        }
    }

    function send() {
        const body = draft.trim();
        if (body.length === 0 || busy) {
            return;
        }

        draft = "";
        run(() => sendMessage(person.uuid, body));
    }

    function onKey(event: KeyboardEvent) {
        if (event.key === "Enter" && !event.shiftKey) {
            event.preventDefault();
            send();
        }
    }

    /*
     * Upload, then attach. Two steps because the upload is content-addressed and
     * reusable: the same picture sent to three people uploads once.
     */
    async function pickImage(event: Event) {
        const input = event.target as HTMLInputElement;
        const file = input.files?.[0];
        input.value = "";

        if (!file) {
            return;
        }

        const caption = draft.trim() || null;
        draft = "";

        await run(async () => {
            const uploaded = await uploadImage(file);
            await sendImageMessage(person.uuid, uploaded.id, caption);
        });
    }

    function timeOf(iso: string): string {
        const date = new Date(iso);
        return Number.isNaN(date.getTime()) ? "" : date.toLocaleTimeString([], {hour: "2-digit", minute: "2-digit"});
    }

    onMount(scrollToEnd);
    onDestroy(() => (messages = []));
</script>

<div class="conversation">
    <header class="who">
        <PlayerHead url={person.avatar} size={40}/>
        <div class="names">
            <span class="username">{person.username}</span>
            <span class="state" class:online={person.online}>
                {person.online ? "online" : "offline"}
            </span>
        </div>
    </header>

    {#if notice}
        <p class="notice">{notice}</p>
    {/if}

    <div class="messages" bind:this={list}>
        {#if loading}
            <p class="hint centered">Loading…</p>
        {:else if messages.length === 0}
            <p class="hint centered">
                Nothing here yet. Say something to {person.username}.
            </p>
        {:else}
            {#each messages as message (message.id)}
                <div class="row" class:mine={message.mine}>
                    <div class="bubble" class:mine={message.mine}>
                        {#if message.kind === "text"}
                            <span class="text">{message.body}</span>
                        {:else if message.kind === "image"}
                            <!--
                                Proxied through the client, so this URL carries no
                                token and works only while the client is running.
                            -->
                            <img class="sent-image" src={message.image} alt="sent image"/>
                            {#if message.body}
                                <span class="text caption">{message.body}</span>
                            {/if}
                        {:else if message.kind === "pack"}
                            <div class="pack">
                                <span class="pack-label">Resource pack</span>
                                <span class="pack-name">{message.packSlug} {message.packVersion}</span>
                                {#if message.packAvailable}
                                    <!--
                                        Deliberately not an install button. Installing
                                        belongs to the pack browser, which does the
                                        digest check - duplicating it here would be a
                                        second download path to keep honest.
                                    -->
                                    <span class="pack-hint">Find it in Resource Packs to install</span>
                                {:else}
                                    <span class="pack-hint gone">No longer available</span>
                                {/if}
                            </div>
                        {/if}

                        <span class="time">{timeOf(message.sentAt)}</span>
                    </div>
                </div>
            {/each}
        {/if}
    </div>

    <div class="composer">
        <input
                class="draft"
                type="text"
                placeholder="Message {person.username}"
                maxlength="2000"
                bind:value={draft}
                on:keydown={onKey}
                disabled={busy}
        />

        <input
                class="hidden-picker"
                type="file"
                accept="image/png,image/jpeg,image/gif"
                bind:this={filePicker}
                on:change={pickImage}
        />

        <button class="action" type="button" title="Send an image" disabled={busy}
                on:click={() => filePicker.click()}>
            Image
        </button>

        <button class="action primary" type="button" disabled={busy || draft.trim().length === 0}
                on:click={send}>
            {busy ? "…" : "Send"}
        </button>
    </div>
</div>

<style lang="scss">
  .conversation {
    display: flex;
    flex-direction: column;
    height: 100%;
    min-height: 0;
  }

  .who {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 0 0 12px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  }

  .names {
    display: flex;
    flex-direction: column;
  }

  .username {
    font-size: 20px;
    font-weight: 600;
    color: var(--menu-text-color);
  }

  .state {
    font-size: 14px;
    color: var(--menu-text-dimmed-color);

    &.online {
      color: var(--menu-account-premium-color);
    }
  }

  .messages {
    flex: 1;
    min-height: 0;
    overflow-y: auto;
    padding: 14px 4px;
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  .row {
    display: flex;

    &.mine {
      justify-content: flex-end;
    }
  }

  .bubble {
    max-width: 78%;
    padding: 9px 12px;
    border-radius: 12px;
    background-color: rgba(255, 255, 255, 0.07);
    display: flex;
    flex-direction: column;
    gap: 4px;

    &.mine {
      background-color: var(--accent-subtle-background-color, rgba(31, 168, 255, 0.22));
    }
  }

  .text {
    font-size: 16px;
    line-height: 1.4;
    color: var(--menu-text-color);
    word-break: break-word;
    white-space: pre-wrap;
  }

  .caption {
    font-size: 15px;
  }

  .sent-image {
    max-width: 100%;
    max-height: 260px;
    border-radius: 8px;
    display: block;
  }

  .pack {
    display: flex;
    flex-direction: column;
    gap: 2px;
  }

  .pack-label {
    font-size: 11px;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--menu-text-dimmed-color);
  }

  .pack-name {
    font-size: 16px;
    font-weight: 600;
    color: var(--menu-text-color);
  }

  .pack-hint {
    font-size: 13px;
    color: var(--menu-text-dimmed-color);

    &.gone {
      color: var(--error-color, #e05252);
    }
  }

  .time {
    align-self: flex-end;
    font-size: 11px;
    color: var(--menu-text-dimmed-color);
  }

  .composer {
    display: flex;
    gap: 8px;
    padding-top: 12px;
    border-top: 1px solid rgba(255, 255, 255, 0.08);
  }

  .draft {
    flex: 1;
    padding: 10px 14px;
    border: 1px solid transparent;
    border-radius: 8px;
    background-color: rgba(255, 255, 255, 0.07);
    color: var(--menu-text-color);
    font-family: "Inter", sans-serif;
    font-size: 16px;

    &::placeholder {
      color: var(--menu-text-dimmed-color);
    }

    &:focus {
      outline: none;
      border-color: var(--accent-color);
    }
  }

  .hidden-picker {
    display: none;
  }

  .action {
    padding: 10px 16px;
    border: 1px solid rgba(255, 255, 255, 0.12);
    border-radius: 8px;
    background-color: transparent;
    color: var(--menu-text-color);
    font-family: "Inter", sans-serif;
    font-size: 15px;
    cursor: pointer;
    white-space: nowrap;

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
  }

  .notice {
    margin: 10px 0 0;
    padding: 10px 14px;
    border-left: 3px solid var(--error-color, #e05252);
    border-radius: 5px;
    background-color: rgba(224, 82, 82, 0.12);
    color: var(--menu-text-color);
    font-size: 15px;
  }

  .hint {
    margin: 0;
    font-size: 16px;
    color: var(--menu-text-dimmed-color);
  }

  .centered {
    margin: auto;
    text-align: center;
    max-width: 420px;
  }
</style>
