<script lang="ts">
    /*
     * One row's head in the account quick-switcher.
     *
     * A thin wrapper over PlayerHead so both places that draw a head draw it the
     * same way. It used to be a plain <img> of the avatar URL, which showed the
     * whole skin sheet squashed into a circle once the URL started resolving.
     */
    import PlayerHead from "./PlayerHead.svelte";

    export let url: string;
</script>

<div class="avatar-wrapper">
    <PlayerHead {url} size={50}/>
</div>

<style lang="scss">
  .avatar-wrapper {
    grid-area: a;
    height: 50px;
    width: 50px;
    position: relative;
  }
</style>
