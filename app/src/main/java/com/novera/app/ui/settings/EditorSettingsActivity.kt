package com.novera.app.ui.settings

import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.novera.app.R

/** EDITOR SETTINGS — font, ukuran, line-height, fokus mode. Pilihan tersimpan saat integrasi. */
class EditorSettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor_settings)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        val tvPreview = findViewById<TextView>(R.id.tvPreview)
        val sbSize = findViewById<SeekBar>(R.id.sbSize)
        val sbLine = findViewById<SeekBar>(R.id.sbLine)
        val tvSize = findViewById<TextView>(R.id.tvSizeVal)
        val tvLine = findViewById<TextView>(R.id.tvLineVal)
        sbSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                tvSize.text = "${p}sp"; tvPreview.textSize = p.toFloat()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        sbLine.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                val lh = String.format(java.util.Locale.ROOT, "%.2f", 1.2f + p * 0.05f)
                tvLine.text = "${lh}x"
                tvPreview.setLineSpacing(0f, 1.2f + p * 0.05f)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        findViewById<com.google.android.material.materialswitch.MaterialSwitch>(R.id.swFocusDefault)
            .setOnCheckedChangeListener { _, c ->
                com.novera.app.util.Ext.demoToast(this, if (c) "Mode fokus default aktif (Demo)" else "Mode fokus default nonaktif")
            }
    }
}
