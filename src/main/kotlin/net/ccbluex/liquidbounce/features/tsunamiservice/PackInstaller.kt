/*
 * This file is part of LiquidBounce (https://github.com/CCBlueX/LiquidBounce)
 *
 * Copyright (c) 2015 - 2026 CCBlueX
 *
 * LiquidBounce is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LiquidBounce is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LiquidBounce. If not, see <https://www.gnu.org/licenses/>.
 */
package net.ccbluex.liquidbounce.features.tsunamiservice

import net.ccbluex.liquidbounce.utils.client.logger
import net.ccbluex.liquidbounce.utils.client.mc
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Downloads a pack, checks it, and puts it where Minecraft looks.
 *
 * ## Why this does not go through `ModSource::Url`
 *
 * The launcher already has a download-verify-or-fail path for mods, and the
 * assessment doc suggested reusing it. Checked, and the *pattern* is right while
 * the *path* is wrong: that verification lives in `prelauncher.rs`, inside the
 * mod install pipeline. Routing packs through it would list them as mods in the
 * launcher's "Recommended mods" UI and make installing one part of the launch
 * sequence - and the scoping doc's firmest line is that the launch path gains no
 * dependency on this service.
 *
 * So the shape is copied and the code is not: download, hash, compare, refuse on
 * mismatch, only then write. One difference is deliberate - the launcher checks
 * sha1 because that is what Maven and the build catalogue publish, and this
 * checks **sha256**, because the service is ours and there is no reason to
 * publish a weaker digest for new content.
 */
object PackInstaller {

    class VerificationException(message: String, cause: Throwable? = null) :
        Exception(message, cause)

    /** `<gameDir>/resourcepacks`, the vanilla location. */
    val resourcePackDir: File
        get() = File(mc.gameDirectory, "resourcepacks").apply { mkdirs() }

    fun installedFile(slug: String, version: String) =
        File(resourcePackDir, "tsunami-$slug-$version.zip")

    fun isInstalled(slug: String, version: String) = installedFile(slug, version).isFile

    /**
     * Downloads, verifies and installs one pack version.
     *
     * Order matters: nothing is written to `resourcepacks/` until the digest has
     * matched and the archive has been opened. A pack that fails either check
     * leaves no file behind, so a failed install cannot be mistaken for a
     * successful one at a glance.
     */
    fun install(pack: TsunamiService.PackView, version: TsunamiService.PackVersionView): File {
        val bytes = TsunamiService.download(version.download)
        verify(pack, version, bytes)
        return writeVerified(pack, version, bytes)
    }

    /** Everything that must hold before a byte is written to resourcepacks/. */
    private fun verify(
        pack: TsunamiService.PackView,
        version: TsunamiService.PackVersionView,
        bytes: ByteArray,
    ) {
        val actual = sha256(bytes)
        if (!actual.equals(version.sha256, ignoreCase = true)) {
            throw VerificationException(
                "digest mismatch for ${pack.slug} ${version.version}: " +
                    "expected ${version.sha256.take(12)}…, got ${actual.take(12)}… - not installed"
            )
        }
        if (bytes.size.toLong() != version.sizeBytes) {
            throw VerificationException(
                "size mismatch for ${pack.slug}: expected ${version.sizeBytes}, got ${bytes.size}"
            )
        }
    }

    /**
     * Writes to a temporary file, checks it really is a resource pack, and only
     * then moves it into place - so a torn or bogus download never appears in
     * resourcepacks/ where a failed install could be mistaken for a good one.
     */
    private fun writeVerified(
        pack: TsunamiService.PackView,
        version: TsunamiService.PackVersionView,
        bytes: ByteArray,
    ): File {
        val target = installedFile(pack.slug, version.version)
        val temp = File(target.parentFile, target.name + ".part")
        temp.writeBytes(bytes)

        try {
            ZipFile(temp).use { zip ->
                zip.getEntry("pack.mcmeta") ?: error("no pack.mcmeta")
            }
        } catch (e: Exception) {
            temp.delete()
            throw VerificationException("not a usable resource pack: ${e.message}", e)
        }

        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            throw VerificationException("could not move the pack into resourcepacks/")
        }

        logger.info("[TsunamiService] installed ${target.name} (${bytes.size} bytes, sha256 ok)")
        return target
    }

    fun uninstall(slug: String, version: String): Boolean =
        installedFile(slug, version).let { it.isFile && it.delete() }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
