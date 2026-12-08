package com.novera.app.ui.main

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.novera.app.R
import com.novera.app.data.MockData
import com.novera.app.ui.tools.BackupActivity
import com.novera.app.ui.tools.ImportExportActivity
import com.novera.app.ui.settings.AboutActivity
import com.novera.app.ui.settings.AppearanceActivity
import com.novera.app.ui.settings.DemoStateActivity
import com.novera.app.ui.settings.EditorSettingsActivity
import com.novera.app.ui.settings.NotificationsActivity
import com.novera.app.ui.settings.PrivacyActivity
import com.novera.app.ui.settings.ProfileActivity
import com.novera.app.ui.settings.StorageActivity
import com.novera.app.util.Dialogs
import com.novera.app.util.Ext
import com.novera.app.util.dp

/** SETTINGS — grup pengaturan; setiap grup punya halaman detail sendiri. */
class SettingsFragment : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View =
        i.inflate(R.layout.fragment_settings, c, false)

    override fun onViewCreated(v: View, s: Bundle?) {
        val user = MockData.world.user
        v.findViewById<TextView>(R.id.tvName).text = user.name
        v.findViewById<TextView>(R.id.tvEmail).text = user.email
        Ext.setAvatar(v.findViewById(R.id.avatar), user.name, 0)
        v.findViewById<View>(R.id.rowProfile).setOnClickListener { Ext.go(requireContext(), ProfileActivity::class.java) }

        fillRow(v, R.id.rowAppearance, R.drawable.ic_sun, "Tampilan", "Tema gelap/terang/sistem") {
            Ext.go(requireContext(), AppearanceActivity::class.java)
        }
        fillRow(v, R.id.rowEditorSet, R.drawable.ic_type, "Editor", "Font, ukuran, line spacing") {
            Ext.go(requireContext(), EditorSettingsActivity::class.java)
        }
        fillRow(v, R.id.rowStorage, R.drawable.ic_database, "Penyimpanan", "Status lokal (Demo)") {
            Ext.go(requireContext(), StorageActivity::class.java)
        }
        fillRow(v, R.id.rowBackup, R.drawable.ic_cloud, "Backup & Cloud", "Belum terhubung (Simulasi)") {
            Ext.go(requireContext(), BackupActivity::class.java)
        }
        fillRow(v, R.id.rowIO, R.drawable.ic_swap, "Import / Export", "TXT, MD, DOCX, PDF — rencana") {
            Ext.go(requireContext(), ImportExportActivity::class.java)
        }
        fillRow(v, R.id.rowNotif, R.drawable.ic_bell, "Notifikasi", "Pengingat draft & backup") {
            Ext.go(requireContext(), NotificationsActivity::class.java)
        }
        fillRow(v, R.id.rowDemo, R.drawable.ic_zap, "Mode Demo Prototype", "Empty state, offline, gagal muat") {
            Ext.go(requireContext(), DemoStateActivity::class.java)
        }
        fillRow(v, R.id.rowPrivacy, R.drawable.ic_shield, "Privasi & Keamanan", "Kunci aplikasi (desain)") {
            Ext.go(requireContext(), PrivacyActivity::class.java)
        }
        fillRow(v, R.id.rowAbout, R.drawable.ic_info, "Tentang Novera", "Versi, FAQ, Terms/Privacy") {
            Ext.go(requireContext(), AboutActivity::class.java)
        }
        v.findViewById<View>(R.id.rowLogout).setOnClickListener {
            Dialogs.logout(requireContext()) {
                Ext.demoToast(requireContext(), "Keluar — sesi demo diakhiri")
                Ext.go(requireContext(), com.novera.app.ui.auth.LoginActivity::class.java)
                requireActivity().finishAffinity()
            }
        }
    }

    private fun fillRow(root: View, rowId: Int, iconRes: Int, title: String, sub: String?, onClick: () -> Unit) {
        val row = root.findViewById<LinearLayout>(rowId)
        val d = dp(36, requireContext())
        val tile = LinearLayout(requireContext()).apply {
            gravity = Gravity.CENTER
            background = requireContext().getDrawable(R.drawable.bg_tile_gold)
            layoutParams = LinearLayout.LayoutParams(d, d)
        }
        val iv = ImageView(requireContext()).apply {
            setImageResource(iconRes)
            setColorFilter(requireContext().getColor(R.color.gold_text))
            layoutParams = LinearLayout.LayoutParams(dp(18, requireContext()), dp(18, requireContext()))
        }
        tile.addView(iv)
        val col = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(requireContext()).apply {
            text = title; textSize = 14.5f
            setTextColor(requireContext().getColor(R.color.text_primary))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        if (sub != null) col.addView(TextView(requireContext()).apply {
            text = sub; textSize = 11.5f
            setTextColor(requireContext().getColor(R.color.text_tertiary))
        })
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        lp.leftMargin = dp(12, requireContext())
        row.addView(tile)
        row.addView(col, lp)
        row.addView(ImageView(requireContext()).apply {
            setImageResource(R.drawable.ic_chevron_right)
            setColorFilter(requireContext().getColor(R.color.text_tertiary))
            layoutParams = LinearLayout.LayoutParams(dp(16, requireContext()), dp(16, requireContext()))
        })
        row.setOnClickListener { onClick() }
    }
}
