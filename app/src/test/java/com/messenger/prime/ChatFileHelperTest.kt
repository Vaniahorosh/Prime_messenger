package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatFileHelperTest {

    @Test
    fun extractExtension_handlesNamesPathsAndUrls() {
        assertEquals("apk", ChatFileHelper.extractExtension("prime_release_v1.apk"))
        assertEquals("zip", ChatFileHelper.extractExtension(null, "/storage/emulated/0/backup.ZIP"))
        assertEquals("pdf", ChatFileHelper.extractExtension(null, "https://example.com/docs/manual.pdf?download=1#page=2"))
        assertEquals("", ChatFileHelper.extractExtension("README"))
        assertEquals("", ChatFileHelper.extractExtension(".hidden"))
    }

    @Test
    fun describeFile_assignsProperRolesWithoutPluginHijack() {
        val apk = ChatFileHelper.describeFile("PrimeMessenger-arm64.apk")
        assertEquals(ChatFileHelper.FileCategory.APK, apk.category)
        assertEquals("APK", apk.extensionBadge)
        assertEquals("Установить APK", apk.roleLabel)
        assertEquals("application/vnd.android.package-archive", apk.mimeType)
        assertTrue(ChatFileHelper.isApkFile("PrimeMessenger-arm64.apk"))

        val archive = ChatFileHelper.describeFile("assets.zip")
        assertEquals(ChatFileHelper.FileCategory.ARCHIVE, archive.category)
        assertEquals("ZIP", archive.extensionBadge)
        assertEquals("Архив", archive.roleLabel)

        val pdf = ChatFileHelper.describeFile("contract.pdf")
        assertEquals(ChatFileHelper.FileCategory.DOCUMENT, pdf.category)
        assertEquals("PDF", pdf.extensionBadge)
        assertEquals("Документ PDF", pdf.roleLabel)

        // Code/script files should be treated as regular data files in chat bubbles
        val json = ChatFileHelper.describeFile("config.json")
        assertEquals(ChatFileHelper.FileCategory.CODE, json.category)
        assertEquals("JSON", json.extensionBadge)
        assertEquals("Файл данных", json.roleLabel)

        val lua = ChatFileHelper.describeFile("script.lua")
        assertEquals(ChatFileHelper.FileCategory.CODE, lua.category)
        assertEquals("LUA", lua.extensionBadge)
        assertEquals("Файл данных", lua.roleLabel)
    }

    @Test
    fun isRemoteUrl_andResolveMimeType_workForCommonCases() {
        assertTrue(ChatFileHelper.isRemoteUrl("https://cdn.prime.app/build.apk"))
        assertTrue(ChatFileHelper.isRemoteUrl("http://files.example.org/archive.zip"))
        assertFalse(ChatFileHelper.isRemoteUrl("/data/user/0/com.messenger.prime/files/test.apk"))
        assertFalse(ChatFileHelper.isRemoteUrl("content://media/external/file/12"))

        assertEquals("application/vnd.android.package-archive", ChatFileHelper.resolveMimeType("app.apk"))
        assertEquals("application/zip", ChatFileHelper.resolveMimeType("bundle.zip"))
        assertEquals("application/pdf", ChatFileHelper.resolveMimeType("guide.pdf"))
        assertEquals("*/*", ChatFileHelper.resolveMimeType("unknown.primecustom"))
    }

    @Test
    fun formatFileSizeTabular_formatsZeroBytesKbMbGb() {
        assertEquals("0 Б", ChatFileHelper.formatFileSizeTabular(0L))
        assertEquals("512 Б", ChatFileHelper.formatFileSizeTabular(512L))
        assertTrue(ChatFileHelper.formatFileSizeTabular(2048L).contains("КБ"))
        assertTrue(ChatFileHelper.formatFileSizeTabular(5L * 1024L * 1024L).contains("МБ"))
    }
}
