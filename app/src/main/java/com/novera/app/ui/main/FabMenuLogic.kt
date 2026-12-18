package com.novera.app.ui.main

/**
 * Logika murni menu FAB (tanpa Android) agar dapat diuji unit.
 * "Buat Volume" hanya muncul bila ada minimal satu Series, dan SELALU membawa ID Series nyata
 * (bukan nilai tetap): satu Series -> langsung; beberapa Series -> pengguna memilih Series dulu.
 */
object FabMenuLogic {

    enum class Item { CREATE_SERIES, CREATE_NOTE, CREATE_VOLUME }

    sealed class VolumeTarget {
        object None : VolumeTarget()
        data class Direct(val seriesId: String) : VolumeTarget()
        data class Choose(val seriesIds: List<String>) : VolumeTarget()
    }

    /** Buat Series dan Buat Catatan selalu ada; Buat Volume hanya bila ada minimal satu Series. */
    fun items(seriesCount: Int): List<Item> {
        val out = mutableListOf(Item.CREATE_SERIES, Item.CREATE_NOTE)
        if (seriesCount > 0) out.add(Item.CREATE_VOLUME)
        return out
    }

    /** 0 Series -> None; tepat 1 -> langsung ke Series itu; lebih dari 1 -> pengguna memilih Series dulu. */
    fun volumeTarget(seriesIds: List<String>): VolumeTarget = when (seriesIds.size) {
        0 -> VolumeTarget.None
        1 -> VolumeTarget.Direct(seriesIds[0])
        else -> VolumeTarget.Choose(seriesIds)
    }
}
