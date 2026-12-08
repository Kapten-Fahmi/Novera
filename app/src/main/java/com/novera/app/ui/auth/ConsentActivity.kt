package com.novera.app.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.novera.app.R
import com.novera.app.data.Flags
import com.novera.app.ui.main.MainActivity
import com.novera.app.util.Dialogs

/** CONSENT — persetujuan pengguna. Checkbox wajib; tidak di-auto-centang; tidak disimpan legal sungguhan. */
class ConsentActivity : AppCompatActivity() {

    private var checked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_consent)
        val cb = findViewById<View>(R.id.ckBox)
        val btn = findViewById<Button>(R.id.btnContinue)
        btn.isEnabled = false
        findViewById<View>(R.id.ckRow).setOnClickListener {
            checked = !checked
            cb.setBackgroundResource(if (checked) R.drawable.bg_btn_primary else R.drawable.bg_badge_neutral)
            btn.isEnabled = checked
        }
        findViewById<View>(R.id.linkTosFull).setOnClickListener {
            Dialogs.doc(this, getString(R.string.doc_tos_title), getString(R.string.doc_tos))
        }
        findViewById<View>(R.id.linkPrivacyFull).setOnClickListener {
            Dialogs.doc(this, getString(R.string.doc_privacy_title), getString(R.string.doc_privacy))
        }
        btn.setOnClickListener {
            Flags.consentAccepted = true
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
    }

    companion object { fun start(ctx: Context) { ctx.startActivity(Intent(ctx, ConsentActivity::class.java)) } }
}
