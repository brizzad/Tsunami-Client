<script lang="ts">
    /*
     * Friends, and who else is running Tsunami.
     *
     * ## What this is honest about
     *
     * A friends list here is **local**. Adding somebody tells nobody, there is
     * no request to accept and no presence: the list lives in
     * `Tsunami/friends.json` and its job is that the client stops treating those
     * players as targets. The panel says so rather than implying a network that
     * does not exist — `docs/backend-assessment.md` is clear that a real social
     * graph needs a service, and there isn't one.
     *
     * The emblem count is the one thing that comes from the service, and it is
     * reported as "not loaded" rather than "zero" when there is nothing to ask,
     * because those look identical on screen and mean opposite things.
     */
    import {onMount} from "svelte";
    import {
        addFriend,
        deleteScreen,
        getSocial,
        removeFriend,
        setFriendAlias
    } from "../../../integration/rest";
    import type {Friend, Social} from "../../../integration/types";
    import BottomButtonWrapper from "../common/buttons/BottomButtonWrapper.svelte";
    import ButtonContainer from "../common/buttons/ButtonContainer.svelte";
    import IconTextButton from "../common/buttons/IconTextButton.svelte";
    import MenuList from "../common/menulist/MenuList.svelte";
    import MenuListItem from "../common/menulist/MenuListItem.svelte";
    import MenuListItemButton from "../common/menulist/MenuListItemButton.svelte";
    import MenuListItemTag from "../common/menulist/MenuListItemTag.svelte";
    import OptionBar from "../common/optionbar/OptionBar.svelte";
    import Search from "../common/Search.svelte";
    import AddFriendModal from "./AddFriendModal.svelte";

    let social: Social | null = null;
    let searchQuery = "";
    let notice: string | null = null;
    let addFriendModalVisible = false;

    // Which friend's alias is being edited, and the text so far.
    let editing: string | null = null;
    let aliasDraft = "";

    $: friends = social?.friends ?? [];
    $: rendered = friends.filter((f) =>
        searchQuery === ""
        || f.name.toLowerCase().includes(searchQuery.toLowerCase())
        || (f.alias ?? "").toLowerCase().includes(searchQuery.toLowerCase())
    );

    async function refresh() {
        social = await getSocial();
    }

    async function run(work: () => Promise<unknown>) {
        notice = null;

        try {
            await work();
            await refresh();
        } catch (error) {
            notice = error instanceof Error ? error.message : String(error);
        }
    }

    function handleSearch(e: CustomEvent<string>) {
        searchQuery = e.detail;
    }

    function beginAlias(friend: Friend) {
        editing = friend.name;
        aliasDraft = friend.alias ?? "";
    }

    async function commitAlias(friend: Friend) {
        const alias = aliasDraft;
        editing = null;
        await run(() => setFriendAlias(friend.name, alias));
    }

    function onAliasKey(event: KeyboardEvent, friend: Friend) {
        if (event.key === "Enter") {
            commitAlias(friend);
        } else if (event.key === "Escape") {
            editing = null;
        }
    }

    onMount(refresh);
</script>

<AddFriendModal
        bind:visible={addFriendModalVisible}
        on:add={(e) => run(() => addFriend(e.detail.name, e.detail.alias))}
/>

<OptionBar>
    <Search on:search={handleSearch}/>
</OptionBar>

{#if notice}
    <p class="notice">{notice}</p>
{/if}

{#if social && friends.length === 0}
    <div class="empty">
        <p class="empty-title">No friends yet</p>
        <p class="hint">
            A friend is a name this client will not treat as a target — useful when you play with
            the same people. Add one below.
        </p>
    </div>
{:else}
    <MenuList elementCount={friends.length}>
        {#each rendered as friend (friend.name)}
            <MenuListItem image={friend.avatar} head={true} title={friend.alias ?? friend.name}>
                <svelte:fragment slot="subtitle">
                    {#if editing === friend.name}
                        <!-- svelte-ignore a11y_autofocus -->
                        <input
                                class="alias-input"
                                autofocus
                                placeholder="Alias (leave empty to clear)"
                                bind:value={aliasDraft}
                                on:keydown={(e) => onAliasKey(e, friend)}
                                on:blur={() => commitAlias(friend)}
                        />
                    {:else}
                        <span class="real-name">{friend.name}</span>
                    {/if}
                </svelte:fragment>

                <svelte:fragment slot="tag">
                    {#if friend.alias}
                        <MenuListItemTag text="alias"/>
                    {/if}
                </svelte:fragment>

                <svelte:fragment slot="active-visible">
                    <MenuListItemButton title="Remove" icon="trash"
                                        on:click={() => run(() => removeFriend(friend.name))}/>
                </svelte:fragment>

                <svelte:fragment slot="always-visible">
                    <MenuListItemButton title="Alias" icon="pen" on:click={() => beginAlias(friend)}/>
                </svelte:fragment>
            </MenuListItem>
        {/each}
    </MenuList>
{/if}

<div class="footnote">
    <p>
        Friends are stored on this machine and never sent anywhere. There is no request to accept
        and no online status — this is who <em>your</em> client treats as a friend.
    </p>
    {#if social}
        <p class="emblem">
            {#if social.emblemLoaded}
                {social.emblemCount} Tsunami {social.emblemCount === 1 ? "player" : "players"} carry the
                emblem beside their nametag.
            {:else}
                Tsunami emblems need the account service, which is not running — nobody will show one yet.
            {/if}
        </p>
    {/if}
</div>

<BottomButtonWrapper>
    <ButtonContainer>
        <IconTextButton icon="icon-plus-circle.svg" title="Add" on:click={() => addFriendModalVisible = true}/>
    </ButtonContainer>

    <ButtonContainer>
        <IconTextButton icon="icon-back.svg" title="Back" on:click={() => deleteScreen()}/>
    </ButtonContainer>
</BottomButtonWrapper>

<style lang="scss">
  .notice {
    margin: 0 30px 10px;
    padding: 12px 16px;
    border-left: 3px solid var(--menu-error-color, #e05252);
    border-radius: 5px;
    background-color: rgba(224, 82, 82, 0.12);
    color: var(--menu-text-color);
    font-size: 18px;
  }

  .empty {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 8px;
    flex: 1;
    padding: 60px 20px;
    text-align: center;
  }

  .empty-title {
    margin: 0;
    font-size: 26px;
    font-weight: 600;
    color: var(--menu-text-color);
  }

  .hint {
    margin: 0;
    max-width: 620px;
    font-size: 18px;
    line-height: 1.5;
    color: var(--menu-text-dimmed-color);
  }

  .footnote {
    padding: 10px 30px 0;

    p {
      margin: 0 0 4px;
      font-size: 16px;
      line-height: 1.45;
      color: var(--menu-text-dimmed-color);
    }
  }

  .emblem {
    color: var(--menu-text-color);
  }

  .real-name {
    color: var(--menu-text-dimmed-color);
  }

  .alias-input {
    background-color: rgba(255, 255, 255, 0.08);
    border: none;
    border-radius: 4px;
    color: var(--menu-text-color);
    font-family: "Inter", sans-serif;
    font-size: 18px;
    padding: 4px 8px;
    width: 260px;

    &:focus {
      outline: 2px solid var(--accent-color);
    }
  }
</style>
