package com.novera.app.util

/**
 * Selisih antrean UI ↔ playlist `ExoPlayer` — murni, tanpa Android.
 *
 * Bug yang diperbaiki: saat antrean diubah dari UI (tambah lagu, putar berikutnya, hapus,
 * pindah) sementara musik berjalan, playlist di `NoveraMediaService` masih berisi antrean
 * lama. Akibatnya `mediaId` lagu aktif tidak cocok lagi dan sinkronisasi notifikasi ↔ UI
 * memilih indeks yang salah.
 *
 * Solusinya: setiap perubahan antrean dikirim ke sesi sebagai operasi SESEMPIT mungkin
 * ([Op]) — bukan `setMediaItems` ulang. Lagu yang sedang diputar tidak pernah disentuh
 * (tidak dihapus, tidak dipindah), jadi `ExoPlayer` terus memutar tanpa jeda.
 *
 * Kunci pencocokan = `mediaId` stabil trek ([MusicMediaItems]); id trek unik dalam antrean.
 */
object QueueDiff {

    /** Satu perubahan playlist. Semua indeks mengacu pada playlist SEBELUM operasi ini. */
    sealed interface Op {
        /** Hapus item pada [index]. */
        data class Remove(val index: Int) : Op

        /** Sisipkan item baru pada [index] (isinya `desired[index]`). */
        data class Insert(val index: Int) : Op

        /** Pindahkan item dari [from] ke [to]. */
        data class Move(val from: Int, val to: Int) : Op
    }

    /**
     * Rencana operasi minimum dari [currentIds] ke [desiredIds].
     *
     * Urutan: buang item yang tidak diinginkan (dari belakang), lalu rapikan posisi tiap
     * item yang diinginkan dengan `Move` bila sudah ada, atau `Insert` bila belum.
     * Antrean sama → daftar kosong (tidak ada perintah ke sesi).
     */
    fun plan(currentIds: List<String>, desiredIds: List<String>): List<Op> {
        val ops = mutableListOf<Op>()
        if (currentIds == desiredIds) return ops
        val work = currentIds.toMutableList()
        val wanted = desiredIds.toHashSet()

        for (i in work.indices.reversed()) {
            if (work[i] !in wanted) {
                ops += Op.Remove(i)
                work.removeAt(i)
            }
        }

        desiredIds.forEachIndexed { pos, id ->
            if (work.getOrNull(pos) == id) return@forEachIndexed
            val at = work.indexOf(id)
            if (at >= 0) {
                ops += Op.Move(at, pos)
                val item = work.removeAt(at)
                work.add(pos, item)
            } else {
                ops += Op.Insert(pos)
                work.add(pos, id)
            }
        }
        return ops
    }

    /** Terapkan [ops] ke [currentIds] (Insert memakai isi [desiredIds]). Untuk tes. */
    fun apply(currentIds: List<String>, desiredIds: List<String>, ops: List<Op>): List<String> {
        val work = currentIds.toMutableList()
        ops.forEach { op ->
            when (op) {
                is Op.Remove -> if (op.index in work.indices) work.removeAt(op.index)
                is Op.Insert -> if (op.index in 0..work.size) work.add(op.index, desiredIds[op.index])
                is Op.Move -> if (op.from in work.indices && op.to in 0..work.size) {
                    val item = work.removeAt(op.from)
                    work.add(op.to.coerceAtMost(work.size), item)
                }
            }
        }
        return work
    }

    /**
     * True bila lagu aktif tetap ada di antrean baru — `ExoPlayer` tidak kehilangan item
     * yang sedang diputar (pindah posisi tetap lagu yang sama, jadi pemutaran berlanjut).
     */
    fun keepsActive(desiredIds: List<String>, activeId: String?): Boolean {
        val id = activeId?.trim().orEmpty()
        return id.isEmpty() || desiredIds.contains(id)
    }
}
