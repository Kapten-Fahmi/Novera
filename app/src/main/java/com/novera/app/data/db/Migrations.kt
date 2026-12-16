package com.novera.app.data.db

import androidx.room.migration.Migration

/**
 * Kebijakan migrasi Novera:
 * - Setiap perubahan schema WAJIB menaikkan version dan menambah Migration eksplisit + tes.
 * - DILARANG memakai fallbackToDestructiveMigration/OnDowngrade. Data naskah tidak boleh hilang.
 * - v1 adalah baseline awal, sehingga belum ada migrasi.
 */
object Migrations {
    val ALL: Array<Migration> = emptyArray()
}
