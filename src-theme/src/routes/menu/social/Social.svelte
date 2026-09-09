<script lang="ts">
    /*
     * Friends, friend requests and direct messages.
     *
     * ## Two kinds of friend, kept apart on purpose
     *
     * **Local friends** are names this client will not treat as a target. They
     * need no account and no network, they work offline, and they are the older
     * feature — `.friend` writes the same list.
     *
     * **Tsunami friends** are accounts on the service. Adding one is a request
     * the other person accepts, and those are the ones you can message.
     *
     * Merging them would be wrong in both directions: a local friend may never
     * have heard of Tsunami, and a Tsunami friend you have not marked locally
     * should stay targetable if that is what you want.
     *
     * ## Why it polls a counter
     *
     * The client holds a websocket to the service and increments a revision when
     * something arrives. This page asks for that number on a timer and does a
     * full read only when it moves — one request per real event rather than one
     * per interval, and it cannot arrive out of order. If the socket is down the
     * number stops moving and messaging still works; it just is not live.
     */
    import {onDestroy, onMount} from "svelte";
    import {
        acceptTsunamiFriend,
        addLocalFriend,
        blockTsunamiUser,
        deleteScreen,
        getSocial,
        getSocialRevision,
        removeLocalFriend,
        removeTsunamiFriend,
        requestTsunamiFriend,
        socialSignIn,
        unblockTsunamiUser
    } from "../../../integration/rest";
    import type {Person, Social} from "../../../integration/types";
    import BottomButtonWrapper from "../common/buttons/BottomButtonWrapper.svelte";
    import ButtonContainer from "../common/buttons/ButtonContainer.svelte";
    import IconTextButton from "../common/buttons/IconTextButton.svelte";
    import OptionBar from "../common/optionbar/OptionBar.svelte";
    import Search from "../common/Search.svelte";
    import PlayerHead from "../common/header/account/PlayerHead.svelte";
    import Conversation from "./Conversation.svelte";

    type Tab = "friends" | "requests" | "local" | "blocked";

    let social: Social | null = null;
    let tab: Tab = "friends";
    let query = "";
    let notice: string | null = null;
    let busy = false;

    let addName = "";
    let selected: Person | null = null;
    let revision = 0;

    let poll: ReturnType<typeof setInterval> | null = null;

    $: friends = social?.friends ?? [];
    $: incoming = social?.incoming ?? [];
    $: outgoing = social?.outgoing ?? [];
    $: blocked = social?.blocked ?? [];
    $: localFriends = social?.local ?? [];

    $: matches = (name: string) =>
        query.trim() === "" || name.toLowerCase().includes(query.trim().toLowerCase());

    $: shownFriends = friends.filter((f) => matches(f.person.username));
    $: shownLocal = localFriends.filter((f) => matches(f.name) || matches(f.alias ?? ""));

    $: unreadTotal = friends.reduce((sum, f) => sum + f.unread, 0);

    async function refresh() {
        social = await getSocial();
        revision = social.revision;

        // Keep the open conversation pointed at the fresh row, so presence and
        // unread on the header do not go stale while you are reading.
        if (selected) {
            selected = friends.find((f) => f.person.uuid === selected?.uuid)?.person ?? selected;
        }
    }

    async function run(work: () => Promise<unknown>) {
        busy = true;
        notice = null;

        try {
            await work();
            await refresh();
        } catch (error) {
            notice = error instanceof Error ? error.message : String(error);
        } finally {
            busy = false;
        }
    }

    function add() {
        const name = addName.trim();
        if (name.length === 0) {
            return;
        }

        addName = "";

        // The tab decides which list you are adding to, which is the only place
        // the distinction has to be made and the only place it is obvious.
        if (tab === "local") {
            run(() => addLocalFriend(name));
        } else {
            run(() => requestTsunamiFriend(name));
        }
    }

    function onAddKey(event: KeyboardEvent) {
        if (event.key === "Enter") {
            add();
        }
    }

    function open(person: Person) {
        selected = person;
        // Opening marks read on the service, so pull the new counts.
        setTimeout(refresh, 400);
    }

    onMount(async () => {
        try {
            await refresh();
        } catch (error) {
            notice = error instanceof Error ? error.message : String(error);
        }

        /*
         * Three seconds. Fast enough that a reply feels immediate given the
         * socket does the actual waking, slow enough to be invisible: the
         * request is a single integer and never touches the service.
         */
        poll = setInterval(async () => {
            try {
                const next = await getSocialRevision();
                if (next.revision !== revision) {
                    await refresh();
                }
            } catch {
                // The client going away is not worth a message on screen.
            }
        }, 3000);
    });

    onDestroy(() => {
        if (poll !== null) {
            clearInterval(poll);
        }
    });
</script>

<OptionBar>
    <Search on:search={(e) => (query = e.detail)}/>
</OptionBar>

{#if notice}
    <p class="notice">{notice}</p>
{/if}

<div class="social">
    <nav class="tabs">
        <button class="tab" class:active={tab === "friends"} type="button" on:click={() => (tab = "friends")}>
            Friends
            {#if unreadTotal > 0}<span class="badge">{unreadTotal}</span>{/if}
        </button>
        <button class="tab" class:active={tab === "requests"} type="button" on:click={() => (tab = "requests")}>
            Requests
            {#if incoming.length > 0}<span class="badge">{incoming.length}</span>{/if}
        </button>
        <button class="tab" class:active={tab === "local"} type="button" on:click={() => (tab = "local")}>
            Local
        </button>
        {#if blocked.length > 0}
            <button class="tab" class:active={tab === "blocked"} type="button" on:click={() => (tab = "blocked")}>
                Blocked
            </button>
        {/if}

        <span class="spacer"></span>

        {#if social}
            {#if social.signedIn}
                <span class="status">
                    <span class="dot" class:live={social.live}></span>
                    {social.username}{social.live ? "" : " · not live"}
                </span>
            {:else}
                <button class="signin" type="button" disabled={busy} on:click={() => run(socialSignIn)}>
                    {busy ? "Verifying…" : "Sign in"}
                </button>
            {/if}
        {/if}
    </nav>

    <div class="panes">
        <section class="list">
            {#if tab !== "blocked"}
                <div class="add">
                    <input
                            class="add-input"
                            type="text"
                            placeholder={tab === "local" ? "Minecraft name" : "Tsunami player name"}
                            bind:value={addName}
                            on:keydown={onAddKey}
                            disabled={busy || (tab !== "local" && !social?.signedIn)}
                    />
                    <button class="add-button" type="button"
                            disabled={busy || addName.trim().length === 0 || (tab !== "local" && !social?.signedIn)}
                            on:click={add}>
                        {tab === "local" ? "Add" : "Send request"}
                    </button>
                </div>
            {/if}

            {#if tab === "friends"}
                {#if !social?.signedIn}
                    <p class="hint">
                        Sign in to add Tsunami friends and message them. Signing in verifies your
                        Minecraft account with Mojang — there is no password and no email.
                    </p>
                {:else if !social.reachable}
                    <p class="hint error">
                        The Tsunami service is not reachable{social.error ? ` — ${social.error}` : ""}.
                        Your local friends below still work.
                    </p>
                {:else if shownFriends.length === 0}
                    <p class="hint">
                        No Tsunami friends yet. Send somebody a request above — they have to accept
                        before you appear on each other's lists.
                    </p>
                {:else}
                    {#each shownFriends as friend (friend.person.uuid)}
                        <button class="entry" class:selected={selected?.uuid === friend.person.uuid}
                                type="button" on:click={() => open(friend.person)}>
                            <PlayerHead url={friend.person.avatar} size={44}/>
                            <span class="entry-text">
                                <span class="entry-name">
                                    {friend.person.username}
                                    <span class="dot small" class:live={friend.person.online}></span>
                                </span>
                                <span class="entry-sub">
                                    {#if friend.lastMessage}
                                        {friend.lastMessage.mine ? "You: " : ""}{
                                            friend.lastMessage.kind === "text"
                                                ? friend.lastMessage.body
                                                : friend.lastMessage.kind === "image" ? "Sent an image" : "Shared a pack"
                                        }
                                    {:else}
                                        No messages yet
                                    {/if}
                                </span>
                            </span>
                            {#if friend.unread > 0}<span class="badge">{friend.unread}</span>{/if}
                        </button>
                    {/each}
                {/if}
            {:else if tab === "requests"}
                {#if incoming.length === 0 && outgoing.length === 0}
                    <p class="hint">No requests waiting.</p>
                {/if}

                {#each incoming as request (request.person.uuid)}
                    <div class="entry static">
                        <PlayerHead url={request.person.avatar} size={44}/>
                        <span class="entry-text">
                            <span class="entry-name">{request.person.username}</span>
                            <span class="entry-sub">wants to be friends</span>
                        </span>
                        <button class="small-action primary" type="button" disabled={busy}
                                on:click={() => run(() => acceptTsunamiFriend(request.person.uuid))}>
                            Accept
                        </button>
                        <button class="small-action" type="button" disabled={busy}
                                on:click={() => run(() => removeTsunamiFriend(request.person.uuid))}>
                            Decline
                        </button>
                        <button class="small-action danger" type="button" disabled={busy}
                                on:click={() => run(() => blockTsunamiUser(request.person.uuid))}>
                            Block
                        </button>
                    </div>
                {/each}

                {#each outgoing as request (request.person.uuid)}
                    <div class="entry static">
                        <PlayerHead url={request.person.avatar} size={44}/>
                        <span class="entry-text">
                            <span class="entry-name">{request.person.username}</span>
                            <span class="entry-sub">waiting for them to accept</span>
                        </span>
                        <button class="small-action" type="button" disabled={busy}
                                on:click={() => run(() => removeTsunamiFriend(request.person.uuid))}>
                            Cancel
                        </button>
                    </div>
                {/each}
            {:else if tab === "local"}
                <p class="hint">
                    Local friends are stored on this machine and never sent anywhere. This client
                    will not treat them as a target — they do not need a Tsunami account, and you
                    cannot message them.
                </p>

                {#each shownLocal as friend (friend.name)}
                    <div class="entry static">
                        <PlayerHead url={friend.avatar} size={44}/>
                        <span class="entry-text">
                            <span class="entry-name">{friend.alias ?? friend.name}</span>
                            <span class="entry-sub">{friend.name}</span>
                        </span>
                        <button class="small-action danger" type="button" disabled={busy}
                                on:click={() => run(() => removeLocalFriend(friend.name))}>
                            Remove
                        </button>
                    </div>
                {/each}
            {:else}
                <p class="hint">
                    Blocked accounts cannot send you requests or messages. They are not told.
                </p>

                {#each blocked as person (person.uuid)}
                    <div class="entry static">
                        <PlayerHead url={person.avatar} size={44}/>
                        <span class="entry-text">
                            <span class="entry-name">{person.username}</span>
                        </span>
                        <button class="small-action" type="button" disabled={busy}
                                on:click={() => run(() => unblockTsunamiUser(person.uuid))}>
                            Unblock
                        </button>
                    </div>
                {/each}
            {/if}
        </section>

        <aside class="chat">
            {#if selected}
                <Conversation person={selected} {revision}/>
            {:else}
                <div class="chat-empty">
                    <p class="hint centered">
                        Pick a friend to start a conversation. You can send text, images and
                        resource packs.
                    </p>
                </div>
            {/if}
        </aside>
    </div>
</div>

<BottomButtonWrapper>
    <ButtonContainer>
        <IconTextButton icon="icon-back.svg" title="Back" on:click={() => deleteScreen()}/>
    </ButtonContainer>
</BottomButtonWrapper>

<style lang="scss">
  .social {
    display: flex;
    flex-direction: column;
    flex: 1;
    min-height: 0;
    padding: 0 30px;
  }

  .tabs {
    display: flex;
    align-items: center;
    gap: 8px;
    padding-bottom: 12px;
  }

  .tab {
    display: flex;
    align-items: center;
    gap: 7px;
    padding: 8px 16px;
    border: none;
    border-radius: 999px;
    background-color: rgba(255, 255, 255, 0.06);
    color: var(--menu-text-dimmed-color);
    font-family: "Inter", sans-serif;
    font-size: 16px;
    cursor: pointer;

    &:hover {
      color: var(--menu-text-color);
    }

    &.active {
      background-color: var(--accent-color);
      color: #fff;
    }
  }

  .spacer {
    flex: 1;
  }

  .status {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 15px;
    color: var(--menu-text-dimmed-color);
  }

  .dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background-color: var(--menu-text-dimmed-color);

    &.live {
      background-color: var(--menu-account-premium-color, #4fd07a);
    }

    &.small {
      width: 7px;
      height: 7px;
      display: inline-block;
    }
  }

  .signin {
    padding: 8px 16px;
    border: 1px solid var(--accent-color);
    border-radius: 999px;
    background-color: transparent;
    color: var(--accent-color);
    font-family: "Inter", sans-serif;
    font-size: 15px;
    cursor: pointer;
  }

  .panes {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1.1fr);
    gap: 20px;
    flex: 1;
    min-height: 0;
  }

  .list {
    display: flex;
    flex-direction: column;
    gap: 8px;
    overflow-y: auto;
    padding-right: 4px;
  }

  .add {
    display: flex;
    gap: 8px;
  }

  .add-input {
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

    &:disabled {
      opacity: 0.5;
    }
  }

  .add-button {
    padding: 10px 16px;
    border: none;
    border-radius: 8px;
    background-color: var(--accent-color);
    color: #fff;
    font-family: "Inter", sans-serif;
    font-size: 15px;
    cursor: pointer;
    white-space: nowrap;

    &:disabled {
      opacity: 0.45;
      cursor: default;
    }
  }

  .entry {
    display: flex;
    align-items: center;
    gap: 12px;
    width: 100%;
    padding: 10px 12px;
    border: 1px solid transparent;
    border-radius: 10px;
    background-color: rgba(255, 255, 255, 0.05);
    color: var(--menu-text-color);
    font-family: "Inter", sans-serif;
    text-align: left;
    cursor: pointer;

    &:hover:not(.static) {
      background-color: rgba(255, 255, 255, 0.09);
    }

    &.selected {
      border-color: var(--accent-color);
    }

    &.static {
      cursor: default;
    }
  }

  .entry-text {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
  }

  .entry-name {
    display: flex;
    align-items: center;
    gap: 7px;
    font-size: 17px;
    font-weight: 600;
  }

  .entry-sub {
    font-size: 14px;
    color: var(--menu-text-dimmed-color);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .badge {
    min-width: 20px;
    padding: 2px 7px;
    border-radius: 999px;
    background-color: var(--accent-color);
    color: #fff;
    font-size: 12px;
    text-align: center;
  }

  .small-action {
    padding: 7px 12px;
    border: 1px solid rgba(255, 255, 255, 0.14);
    border-radius: 7px;
    background-color: transparent;
    color: var(--menu-text-color);
    font-family: "Inter", sans-serif;
    font-size: 14px;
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

    &.danger:hover:not(:disabled) {
      border-color: var(--error-color, #e05252);
      color: var(--error-color, #e05252);
    }
  }

  .chat {
    min-height: 0;
    padding: 14px 16px;
    border-radius: 12px;
    background-color: rgba(0, 0, 0, 0.22);
  }

  .chat-empty {
    display: flex;
    height: 100%;
    align-items: center;
    justify-content: center;
  }

  .hint {
    margin: 4px 0;
    font-size: 15px;
    line-height: 1.5;
    color: var(--menu-text-dimmed-color);

    &.error {
      color: var(--error-color, #e05252);
    }
  }

  .centered {
    text-align: center;
    max-width: 340px;
  }

  .notice {
    margin: 0 30px 10px;
    padding: 12px 16px;
    border-left: 3px solid var(--error-color, #e05252);
    border-radius: 5px;
    background-color: rgba(224, 82, 82, 0.12);
    color: var(--menu-text-color);
    font-size: 16px;
  }
</style>
