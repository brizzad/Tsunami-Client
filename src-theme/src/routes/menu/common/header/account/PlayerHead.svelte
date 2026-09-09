<script lang="ts">
    /*
     * A player's head, cropped out of their skin sheet.
     *
     * ## Why it is not just an <img>
     *
     * The endpoint answers with the whole 64x64 skin, because that is what
     * Minecraft has in memory and cropping server-side would mean a second
     * endpoint and a second cache. The head is columns 8-16, rows 8-16 of that
     * sheet, so it is scaled up and offset until the face fills the box - the
     * same technique `TargetHud` has used all along.
     *
     * ## Why it is not an <object>
     *
     * It used to be, and that is what made the avatar "sometimes nothing,
     * sometimes a mess": an <object> whose resource fails to load renders
     * whatever the browser decides - the fallback, a blank embed, or the error
     * document itself. An <img> has one failure mode, `onerror`, and this hides
     * the broken image and lets the Steve painted underneath show through.
     */
    export let url: string;
    export let size = 68;
    export let alt = "avatar";

    /** 64px sheet, 8px face: the face is an eighth of the sheet each way. */
    const SHEET = 8;

    let broken = false;

    // A new URL is a new attempt - otherwise switching accounts after one
    // failure leaves every later avatar hidden.
    $: if (url) {
        broken = false;
    }

    $: scaled = size * SHEET;

    /* Face at sheet column 8, hat layer at column 40 - both on row 8. */
    $: faceOffset = -size;
    $: hatOffset = -size * 5;
</script>

<span class="player-head" style="width: {size}px; height: {size}px;">
    {#if !broken}
        <img
                class="sheet"
                src={url}
                {alt}
                style="width: {scaled}px; height: {scaled}px; left: {faceOffset}px; top: {faceOffset}px;"
                on:error={() => (broken = true)}
        />

        <!--
            The hat layer, over the face, the way the game draws it. Usually
            transparent; when it is not, leaving it out is what makes a head
            look wrong next to the same player in game.
        -->
        <img
                class="sheet"
                src={url}
                alt=""
                aria-hidden="true"
                style="width: {scaled}px; height: {scaled}px; left: {hatOffset}px; top: {faceOffset}px;"
        />
    {/if}
</span>

<style lang="scss">
  .player-head {
    position: relative;
    display: block;
    overflow: hidden;
    border-radius: 50%;
    /* Steve sits under the sheet rather than replacing it, so a skin that never
       loads leaves a head rather than a hole. */
    background-image: url("/img/steve.png");
    background-size: cover;
    background-repeat: no-repeat;
    image-rendering: pixelated;
  }

  .sheet {
    position: absolute;
    max-width: none;
    image-rendering: pixelated;
  }
</style>
