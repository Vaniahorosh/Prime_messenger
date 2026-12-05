package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun buildMetadataMirrorsIncludesPrimaryAndFallbackProxies() {
        val mirrors = UpdateChecker.buildMetadataMirrors()
        assertTrue(mirrors.size >= 4)
        assertEquals("https://api.github.com/repos/Vaniahorosh/Prime_messenger/releases/latest", mirrors[0].url)
        assertTrue(mirrors.any { it.url.contains("gh-proxy.org") })
        assertTrue(mirrors.any { it.url.contains("ghfast.top") })
        assertTrue(mirrors.any { it.url.contains("releases?per_page=5") })
        assertEquals(mirrors.map { it.url }.distinct().size, mirrors.size)
    }

    @Test
    fun buildApkMirrorsBuildsDeduplicatedFallbackChainForGitHubAssets() {
        val primary = "https://github.com/Vaniahorosh/Prime_messenger/releases/download/v0.66/Prime-v0.66.apk"
        val mirrors = UpdateChecker.buildApkMirrors(primary)

        assertTrue(mirrors.size >= 4)
        assertEquals(primary, mirrors[0].url)
        assertTrue(mirrors.any { it.url == "https://gh-proxy.org/$primary" })
        assertTrue(mirrors.any { it.url == "https://ghfast.top/$primary" })
        assertTrue(mirrors.any { it.url == "https://ghproxy.net/$primary" })
        assertTrue(mirrors.any { it.url == "https://bgithub.xyz/Vaniahorosh/Prime_messenger/releases/download/v0.66/Prime-v0.66.apk" })
        assertEquals(mirrors.map { it.url }.distinct().size, mirrors.size)

        assertTrue(UpdateChecker.buildApkMirrors(null).isEmpty())
        assertTrue(UpdateChecker.buildApkMirrors("   ").isEmpty())
    }

    @Test
    fun parseReleaseJsonHandlesSingleReleaseAndArrayWithDeskAndDraftSkipped() {
        val singleJson = """
            {
              "tag_name": "v0.66",
              "html_url": "https://github.com/Vaniahorosh/Prime_messenger/releases/tag/v0.66",
              "body": "Улучшена стабильность",
              "draft": false,
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://github.com/example/notes.txt"
                },
                {
                  "name": "Prime-release.apk",
                  "browser_download_url": "https://github.com/Vaniahorosh/Prime_messenger/releases/download/v0.66/Prime-release.apk"
                }
              ]
            }
        """.trimIndent()

        val single = UpdateChecker.parseReleaseJson(singleJson, "fallback")
        assertNotNull(single)
        assertEquals("0.66", single!!.version)
        assertEquals("Улучшена стабильность", single.notes)
        assertEquals(
            "https://github.com/Vaniahorosh/Prime_messenger/releases/download/v0.66/Prime-release.apk",
            single.apkDownloadUrl
        )

        val listJson = """
            [
              {
                "tag_name": "v0.68-Desk",
                "draft": false,
                "assets": [{"name": "PrimeDesk.exe", "browser_download_url": "https://github.com/desk.exe"}]
              },
              {
                "tag_name": "v0.69",
                "draft": true,
                "assets": [{"name": "Prime.apk", "browser_download_url": "https://github.com/draft.apk"}]
              },
              {
                "tag_name": "V0.67",
                "draft": false,
                "body": null,
                "html_url": "",
                "assets": [{"name": "Prime-0.67.apk", "browser_download_url": "https://github.com/v0.67.apk"}]
              }
            ]
        """.trimIndent()

        val listParsed = UpdateChecker.parseReleaseJson(listJson, "Исправления")
        assertNotNull(listParsed)
        assertEquals("0.67", listParsed!!.version)
        assertEquals("Исправления", listParsed.notes)
        assertEquals("https://github.com/v0.67.apk", listParsed.apkDownloadUrl)

        assertNull(UpdateChecker.parseReleaseJson("<html>502 Bad Gateway</html>"))
    }

    @Test
    fun isValidApkHeaderValidatesZipMagicBytes() {
        val validZip = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        val htmlPage = "<!DOCTYPE html><html>".toByteArray()

        assertTrue(UpdateChecker.isValidApkHeader(validZip, validZip.size))
        assertFalse(UpdateChecker.isValidApkHeader(htmlPage, htmlPage.size))
        assertFalse(UpdateChecker.isValidApkHeader(byteArrayOf(0x50), 1))
    }

    @Test
    fun parseVersionInfoDetectsPatchVersionsAndNormalizesSegments() {
        val base = UpdateChecker.parseVersionInfo("0.65")
        assertEquals(listOf(0, 65), base.segments)
        assertFalse(base.isPatch)
        assertNull(base.patchNumber)

        val patchParen = UpdateChecker.parseVersionInfo("0.65 (Patch 1)")
        assertEquals(listOf(0, 65, 1), patchParen.segments)
        assertTrue(patchParen.isPatch)
        assertEquals(1, patchParen.patchNumber)

        val patchDash = UpdateChecker.parseVersionInfo("v0.65-patch2")
        assertEquals(listOf(0, 65, 2), patchDash.segments)
        assertTrue(patchDash.isPatch)
        assertEquals(2, patchDash.patchNumber)

        val dottedPatch = UpdateChecker.parseVersionInfo("0.65.1-patch")
        assertEquals(listOf(0, 65, 1), dottedPatch.segments)
        assertTrue(dottedPatch.isPatch)
        assertEquals(1, dottedPatch.patchNumber)
    }

    @Test
    fun isNewerVersionComparesSemanticVersions() {
        assertTrue(UpdateChecker.isNewerVersion("0.65", "0.66"))
        assertTrue(UpdateChecker.isNewerVersion("0.65", "1.0"))
        assertTrue(UpdateChecker.isNewerVersion("0.65", "0.65.1"))
        assertTrue(UpdateChecker.isNewerVersion("0.65", "0.65 (Patch 1)"))
        assertFalse(UpdateChecker.isNewerVersion("0.65 (Patch 1)", "0.65"))
        assertFalse(UpdateChecker.isNewerVersion("0.65 (Patch 1)", "0.65.1"))
        assertFalse(UpdateChecker.isNewerVersion("0.65 (Patch 1)", "0.65 (Patch 1)"))
        assertFalse(UpdateChecker.isNewerVersion("0.65 (Patch 1)", "0.65.1-patch"))
        assertTrue(UpdateChecker.isNewerVersion("0.65 (Patch 1)", "0.65 (Patch 2)"))
        assertTrue(UpdateChecker.isNewerVersion("0.65 (Patch 1)", "0.65.2"))
        assertTrue(UpdateChecker.isNewerVersion("0.65 (Patch 2)", "0.65 (Patch 10)"))
        assertTrue(UpdateChecker.isNewerVersion("0.65 (Patch 1)", "0.66"))
        assertFalse(UpdateChecker.isNewerVersion("0.66", "0.66"))
        assertFalse(UpdateChecker.isNewerVersion("0.67", "0.66"))
    }

    @Test
    fun shouldPublishAvailableUpdateRespectsActiveStatesAndSuppressions() {
        val idle = UpdateChecker.UpdateSessionState(phase = UpdateChecker.UpdatePhase.IDLE)
        assertTrue(UpdateChecker.shouldPublishAvailableUpdate(idle, "0.70"))
        assertFalse(UpdateChecker.shouldPublishAvailableUpdate(idle, "0.70", ignoredVersion = "0.70"))
        assertFalse(UpdateChecker.shouldPublishAvailableUpdate(idle, "0.70", dismissedVersion = "0.70"))
        assertTrue(UpdateChecker.shouldPublishAvailableUpdate(idle, "0.70", ignoredVersion = "0.70", dismissedVersion = "0.70", manualCheck = true))

        val downloading = UpdateChecker.UpdateSessionState(
            phase = UpdateChecker.UpdatePhase.DOWNLOADING,
            version = "0.70"
        )
        assertFalse(UpdateChecker.shouldPublishAvailableUpdate(downloading, "0.71", manualCheck = true))

        val ready = UpdateChecker.UpdateSessionState(
            phase = UpdateChecker.UpdatePhase.READY_TO_INSTALL,
            version = "0.70"
        )
        assertFalse(UpdateChecker.shouldPublishAvailableUpdate(ready, "0.71"))

        val failedOlder = UpdateChecker.UpdateSessionState(
            phase = UpdateChecker.UpdatePhase.FAILED,
            version = "0.69"
        )
        assertFalse(UpdateChecker.shouldPublishAvailableUpdate(failedOlder, "0.69"))
        assertTrue(UpdateChecker.shouldPublishAvailableUpdate(failedOlder, "0.70"))
    }
}
