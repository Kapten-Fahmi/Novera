package com.novera.app.ui.auth

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.novera.app.R
import com.novera.app.util.Dialogs

/**
 * LOGIN / BUAT AKUN — UI prototype saja.
 * Tidak ada autentikasi sungguhan: validasi visual, loading simulasi,
 * tombol Google = dialog demo (integrasi nyata di tahap engineering).
 */
class LoginActivity : AppCompatActivity() {

    private var signup = false
    private var busy = false

    private lateinit var etName: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPw: EditText
    private lateinit var errEmail: TextView
    private lateinit var errPw: TextView
    private lateinit var nameField: View
    private lateinit var btnSubmit: Button
    private lateinit var tvTitle: TextView
    private lateinit var tvSubtitle: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        etName = findViewById(R.id.etName); nameField = findViewById(R.id.nameField)
        etEmail = findViewById(R.id.etEmail); etPw = findViewById(R.id.etPw)
        errEmail = findViewById(R.id.errEmail); errPw = findViewById(R.id.errPw)
        btnSubmit = findViewById(R.id.btnSubmit)
        tvTitle = findViewById(R.id.tvTitle); tvSubtitle = findViewById(R.id.tvSubtitle)
        findViewById<TextView>(R.id.btnSwitchMode).setOnClickListener {
            signup = !signup; renderMode()
        }
        findViewById<TextView>(R.id.btnForgot).setOnClickListener { Dialogs.forgotPassword(this) }
        findViewById<Button>(R.id.btnGoogle).setOnClickListener {
            Dialogs.googleDemo(this) { ConsentActivity.start(this) }
        }
        findViewById<TextView>(R.id.linkTos).setOnClickListener { showDoc(R.string.doc_tos_title, R.string.doc_tos) }
        findViewById<TextView>(R.id.linkPrivacy).setOnClickListener { showDoc(R.string.doc_privacy_title, R.string.doc_privacy) }
        findViewById<ImageView>(R.id.btnEye).setOnClickListener {
            val show = etPw.inputType and android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD == 0
            etPw.inputType = if (show)
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            else android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            etPw.setSelection(etPw.text.length)
        }
        btnSubmit.setOnClickListener { submit() }
        renderMode()
    }

    private fun showDoc(titleRes: Int, bodyRes: Int) =
        Dialogs.doc(this, getString(titleRes), getString(bodyRes))

    private fun renderMode() {
        nameField.visibility = if (signup) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnForgot).visibility = if (signup) View.GONE else View.VISIBLE
        tvTitle.text = if (signup) "Buat akun baru" else "Selamat datang kembali"
        tvSubtitle.text = if (signup) "Satu akun untuk semua dunia ceritamu." else "Masuk untuk melanjutkan menulis."
        btnSubmit.text = if (signup) "Buat akun" else getString(R.string.btn_masuk)
        findViewById<TextView>(R.id.btnSwitchMode).text =
            if (signup) "Sudah punya akun?  Masuk" else "Belum punya akun?  Buat akun"
        errEmail.visibility = View.GONE; errPw.visibility = View.GONE
    }

    private fun submit() {
        errEmail.visibility = View.GONE; errPw.visibility = View.GONE
        etEmail.setBackgroundResource(R.drawable.bg_input)
        etPw.setBackgroundResource(R.drawable.bg_input)
        val email = etEmail.text.toString().trim()
        val pw = etPw.text.toString()
        var ok = true
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            errEmail.text = "Format email tidak valid"
            errEmail.visibility = View.VISIBLE
            etEmail.setBackgroundResource(R.drawable.bg_input_error); ok = false
        }
        if (pw.length < 8) {
            errPw.text = "Kata sandi minimal 8 karakter"
            errPw.visibility = View.VISIBLE
            etPw.setBackgroundResource(R.drawable.bg_input_error); ok = false
        }
        if (!ok) return
        busy = true
        btnSubmit.isEnabled = false
        btnSubmit.text = "Memproses…"
        btnSubmit.postDelayed({
            busy = false
            btnSubmit.isEnabled = true
            btnSubmit.text = if (signup) "Buat akun" else getString(R.string.btn_masuk)
            ConsentActivity.start(this)
        }, 900)
    }
}
