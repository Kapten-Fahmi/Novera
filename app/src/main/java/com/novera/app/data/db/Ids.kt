package com.novera.app.data.db

import java.util.UUID

/** Kebijakan ID produksi: UUID stabil, tidak pernah berbasis jumlah baris. */
object Ids {
    fun newId(): String = UUID.randomUUID().toString()
}

/** Nilai awal yang disengaja agar M2 (auth) tidak memerlukan migrasi ulang. */
object NovelDefaults {
    const val LOCAL_OWNER_ID = "local"
}
