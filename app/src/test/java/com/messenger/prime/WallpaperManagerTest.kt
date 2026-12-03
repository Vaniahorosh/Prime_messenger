package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WallpaperManagerTest {

    @Test
    fun testGetDefaultWallpaper() {
        val defaultWp = WallpaperManager.getDefaultWallpaper()
        assertNotNull(defaultWp)
        assertEquals("default", defaultWp.id)
        assertEquals("DEFAULT", defaultWp.type)
        assertEquals("Стандартные", defaultWp.name)
        assertNull(defaultWp.imagePath)
    }

    @Test
    fun testChatWallpaperDataClass() {
        val wp = ChatWallpaper(
            id = "wp_1",
            name = "Custom Wallpaper",
            type = "IMAGE",
            imagePath = "/path/to/img.png",
            scale = 1.2f,
            dimOpacity = 0.3f
        )

        assertEquals("wp_1", wp.id)
        assertEquals("Custom Wallpaper", wp.name)
        assertEquals("IMAGE", wp.type)
        assertEquals("/path/to/img.png", wp.imagePath)
        assertEquals(1.2f, wp.scale)
        assertEquals(0.3f, wp.dimOpacity)
        assertEquals(0.65f, wp.patternOpacity)
    }

    @Test
    fun testClampPhotoOffsetKeepsImageCoveringBounds() {
        val (dxAt1x, dyAt1x) = MaterialShapesWallpaperView.clampPhotoOffset(
            viewW = 1000f,
            viewH = 2000f,
            bmpW = 1000f,
            bmpH = 2000f,
            rotationDeg = 0f,
            userScale = 1.0f,
            dx = 300f,
            dy = -400f
        )
        assertEquals(0f, dxAt1x, 0.01f)
        assertEquals(0f, dyAt1x, 0.01f)

        val (dxAt2x, dyAt2x) = MaterialShapesWallpaperView.clampPhotoOffset(
            viewW = 1000f,
            viewH = 2000f,
            bmpW = 1000f,
            bmpH = 2000f,
            rotationDeg = 0f,
            userScale = 2.0f,
            dx = 800f,
            dy = -1500f
        )
        assertEquals(500f, dxAt2x, 0.01f)
        assertEquals(-1000f, dyAt2x, 0.01f)
    }
}
