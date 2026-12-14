package cz.parma.fit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UpdateVerificationTest {
    private val current = UpdateIdentity("cz.parma.fit.preview", 5, "0.5-preview", setOf("A"))
    private val candidate = current.copy(versionCode = 6, versionName = "0.6.0-preview")
    private val tag = "preview-v0.6.0"

    @Test fun matchingPreviewAndStablePass() {
        verifyUpdate(current, candidate, tag)
        val stable = current.copy(packageName = "cz.parma.fit", versionName = "0.5")
        verifyUpdate(stable, stable.copy(versionCode = 6, versionName = "0.6.0"), "stable-v0.6.0")
    }

    @Test fun debugToReleaseOrUnverifiableSignatureIsBlocked() {
        for (different in listOf(setOf("B"), setOf("A","B"), emptySet())) {
            assertThrows(IllegalArgumentException::class.java) {
                verifyUpdate(current, candidate.copy(signers = different), tag)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            verifyUpdate(current.copy(signers = emptySet()), candidate.copy(signers = emptySet()), tag)
        }
    }

    @Test fun allSignersMustMatchRegardlessOfOrder() {
        val installed = current.copy(signers = setOf("A","B"))
        verifyUpdate(installed, candidate.copy(signers = setOf("B","A")), tag)
        assertThrows(IllegalArgumentException::class.java) { verifyUpdate(installed, candidate, tag) }
    }

    @Test fun wrongChannelPackageOrVersionCannotInstall() {
        for (wrong in listOf(
            candidate.copy(packageName = "cz.parma.fit"), candidate.copy(versionCode = 5),
            candidate.copy(versionCode = 4), candidate.copy(versionName = "0.6.0"),
            candidate.copy(versionName = null), candidate.copy(versionName = "0.7.0-preview")
        )) {
            assertThrows(IllegalArgumentException::class.java) { verifyUpdate(current, wrong, tag) }
        }
        assertThrows(IllegalArgumentException::class.java) { verifyUpdate(current, candidate, "stable-v0.6.0") }
    }

    @Test fun acceptsOnlySingleDigestForSelectedApk() {
        val hash = "aB".repeat(32)
        val name = "Parmic-Preview.apk"
        assertEquals(hash.lowercase(), releaseChecksum("$hash  $name\n", name))
        for (bad in listOf("", hash, "$hash  Parmic.apk", "$hash  $name\n$hash  $name",
            "${"x".repeat(64)}  $name", "${hash.drop(1)}  $name")) {
            assertThrows(IllegalArgumentException::class.java) { releaseChecksum(bad, name) }
        }
    }
}
