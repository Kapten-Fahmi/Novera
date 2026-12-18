package com.novera.app.util

/**
 * Subclass FileProvider untuk pembaruan otomatis (v0.9.9). Manifest wajib merujuk class
 * yang ada di proyek (dijaga tools/static_audit.py), jadi provider tidak ditulis langsung
 * sebagai androidx.core.content.FileProvider.
 * Authority: com.novera.app.fileprovider — path APK di @xml/file_paths (filesDir/updates).
 */
class NoveraFileProvider : androidx.core.content.FileProvider()
