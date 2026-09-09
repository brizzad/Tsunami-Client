<script lang="ts">
    /*
     * Adding a friend is typing a name. There is nothing to look up and nobody
     * to ask: the list is local, so any name is valid the moment it is entered,
     * including someone who has never joined a server with you.
     */
    import {createEventDispatcher} from "svelte";
    import Modal from "../common/modal/Modal.svelte";
    import ButtonSetting from "../common/setting/ButtonSetting.svelte";
    import IconTextInput from "../common/setting/IconTextInput.svelte";

    export let visible: boolean;

    let name = "";
    let alias = "";

    const dispatch = createEventDispatcher<{ add: { name: string; alias: string } }>();

    $: disabled = name.trim().length === 0;

    function add() {
        if (disabled) {
            return;
        }

        dispatch("add", {name: name.trim(), alias: alias.trim()});

        name = "";
        alias = "";
        visible = false;
    }
</script>

<Modal bind:visible={visible} title="Add Friend">
    <IconTextInput title="Minecraft name" icon="user" bind:value={name}/>
    <IconTextInput title="Alias (optional)" icon="pen" bind:value={alias}/>
    <ButtonSetting title="Add Friend" on:click={add} {disabled} listenForEnter={true} inset={true}/>
</Modal>
