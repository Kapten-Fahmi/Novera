package com.novera.app.ui.update

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.novera.app.BuildConfig
import com.novera.app.R
import com.novera.app.update.UpdateDownloader
import com.novera.app.update.UpdateInfo
import java.io.File

/**
 * Dialog "Update Tersedia" — satu kartu dengan dua keadaan (mengikuti referensi
 * desain pembaruan):
 *
 * 1. PENAWARAN  : ikon unduh + judul, pil "Saat ini → Baru", tombol Unduh / Nanti.
 * 2. MENGUNDUH  : "Mendownload…" + progres + "x / y MB" + persentase + Batal.
 *    Selesai unduh → installer sistem langsung terbuka (suruh pasang).
 *
 * Tema mengikuti token resmi Novera (DayNight) — aksen hijau `success` untuk
 * keadaan baru/progres, emas untuk tombol utama.
 */
class UpdateDialog(private val ctx: Context, private val info: UpdateInfo) {

    private val d = ctx.resources.displayMetrics.density
    private var dialog: Dialog? = null
    private var offerBox: LinearLayout? = null
    private var downloadBox: LinearLayout? = null
    private var bar: ProgressBar? = null
    private var mbText: TextView? = null
    private var pctText: TextView? = null

    private val downloader = UpdateDownloader(object : UpdateDownloader.Listener {
        override fun onProgress(doneBytes: Long, totalBytes: Long, percent: Int) {
            bar?.progress = percent
            mbText?.text = UpdateDownloader.formatMb(doneBytes, totalBytes)
            pctText?.text = percent.toString() + "%"
        }

        override fun onDone(file: File) {
            dismiss()
            UpdateDownloader.install(ctx, file)
        }

        override fun onError(message: String) {
            Toast.makeText(
                ctx, ctx.getString(R.string.update_dl_failed, message), Toast.LENGTH_LONG
            ).show()
            downloadBox?.visibility = View.GONE
            offerBox?.visibility = View.VISIBLE
        }
    })

    /** Bangun dan tampilkan dialog (aman dipanggil sekali per instance). */
    fun show() {
        if (dialog != null) return
        val dlg = Dialog(ctx)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setContentView(buildUi())
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlg.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dlg.setCanceledOnTouchOutside(false)
        dialog = dlg
        dlg.show()
    }

    private fun dismiss() {
        dialog?.dismiss()
        dialog = null
    }

    // ===== Konstruksi tampilan (programatik, mengikuti gaya util/Dialogs.kt) =====

    private fun buildUi(): View {
        val root = FrameLayout(ctx).apply {
            setPadding((18 * d).toInt(), (16 * d).toInt(), (18 * d).toInt(), (20 * d).toInt())
        }
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card)
            setPadding((20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt())
        }
        root.addView(card)

        // --- Header: tile ikon + judul + subjudul ---
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tile = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_download)
            setColorFilter(ctx.getColor(R.color.success))
            setBackgroundResource(R.drawable.bg_tile_success)
            setPadding((12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt())
        }
        header.addView(tile, LinearLayout.LayoutParams((46 * d).toInt(), (46 * d).toInt()))

        val titleCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        titleCol.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.update_title)
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ctx.getColor(R.color.text_primary))
        })
        titleCol.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.update_subtitle)
            textSize = 13f
            setTextColor(ctx.getColor(R.color.text_secondary))
        })
        header.addView(
            titleCol,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = (14 * d).toInt() }
        )
        card.addView(header)

        // --- Pil versi: [Saat ini vX] → [Baru vY] ---
        val pills = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val curPill = pill("v" + BuildConfig.VERSION_NAME, R.drawable.bg_chip, R.color.text_primary)
        val newPill = pill("v" + info.versionName, R.drawable.bg_badge_selesai, R.color.success_text)
        pills.addView(verCol(ctx.getString(R.string.update_current), curPill))
        pills.addView(TextView(ctx).apply {
            text = "→"; textSize = 20f
            setTextColor(ctx.getColor(R.color.gold_text))
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply {
            leftMargin = (12 * d).toInt(); rightMargin = (12 * d).toInt(); gravity = Gravity.CENTER_VERTICAL
        })
        pills.addView(verCol(ctx.getString(R.string.update_new), newPill))
        val pillsLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        pillsLp.topMargin = (18 * d).toInt()
        card.addView(pills, pillsLp)

        // --- Keadaan 1: penawaran (Unduh / Nanti) ---
        val offer = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        offer.addView(softBtn(ctx.getString(R.string.update_btn_later)) { dismiss() },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = (10 * d).toInt() })
        offer.addView(primaryBtn(ctx.getString(R.string.update_btn_download)) {
            offerBox?.visibility = View.GONE
            downloadBox?.visibility = View.VISIBLE
            downloader.download(ctx, info)
        }, LinearLayout.LayoutParams(0, WRAP, 1.4f))
        card.addView(offer, lpTop(18))
        offerBox = offer

        // --- Keadaan 2: mengunduh (progres + Batal) ---
        val dl = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val statusRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusRow.addView(ProgressBar(ctx))
        statusRow.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.update_status_downloading)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ctx.getColor(R.color.text_primary))
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = (10 * d).toInt() })
        dl.addView(statusRow)

        val pb = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = false
            progressTintList = ColorStateList.valueOf(ctx.getColor(R.color.success))
            progressBackgroundTintList = ColorStateList.valueOf(ctx.getColor(R.color.surface_3))
        }
        dl.addView(pb, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, (10 * d).toInt()
        ).apply { topMargin = (14 * d).toInt() })
        bar = pb

        val meterRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val mb = TextView(ctx).apply {
            text = UpdateDownloader.formatMb(0, info.apkSizeBytes)
            textSize = 12.5f
            setTextColor(ctx.getColor(R.color.text_secondary))
        }
        mbText = mb
        meterRow.addView(mb)
        meterRow.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        val pct = TextView(ctx).apply {
            text = "0%"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ctx.getColor(R.color.success_text))
        }
        pctText = pct
        meterRow.addView(pct)
        dl.addView(meterRow, lpTop(8))

        dl.addView(softBtn(ctx.getString(R.string.btn_batal)) {
            downloader.cancel()
            dismiss()
        }, lpTop(16))
        dl.visibility = View.GONE
        card.addView(dl)
        downloadBox = dl
        return root
    }

    // ===== Helper kecil =====

    private fun lpTop(dp: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = (dp * d).toInt() }

    private fun pill(text: String, bgRes: Int, textColorRes: Int): TextView = TextView(ctx).apply {
        this.text = text
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(ctx.getColor(textColorRes))
        setBackgroundResource(bgRes)
        val p = (14 * d).toInt()
        setPadding(p, (7 * d).toInt(), p, (7 * d).toInt())
    }

    private fun verCol(label: String, pillView: TextView): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(TextView(ctx).apply {
                text = label
                textSize = 11.5f
                setTextColor(ctx.getColor(R.color.text_tertiary))
            })
            addView(pillView, LinearLayout.LayoutParams(WRAP, WRAP)
                .apply { topMargin = (6 * d).toInt() })
        }

    private fun softBtn(label: String, onClick: () -> Unit): Button = Button(ctx, null, 0).apply {
        text = label
        textSize = 14f
        setBackgroundResource(R.drawable.bg_btn_soft)
        setTextColor(ctx.getColor(R.color.text_primary))
        minHeight = (46 * d).toInt()
        setOnClickListener { onClick() }
    }

    private fun primaryBtn(label: String, onClick: () -> Unit): Button =
        Button(ctx, null, 0).apply {
            text = label
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setBackgroundResource(R.drawable.bg_btn_primary)
            setTextColor(ctx.getColor(R.color.gold_ink))
            minHeight = (46 * d).toInt()
            setOnClickListener { onClick() }
        }

    companion object {
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
