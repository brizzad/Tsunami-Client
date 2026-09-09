/*
 * This file is part of Tsunami, a fork of LiquidBounce
 * (https://github.com/CCBlueX/LiquidBounce)
 *
 * Copyright (c) 2026 Tsunami contributors
 *
 * Tsunami is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Tsunami is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Tsunami. If not, see <https://www.gnu.org/licenses/>.
 */
package net.ccbluex.liquidbounce.features.profiles

import com.google.gson.JsonObject
import net.ccbluex.liquidbounce.LiquidBounce
import net.ccbluex.liquidbounce.config.ConfigSystem
import net.ccbluex.liquidbounce.config.autoconfig.AutoConfig
import net.ccbluex.liquidbounce.config.gson.fileGson
import net.ccbluex.liquidbounce.config.gson.util.parseTree
import net.ccbluex.liquidbounce.config.types.Config
import net.ccbluex.liquidbounce.features.module.ModuleManager
import net.ccbluex.liquidbounce.integration.theme.component.HudComponentManager
import net.ccbluex.liquidbounce.utils.client.clientLogger
import net.ccbluex.liquidbounce.utils.client.mc
import net.minecraft.SharedConstants
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Profiles: a whole client setup in one file you can hand to somebody.
 *
 * ## What a profile is
 *
 * Every module, whether it is on, and every setting inside it - which is more
 * than it sounds, because the HUD lives inside a module too. `ModuleHud` holds
 * `Themes > Tsunami > Components`, so each HUD element's position, alignment and
 * on/off state travels with the profile. So does every keybind, because a bind
 * is just another value on the module that owns it.
 *
 * That is the entire module tree, which is exactly the thing already written to
 * `Tsunami/modules.json` on every shutdown. A profile is a copy of that tree with
 * a small header on top saying who saved it and when. Nothing is re-implemented
 * here: [ConfigSystem.serializeValueGroup] and [ConfigSystem.deserializeValueGroup]
 * are the same two calls the client uses to save and load itself.
 *
 * ## What a profile deliberately is not
 *
 * **Client settings do not travel.** Your command prefix, language, browser
 * settings and target selection live in `Settings` ([net.ccbluex.liquidbounce
 * .features.global.GlobalManager]), and they stay yours. A YouTuber's PvP profile
 * changing your chat prefix to theirs would be a bug, not a feature.
 *
 * **Accounts, friends and waypoints do not travel either.** They are separate
 * root configs and none of them describes a setup - they describe you.
 *
 * ## Why files, and why one file each
 *
 * "Send this to your friend" has to survive Discord, and a single JSON file
 * does. There is no import step and no format to convert: dropping a file into
 * `Tsunami/profiles/` is installing it, and the folder button in the GUI opens
 * that folder for exactly that reason. Deleting the file is uninstalling it.
 *
 * ## Loading a profile from a different version
 *
 * It works, partially, on purpose. [ConfigSystem.deserializeValueGroup] skips
 * values it does not recognise and logs the ones that fail rather than aborting,
 * so a profile saved before a module existed loads everything else and leaves
 * that module at its default. The alternative - refusing the whole file over one
 * unknown key - would make every profile expire the day the client updates.
 *
 * The header records the client version anyway, so the GUI can say where a
 * profile came from when something does look wrong.
 */
@Suppress("TooManyFunctions")
object ProfileManager : Config("Profiles") {

    private val logger = clientLogger("ProfileManager")

    /**
     * What a profile file says it is.
     *
     * Written and checked, because the folder is a place users drop files into
     * and "this is not a Tsunami profile" is a far better answer than a stack
     * trace from deserializing whatever it actually was.
     */
    const val FORMAT = "tsunami-profile"

    /*
     * The profile's own name lives under `profile`, not `name`, and that is
     * not cosmetic: `name` is the type discriminator in the auto-config
     * format this also reads, where it must be "autoconfig" or "modules".
     * A profile called "modules" writing `"name": "modules"` would read as
     * a bare module tree, and any other name would read as a corrupt one.
     */

    /**
     * Bumped only for a change that older clients could not read correctly.
     * Adding a header field is not one - unknown fields are ignored on both
     * sides, so those cost nothing.
     */
    const val FORMAT_VERSION = 1

    const val EXTENSION = "json"

    private val TIMESTAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    /** A cap, so a pasted paragraph cannot become a file name. */
    private const val MAX_NAME_LENGTH = 48

    val folder: File = File(ConfigSystem.rootFolder, "profiles").apply {
        if (!exists()) {
            mkdirs()
        }
    }

    /**
     * The profile last saved or loaded.
     *
     * Persisted so the GUI can still say which one you are on after a restart -
     * with two or three profiles around, "which am I running" is the first
     * question, and a client that cannot answer it makes you load one just to
     * be sure.
     *
     * It is a label, not a binding. Nothing re-applies it at startup, because
     * the settings are already in `modules.json`; changing a module by hand
     * afterwards does not stop you being "on" the profile you loaded, in the
     * same way editing a document does not change which file you opened.
     */
    var active by text("Active", "").notAnOption()

    /**
     * Thrown for the things a user can actually cause: a bad name, a missing
     * file, a file that is not a profile. The message is shown as-is in chat
     * and in the GUI, so it is written to be read by the person who caused it.
     */
    class ProfileException(message: String) : Exception(message)

    /**
     * One profile, as far as the list needs to know.
     *
     * [error] non-null means the file is in the folder but could not be read.
     * Such files are *listed*, not hidden - a profile a friend sent that turns
     * out to be broken has to be visible to be explicable, and a folder that
     * silently ignores files is the worst possible place to debug that.
     */
    data class Profile(
        val name: String,
        val file: File,
        val author: String?,
        val clientVersion: String?,
        val savedAt: String?,
        val moduleCount: Int,
        val enabledModules: List<String>,
        val sizeBytes: Long,
        val error: String? = null,
    ) {
        val readable get() = error == null
    }

    /**
     * Turns a user-supplied name into the file it names, refusing anything that
     * is not purely a name.
     *
     * A profile name reaches this from chat and from an HTTP request on
     * localhost, so it is untrusted in the ordinary way: it must not be able to
     * address a file outside the folder, and it must not be able to address a
     * file that is not a profile. Rejecting is right rather than normalising -
     * there is no legitimate name this refuses, and silently rewriting one
     * would save a profile under a name the user did not choose.
     */
    fun fileOf(name: String): File {
        val trimmed = name.trim()

        rejection(trimmed)?.let { throw ProfileException(it) }

        val file = File(folder, "$trimmed.$EXTENSION")

        // The backstop: anything that did not stay put inside the folder under
        // exactly the name asked for is refused, whatever route it took to get out.
        if (file.parentFile != folder || file.name != "$trimmed.$EXTENSION") {
            throw ProfileException("'$trimmed' cannot be a file name.")
        }

        return file
    }

    /**
     * Why a name is refused, or null when it is fine.
     *
     * A table rather than a run of guards so the reasons stay together and
     * each one is the sentence the user is shown.
     */
    private fun rejection(trimmed: String): String? = when {
        trimmed.isEmpty() -> "A profile needs a name."

        trimmed.length > MAX_NAME_LENGTH ->
            "That name is too long (max $MAX_NAME_LENGTH characters)."

        trimmed.indexOfAny(SharedConstants.ILLEGAL_FILE_CHARACTERS) != -1 ->
            "'$trimmed' cannot be a file name."

        /*
         * A name of nothing but dots is legal on both filesystems and useless
         * on one: ".." becomes "...json", which Windows and every `ls` treat
         * as hidden, so the profile saves and then cannot be found in the
         * folder the GUI tells you to look in. Checked in a running client -
         * it round-tripped fine over the API and was invisible on disk.
         */
        trimmed.all { it == '.' } -> "A profile name needs more than dots."

        else -> null
    }

    private fun nameOf(file: File) = file.name.removeSuffix(".$EXTENSION")

    /**
     * Every profile in the folder, newest first.
     *
     * Sorted by modification time rather than name because the one you want is
     * almost always the one you last touched.
     */
    fun list(): List<Profile> =
        folder.listFiles { file -> file.isFile && file.extension.equals(EXTENSION, true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map(::read)
            ?: emptyList()

    fun exists(name: String) = fileOf(name).isFile

    /**
     * Reads a profile's header without applying anything.
     *
     * The module tree is parsed too - counting what a profile turns on is the
     * one thing that makes two profiles distinguishable at a glance, and it is
     * cheap next to the file read that already happened.
     */
    fun read(file: File): Profile {
        val name = nameOf(file)

        return runCatching {
            val root = file.bufferedReader().use { reader ->
                fileGson.newJsonReader(reader).parseTree().asJsonObject
            }

            val modules = modulesTreeOf(root)
            val entries = modules?.getAsJsonArray("value") ?: throw ProfileException("no modules in the file")

            val enabled = entries.mapNotNull { element ->
                val module = element.asJsonObject
                val on = module.getAsJsonArray("value")
                    ?.firstOrNull { it.asJsonObject.get("name")?.asString == "Enabled" }
                    ?.asJsonObject?.get("value")?.asBoolean == true

                if (on) module.get("name").asString else null
            }

            Profile(
                name = name,
                file = file,
                author = root.stringOrNull("author"),
                clientVersion = root.stringOrNull("clientVersion"),
                savedAt = root.stringOrNull("savedAt"),
                moduleCount = entries.size(),
                enabledModules = enabled,
                sizeBytes = file.length(),
            )
        }.getOrElse { error ->
            logger.warn("Could not read profile '$name'", error)

            Profile(
                name = name,
                file = file,
                author = null,
                clientVersion = null,
                savedAt = null,
                moduleCount = 0,
                enabledModules = emptyList(),
                sizeBytes = file.length(),
                error = error.message ?: "not a readable profile",
            )
        }
    }

    /**
     * Writes the current setup out under [name], replacing any profile already
     * saved under it.
     *
     * Overwriting without asking is the caller's decision to have made: the
     * command asks, and the GUI asks. Refusing here would mean "save" could not
     * be used to update a profile you are working on, which is most of what
     * saving is for.
     */
    fun save(name: String): Profile {
        val file = fileOf(name)

        val root = JsonObject().apply {
            addProperty("format", FORMAT)
            addProperty("formatVersion", FORMAT_VERSION)
            addProperty("profile", name)
            addProperty("author", mc.user.name)
            addProperty("clientVersion", LiquidBounce.clientVersion)
            addProperty("clientCommit", LiquidBounce.clientCommit)
            addProperty("savedAt", LocalDateTime.now().format(TIMESTAMP))
            add("modules", ConfigSystem.serializeValueGroup(ModuleManager.modulesConfig))
        }

        // Written whole, then moved into place, for the same reason ConfigSystem
        // does it: a profile half-written by a crash is a file that looks
        // installed and loads as garbage.
        val temporary = File(folder, "${file.name}.tmp")
        temporary.bufferedWriter().use { writer ->
            fileGson.newJsonWriter(writer).use { fileGson.toJson(root, it) }
        }

        if (file.exists() && !file.delete()) {
            temporary.delete()
            throw ProfileException("Could not replace ${file.name} - is it open somewhere?")
        }

        if (!temporary.renameTo(file)) {
            temporary.delete()
            throw ProfileException("Could not write ${file.name}.")
        }

        rememberActive(name)
        logger.info("Saved profile '$name'")
        return read(file)
    }

    /**
     * Applies a profile to the running client.
     *
     * Three things have to happen after the tree is deserialized, and skipping
     * any of them leaves the client showing something other than what it is
     * running:
     *
     * * `withLoading` suppresses the enable/disable notification per module -
     *   without it, loading a profile fires one toast per module and buries the
     *   screen - and syncs the ClickGUI on the way out.
     * * The HUD is told its components moved, or the elements stay where the
     *   old profile put them until the next reload.
     * * The tree is written back to `modules.json` immediately, so a crash
     *   before the next clean shutdown does not silently discard the load.
     */
    fun load(name: String): Profile {
        val file = fileOf(name)
        val modules = modulesTreeIn(file, name)

        AutoConfig.withLoading {
            ConfigSystem.deserializeValueGroup(ModuleManager.modulesConfig, modules)
        }

        HudComponentManager.updateComponents()
        ConfigSystem.store(ModuleManager.modulesConfig)

        rememberActive(name)
        logger.info("Loaded profile '$name'")
        return read(file)
    }

    fun delete(name: String) {
        val file = fileOf(name)

        if (!file.isFile) {
            throw ProfileException("There is no profile called '$name'.")
        }

        if (!file.delete()) {
            throw ProfileException("Could not delete ${file.name}.")
        }

        if (active == name) {
            rememberActive("")
        }

        logger.info("Deleted profile '$name'")
    }

    /**
     * Records which profile is current, and writes it out now.
     *
     * [ConfigSystem] would otherwise only save this at a clean shutdown, which
     * is the one moment you cannot rely on: a crash would leave the settings
     * loaded and the label saying you were on something else. Checked in a
     * running client - `profiles.json` still read `Active: ""` several loads
     * in until this was added.
     */
    private fun rememberActive(name: String) {
        active = name
        ConfigSystem.store(this)
    }
    /**
     * Reads a file and hands back the module tree in it, or explains why it
     * cannot - missing, unparseable, or parseable but not a profile.
     *
     * Split out of [load] so each of those three answers is a sentence a
     * player can act on. "Could not load" for all three would be true and
     * useless: a file that never arrived and a file that arrived corrupt need
     * different things done about them.
     */
    private fun modulesTreeIn(file: File, name: String): JsonObject {
        // The reason narrows as each stage succeeds, and is only raised if the
        // stage after it does not - so one throw still carries three answers.
        var reason = "There is no profile called '$name'."

        if (file.isFile) {
            reason = "'$name' is not readable JSON."

            val root = runCatching {
                file.bufferedReader().use { reader ->
                    fileGson.newJsonReader(reader).parseTree().asJsonObject
                }
            }.getOrNull()

            if (root != null) {
                reason = "'$name' is not a Tsunami profile."
                modulesTreeOf(root)?.let { return it }
            }
        }

        throw ProfileException(reason)
    }
    /**
     * Finds the module tree in a file, whatever shape it arrived in.
     *
     * Three are accepted, and the reason is that people already have files:
     *
     * * a Tsunami profile, `{ "format": "tsunami-profile", "modules": { … } }`
     * * an auto config, `{ "name": "autoconfig", "modules": { … } }` - the shape
     *   `.localconfig save` writes, and the shape the old `.config export` wrote
     *   into this very folder before it was retired, so both still load
     * * a bare module tree, `{ "name": "modules", "value": [ … ] }` - which is
     *   `modules.json` itself, so a copy of somebody's config folder works
     *
     * Anything else returns null and is reported as not a profile.
     */
    private fun modulesTreeOf(root: JsonObject): JsonObject? {
        root.getAsJsonObject("modules")?.let { return it }

        if (root.stringOrNull("name") == ModuleManager.modulesConfig.name) {
            return root
        }

        return null
    }

    private fun JsonObject.stringOrNull(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString
}
