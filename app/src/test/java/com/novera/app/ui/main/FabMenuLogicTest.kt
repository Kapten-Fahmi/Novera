package com.novera.app.ui.main

import com.novera.app.ui.main.FabMenuLogic.Item
import com.novera.app.ui.main.FabMenuLogic.VolumeTarget
import org.junit.Assert.assertEquals
import org.junit.Test

/** Logika murni menu FAB: item yang tampil dan target "Buat Volume" (tanpa ID Series yang ditanam di kode). */
class FabMenuLogicTest {

    @Test
    fun items_alwaysSeriesAndNote_volumeOnlyWhenSeriesExist() {
        assertEquals(listOf(Item.CREATE_SERIES, Item.CREATE_NOTE), FabMenuLogic.items(0))
        assertEquals(listOf(Item.CREATE_SERIES, Item.CREATE_NOTE, Item.CREATE_VOLUME), FabMenuLogic.items(1))
        assertEquals(listOf(Item.CREATE_SERIES, Item.CREATE_NOTE, Item.CREATE_VOLUME), FabMenuLogic.items(5))
    }

    @Test
    fun volumeTarget_none_direct_choose() {
        assertEquals(VolumeTarget.None, FabMenuLogic.volumeTarget(emptyList()))
        assertEquals(VolumeTarget.Direct("s9"), FabMenuLogic.volumeTarget(listOf("s9")))
        assertEquals(VolumeTarget.Choose(listOf("a", "b")), FabMenuLogic.volumeTarget(listOf("a", "b")))
    }

    @Test
    fun volumeTarget_carriesTheRealSeriesId() {
        val target = FabMenuLogic.volumeTarget(listOf("xyz")) as VolumeTarget.Direct
        assertEquals("xyz", target.seriesId)
    }
}
