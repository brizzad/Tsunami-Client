<script lang="ts">
    import {createEventDispatcher} from "svelte";
    import type {ConfigurableSetting, ModuleSetting,} from "../../../integration/types";
    import GenericSetting from "./common/GenericSetting.svelte";
    import ExpandArrow from "./common/ExpandArrow.svelte";
    import {setItem} from "../../../integration/persistent_storage";
    import {convertToSpacedString, spaceSeperatedNames} from "../../../theme/theme_config";

    export let setting: ModuleSetting;
    export let path: string;
    export let hideExpandControl: boolean = false;

    const cSetting = setting as ConfigurableSetting;
    const thisPath = `${path}.${cSetting.name}`;

    const dispatch = createEventDispatcher();

    function handleChange() {
        setting = {...cSetting};
        dispatch("change");
    }

    /*
     * The first level of groups inside a module opens by default; deeper ones
     * stay closed. A group the user has opened or closed by hand keeps that
     * state, so this only decides what nobody has chosen yet.
     *
     * This used to be `=== "true"` at every depth, so on a fresh install every
     * nested group started closed - and the only way to open one is a
     * right-click on its header, which nothing in the UI hints at. The bundled
     * mods' own switches were unreachable in practice as a result: reaching 3D
     * Skin Layers meant Misc -> BundledMods -> expand -> right-click
     * "SkinLayers" -> Enabled. A setting nobody can find is a setting that
     * does not exist.
     *
     * Depth rather than "open everything", because Jade alone bridges 83
     * settings. Paths are `clickgui.<module>.<group>[.<subgroup>...]`, so a
     * module's own groups sit at three segments.
     */
    const OPEN_TO_DEPTH = 3;

    /*
     * Versioned, and it has to be.
     *
     * The old code wrote `expanded.toString()` on every render, so a collapsed
     * group persisted "false" without anybody choosing it - and persistent
     * storage is synced to the client, so it survives relaunches. Reading the
     * same key would mean the new default never applied to anyone who had ever
     * opened the ClickGUI: 15 of 32 stored BundledMods entries were exactly
     * that. A new key makes those stale values inert once, and closes recorded
     * from here on stick.
     */
    const expandedKey = `expanded.v2.${thisPath}`;

    const storedState = localStorage.getItem(expandedKey);
    let expanded = hideExpandControl
        ? true
        : storedState !== null
            ? storedState === "true"
            : thisPath.split(".").length <= OPEN_TO_DEPTH;

    $: setItem(expandedKey, expanded.toString());

    function toggleExpanded() {
        if (hideExpandControl) {
            return;
        }
        expanded = !expanded;
    }
</script>

<div class="setting">
    <!-- svelte-ignore a11y-no-static-element-interactions -->
    <div class="head" class:expanded on:contextmenu|preventDefault={toggleExpanded}>
        <div class="title">{$spaceSeperatedNames ? convertToSpacedString(setting.name) : setting.name}</div>
        {#if !hideExpandControl}
            <ExpandArrow bind:expanded />
        {/if}
    </div>

    {#if expanded}
        <div class="nested-settings">
            {#each cSetting.value as setting (setting.name)}
                <GenericSetting path={thisPath} bind:setting on:change={handleChange}/>
            {/each}
        </div>
    {/if}
</div>

<style lang="scss">

  .setting {
    padding: 7px 0;
  }

  .title {
    color: var(--clickgui-text-color);
    font-size: 12px;
    font-weight: 600;
  }

  .head {
    display: flex;
    justify-content: space-between;
    transition: ease margin-bottom .2s;

    &.expanded {
      margin-bottom: 10px;
    }
  }

  .nested-settings {
    border-left: solid 2px var(--clickgui-setting-group-border-color);
    padding-left: 7px;
  }
</style>
