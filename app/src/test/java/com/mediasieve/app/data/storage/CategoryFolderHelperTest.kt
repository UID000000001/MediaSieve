package com.mediasieve.app.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryFolderHelperTest {

    @Test
    fun infersIconsColorsAndPrivacyFromExistingFolderNames() {
        val wall = CategoryFolderHelper.buildCategoryFromExistingFolder("/storage/emulated/0/Pictures/我的壁纸库", 0)
        assertEquals("我的壁纸库", wall.name)
        assertEquals("wallpaper", wall.iconKey)
        assertFalse(wall.isPrivate)

        val meme = CategoryFolderHelper.buildCategoryFromExistingFolder("/storage/emulated/0/Pictures/斗图表情包", 1)
        assertEquals("emoji", meme.iconKey)
        assertTrue(meme.createNoMedia)

        val anime = CategoryFolderHelper.buildCategoryFromExistingFolder("/storage/emulated/0/Download/Pixiv插画", 2)
        assertEquals("palette", anime.iconKey)

        val priv = CategoryFolderHelper.buildCategoryFromExistingFolder("/storage/emulated/0/Pictures/私密收藏", 3)
        assertEquals("lock", priv.iconKey)
        assertTrue(priv.isPrivate)
        assertTrue(priv.createNoMedia)
        assertEquals("系统归档", priv.disguisedName)
    }

    @Test
    fun detectsLegacyAndDefaultPresetPathsAccurately() {
        assertTrue(CategoryFolderHelper.isLegacyOrDefaultPresetPath("/storage/emulated/0/Pictures/MediaSieve/照片"))
        assertTrue(CategoryFolderHelper.isLegacyOrDefaultPresetPath("/storage/emulated/0/Movies/Rayline/动漫"))
        assertFalse(CategoryFolderHelper.isLegacyOrDefaultPresetPath("/storage/emulated/0/DCIM/Camera"))
        assertFalse(CategoryFolderHelper.isLegacyOrDefaultPresetPath("/storage/emulated/0/Pictures/WeiXin"))
    }
}
