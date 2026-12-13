package com.novera.app.ui.music

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.novera.app.R
import com.novera.app.data.MusicFlags
import com.novera.app.data.MusicMockData
import com.novera.app.util.MusicAccess
import com.novera.app.util.MusicLogic

/**
 * S. PERMISSION AND SCAN FLOW — keadaan lengkap: penjelasan, dijalankan (pindai),
 * ditolak, ditolak permanen, gagal pindai, kosong.
 *
 * r1.4: izin runtime Android yang SESUNGGUHNYA + pemindaian MediaStore nyata
 * (sebelumnya: simulasi demo tanpa akses file).
 */
class MusicPermissionActivity : AppCompatActivity() {

    private val RC_AUDIO = 4702

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_permission)
        // Selaraskan dengan izin Android yang nyata (izin bersifat persisten di OS)
        if (MusicAccess.hasAccess(this)) MusicFlags.permission = MusicFlags.Permission.GRANTED
        render()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>,
                                            grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != RC_AUDIO) return
        if (grantResults.isNotEmpty() && grantResults[0] ==
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            MusicFlags.permission = MusicFlags.Permission.GRANTED
            startScan()
        } else {
            MusicFlags.permission =
                if (ActivityCompat.shouldShowRequestPermissionRationale(this, MusicAccess.requiredPermission()))
                    MusicFlags.Permission.DENIED else MusicFlags.Permission.PERMANENT
        }
        if (!isFinishing) render()
    }

    private fun requestAccess() {
        ActivityCompat.requestPermissions(this, arrayOf(MusicAccess.requiredPermission()), RC_AUDIO)
    }

    /** Pindai nyata MediaStore di thread latar; keadaan UI mengikuti MusicFlags.scan. */
    private fun startScan() {
        MusicAccess.scanAsync(this,
            onDone = { n ->
                if (!isFinishing) {
                    Toast.makeText(this, getString(R.string.music_scan_done) + " · " +
                        MusicLogic.countLabel(n), Toast.LENGTH_SHORT).show()
                    render()
                }
            },
            onFail = { if (!isFinishing) render() })
        render()
    }

    private fun render() {
        val icon = findViewById<ImageView>(R.id.permIcon)
        val title = findViewById<TextView>(R.id.permTitle)
        val body = findViewById<TextView>(R.id.permBody)
        val detail = findViewById<TextView>(R.id.permDetail)
        val noteBox = findViewById<View>(R.id.permNoteBox)
        val main = findViewById<Button>(R.id.btnPermMain)
        val secondary = findViewById<Button>(R.id.btnPermSecondary)
        val tertiary = findViewById<Button>(R.id.btnPermTertiary)

        when (MusicFlags.permission) {
            MusicFlags.Permission.NOT_REQUESTED -> {
                icon.setImageResource(R.drawable.music_library)
                title.setText(R.string.music_perm_title)
                body.setText(R.string.music_perm_body)
                detail.visibility = View.GONE
                noteBox.visibility = View.VISIBLE
                main.setText(R.string.music_act_allow_access); main.isEnabled = true; main.alpha = 1f
                secondary.setText(R.string.music_act_later); secondary.isEnabled = true; secondary.alpha = 1f
                tertiary.visibility = View.GONE
                main.setOnClickListener { requestAccess() }
                secondary.setOnClickListener { finish() }
            }
            MusicFlags.Permission.GRANTED -> when (MusicFlags.scan) {
                MusicFlags.Scan.DONE -> {
                    icon.setImageResource(R.drawable.music_note)
                    icon.setColorFilter(getColor(R.color.success))
                    title.setText(R.string.music_scan_done)
                    body.text = getString(R.string.music_set_scan_count) + ": " +
                        MusicLogic.countLabel(MusicMockData.tracks.size)
                    detail.visibility = View.GONE
                    noteBox.visibility = View.GONE
                    main.setText(R.string.music_act_open_music_studio); main.isEnabled = true; main.alpha = 1f
                    secondary.setText(R.string.music_act_scan_again); secondary.isEnabled = true; secondary.alpha = 1f
                    tertiary.visibility = View.VISIBLE
                    tertiary.setText(R.string.music_act_later)
                    main.setOnClickListener {
                        com.novera.app.util.Ext.go(this, MusicHubActivity::class.java)
                        finish()
                    }
                    secondary.setOnClickListener { startScan() }
                    tertiary.setOnClickListener { finish() }
                }
                MusicFlags.Scan.RUNNING -> {
                    // UI progres ditangani blok Scan.RUNNING di bawah
                }
                MusicFlags.Scan.FAILED -> {
                    // UI gagal ditangani blok Scan.FAILED di bawah
                }
                else -> {
                    icon.setImageResource(R.drawable.music_note)
                    icon.setColorFilter(getColor(R.color.gold_text))
                    title.setText(R.string.music_set_scan_again)
                    body.setText(R.string.music_scan_body)
                    detail.visibility = View.GONE
                    noteBox.visibility = View.GONE
                    main.setText(R.string.music_act_scan_again); main.isEnabled = true; main.alpha = 1f
                    secondary.setText(R.string.music_act_open_music_studio); secondary.isEnabled = true; secondary.alpha = 1f
                    tertiary.visibility = View.VISIBLE
                    tertiary.setText(R.string.music_act_later)
                    main.setOnClickListener { startScan() }
                    secondary.setOnClickListener {
                        com.novera.app.util.Ext.go(this, MusicHubActivity::class.java); finish()
                    }
                    tertiary.setOnClickListener { finish() }
                }
            }
            MusicFlags.Permission.DENIED -> {
                icon.setImageResource(R.drawable.ic_alert)
                icon.setColorFilter(getColor(R.color.warning))
                title.setText(R.string.music_perm_denied_title)
                body.setText(R.string.music_perm_denied_body)
                detail.visibility = View.GONE
                noteBox.visibility = View.VISIBLE
                main.setText(R.string.music_act_retry); main.isEnabled = true; main.alpha = 1f
                secondary.setText(R.string.music_act_open_device_settings); secondary.isEnabled = true; secondary.alpha = 1f
                tertiary.visibility = View.VISIBLE
                tertiary.setText(R.string.music_act_allow_access)
                main.setOnClickListener { requestAccess() }
                secondary.setOnClickListener { MusicAccess.openAppSettings(this) }
                tertiary.setOnClickListener { render() }
            }
            MusicFlags.Permission.PERMANENT -> {
                icon.setImageResource(R.drawable.ic_alert)
                icon.setColorFilter(getColor(R.color.error))
                title.setText(R.string.music_perm_permanent_title)
                body.setText(R.string.music_perm_permanent_body)
                detail.visibility = View.GONE
                noteBox.visibility = View.VISIBLE
                main.setText(R.string.music_act_open_device_settings); main.isEnabled = true; main.alpha = 1f
                secondary.setText(R.string.music_act_retry); secondary.isEnabled = true; secondary.alpha = 1f
                tertiary.visibility = View.VISIBLE
                tertiary.setText(R.string.music_act_later)
                main.setOnClickListener { MusicAccess.openAppSettings(this) }
                secondary.setOnClickListener { requestAccess() }
                tertiary.setOnClickListener { finish() }
            }
        }

        // keadaan pindai/gagal berdiri di layar yang sama (aturan: tidak ada layar kosong)
        when (MusicFlags.scan) {
            MusicFlags.Scan.RUNNING -> {
                title.setText(R.string.music_scan_title)
                body.setText(R.string.music_scan_body)
                icon.setImageResource(R.drawable.music_note)
                icon.setColorFilter(getColor(R.color.gold_text))
                main.setText(R.string.music_act_cancel); main.isEnabled = true; main.alpha = 1f
                secondary.isEnabled = false; secondary.alpha = 0.4f
                tertiary.visibility = View.GONE
                // Pemindaian berjalan di thread latar; layar ini hanya menunggu hasil.
                main.setOnClickListener { finish() }
            }
            MusicFlags.Scan.FAILED -> {
                title.setText(R.string.music_scan_failed_title)
                body.setText(R.string.music_scan_failed_body)
                detail.visibility = View.VISIBLE
                icon.setImageResource(R.drawable.ic_alert)
                icon.setColorFilter(getColor(R.color.error))
                main.setText(R.string.music_act_retry); main.isEnabled = true; main.alpha = 1f
                secondary.isEnabled = true; secondary.alpha = 1f
                secondary.setText(R.string.music_act_later)
                tertiary.visibility = View.VISIBLE
                tertiary.setText(R.string.music_act_open_device_settings)
                main.setOnClickListener { startScan() }
                secondary.setOnClickListener { finish() }
                tertiary.setOnClickListener { MusicAccess.openAppSettings(this) }
            }
            else -> {}
        }
    }
}
