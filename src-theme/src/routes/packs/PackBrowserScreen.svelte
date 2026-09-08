<!--
    The pack browser as a screen of its own.

    It is the same ClickGUI shell with a different starting view, not a second
    window: the browser has always lived in that sidebar and this only decides
    where the player lands. Minecraft's own resource-pack menu opens this, so
    "browse for more" goes somewhere useful instead of to the module list.
-->
<script lang="ts">
    import TabbedClickGui from "../clickgui/TabbedClickGui.svelte";
</script>

<TabbedClickGui initialView="packs"/>
