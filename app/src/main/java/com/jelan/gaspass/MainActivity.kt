package com.jelan.gaspass

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import java.io.File
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private var resultUrl: String? = null

    private lateinit var etUrl: TextInputEditText
    private lateinit var btnPaste: MaterialButton
    private lateinit var btnBypass: MaterialButton
    private lateinit var btnCopy: MaterialButton
    private lateinit var btnOpen: MaterialButton
    private lateinit var btnShare: MaterialButton
    private lateinit var progress: ProgressBar
    private lateinit var tvError: TextView
    private lateinit var tvProvider: TextView
    private lateinit var tvResult: TextView
    private lateinit var cardResult: MaterialCardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etUrl = findViewById(R.id.etUrl)
        btnPaste = findViewById(R.id.btnPaste)
        btnBypass = findViewById(R.id.btnBypass)
        btnCopy = findViewById(R.id.btnCopy)
        btnOpen = findViewById(R.id.btnOpen)
        btnShare = findViewById(R.id.btnShare)
        progress = findViewById(R.id.progress)
        tvError = findViewById(R.id.tvError)
        tvProvider = findViewById(R.id.tvProvider)
        tvResult = findViewById(R.id.tvResult)
        cardResult = findViewById(R.id.cardResult)

        btnPaste.setOnClickListener { pasteFromClipboard() }
        btnBypass.setOnClickListener { startBypass() }
        btnCopy.setOnClickListener { copyResult() }
        btnOpen.setOnClickListener { openResult() }
        btnShare.setOnClickListener { shareResult() }

        etUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                startBypass()
                true
            } else {
                false
            }
        }

        handleSharedIntent(intent)
        checkForUpdate()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }

    // ------------------------------------------------------------ input

    private fun handleSharedIntent(intent: Intent?) {
        if (intent == null || intent.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val found = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(text)?.value ?: text.trim()
        etUrl.setText(found)
        startBypass()
    }

    private fun pasteFromClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(this)?.toString()?.trim()
        } else {
            null
        }
        if (text.isNullOrEmpty()) {
            Toast.makeText(this, R.string.clipboard_empty, Toast.LENGTH_SHORT).show()
        } else {
            etUrl.setText(text)
            etUrl.setSelection(etUrl.text?.length ?: 0)
        }
    }

    // ------------------------------------------------------------ bypass

    private fun startBypass() {
        val input = etUrl.text?.toString()?.trim().orEmpty()
        if (input.isEmpty()) {
            showError(getString(R.string.err_empty))
            return
        }

        setLoading(true)
        executor.execute {
            try {
                val result = Bypasser.bypass(input)
                runOnUiThread {
                    if (!isFinishing) showResult(result)
                }
            } catch (e: BypassException) {
                runOnUiThread {
                    if (!isFinishing) showError(e.message ?: "Terjadi kesalahan")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (!isFinishing) showError("Terjadi kesalahan: ${e.message ?: e.javaClass.simpleName}")
                }
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        btnBypass.isEnabled = !loading
        if (loading) {
            tvError.visibility = View.GONE
            cardResult.visibility = View.GONE
        }
    }

    private fun showResult(r: BypassResult) {
        setLoading(false)
        resultUrl = r.url
        tvProvider.text = "Provider: ${r.provider.provider} (${r.provider.hostname})"
        tvResult.text = r.url
        tvError.visibility = View.GONE
        cardResult.visibility = View.VISIBLE
    }

    private fun showError(msg: String) {
        setLoading(false)
        cardResult.visibility = View.GONE
        tvError.text = msg
        tvError.visibility = View.VISIBLE
    }

    // ------------------------------------------------------------ update

    @Suppress("DEPRECATION")
    private fun currentVersionName(): String {
        return try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "0"
        } catch (e: Exception) {
            "0"
        }
    }

    private fun checkForUpdate() {
        val current = currentVersionName()
        Thread {
            val info = try {
                Updater.check(current)
            } catch (e: Exception) {
                null
            }
            if (info != null) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) showUpdateSheet(info)
                }
            }
        }.start()
    }

    private fun showUpdateSheet(info: UpdateInfo) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.dialog_update, null)

        val contentGroup = view.findViewById<View>(R.id.contentGroup)
        val progressGroup = view.findViewById<View>(R.id.progressGroup)
        val ringBox = view.findViewById<View>(R.id.ringBox)
        val ring = view.findViewById<CircularProgressIndicator>(R.id.ringProgress)
        val tvPercent = view.findViewById<TextView>(R.id.tvPercent)
        val tvStatus = view.findViewById<TextView>(R.id.tvStatus)
        val tvBytes = view.findViewById<TextView>(R.id.tvBytes)
        val tvTitle = view.findViewById<TextView>(R.id.tvUpdTitle)
        val tvSize = view.findViewById<TextView>(R.id.tvUpdSize)
        val tvNotes = view.findViewById<TextView>(R.id.tvUpdNotes)
        val btnUpdate = view.findViewById<MaterialButton>(R.id.btnUpdate)
        val btnLater = view.findViewById<MaterialButton>(R.id.btnLater)

        val totalMb = info.sizeBytes / 1048576.0
        var shownPercent = 0
        var hasProgress = false
        var pulse: ValueAnimator? = null

        tvTitle.text = getString(R.string.update_title, info.version)
        tvSize.text = if (totalMb > 0) String.format(Locale.US, "%.1f MB", totalMb) else ""
        tvNotes.text = info.notes

        fun animatePercent(to: Int) {
            val from = shownPercent
            shownPercent = to
            ValueAnimator.ofInt(from, to).apply {
                duration = 300
                addUpdateListener { tvPercent.text = "${it.animatedValue as Int}%" }
                start()
            }
        }

        fun startPulse() {
            pulse?.cancel()
            pulse = ValueAnimator.ofFloat(1f, 1.06f).apply {
                duration = 900
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener {
                    val scale = it.animatedValue as Float
                    ringBox.scaleX = scale
                    ringBox.scaleY = scale
                }
                start()
            }
        }

        fun showProgressUi() {
            dialog.setCancelable(false)
            contentGroup.animate().alpha(0f).translationY(-24f).setDuration(220).withEndAction {
                contentGroup.visibility = View.GONE
                progressGroup.alpha = 0f
                progressGroup.translationY = 40f
                progressGroup.visibility = View.VISIBLE
                progressGroup.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(320)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
                startPulse()
            }.start()
        }

        fun showContentUi() {
            pulse?.cancel()
            ringBox.scaleX = 1f
            ringBox.scaleY = 1f
            contentGroup.animate().cancel()
            progressGroup.visibility = View.GONE
            contentGroup.alpha = 1f
            contentGroup.translationY = 0f
            contentGroup.visibility = View.VISIBLE
            ring.isIndeterminate = true
            tvPercent.text = "0%"
            tvStatus.setText(R.string.update_connecting)
            tvBytes.text = ""
            shownPercent = 0
            hasProgress = false
            dialog.setCancelable(true)
            btnUpdate.isEnabled = true
            btnLater.isEnabled = true
        }

        fun onProgress(percent: Int) {
            if (percent < 0) return
            if (!hasProgress) {
                hasProgress = true
                ring.isIndeterminate = false
                tvStatus.setText(R.string.update_downloading)
            }
            ring.setProgressCompat(percent, true)
            animatePercent(percent)
            tvBytes.text = if (totalMb > 0) {
                String.format(Locale.US, "%.1f / %.1f MB", totalMb * percent / 100.0, totalMb)
            } else {
                ""
            }
        }

        fun finishUi(onDone: () -> Unit) {
            pulse?.cancel()
            if (ring.isIndeterminate) ring.isIndeterminate = false
            ring.setProgressCompat(100, true)
            animatePercent(100)
            tvStatus.setText(R.string.update_ready)
            tvBytes.text = ""
            ringBox.animate()
                .scaleX(1.18f)
                .scaleY(1.18f)
                .setDuration(220)
                .setInterpolator(OvershootInterpolator())
                .withEndAction {
                    ringBox.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(200)
                        .withEndAction { ringBox.postDelayed({ onDone() }, 450) }
                        .start()
                }
                .start()
        }

        btnLater.setOnClickListener { dialog.dismiss() }
        btnUpdate.setOnClickListener {
            btnUpdate.isEnabled = false
            btnLater.isEnabled = false
            showProgressUi()

            val dir = File(cacheDir, "updates")
            dir.mkdirs()
            val dest = File(dir, "Gaspass-${info.version}.apk")

            Thread {
                try {
                    val cached = dest.exists() && info.sizeBytes > 0 && dest.length() == info.sizeBytes
                    if (!cached) {
                        Updater.download(info.downloadUrl, dest) { percent ->
                            runOnUiThread { onProgress(percent) }
                        }
                    }
                    runOnUiThread {
                        finishUi {
                            dialog.dismiss()
                            installApk(dest)
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        showContentUi()
                        Toast.makeText(this, R.string.update_failed, Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }

        dialog.setOnDismissListener { pulse?.cancel() }
        dialog.setContentView(view)
        dialog.show()
    }

    private fun installApk(file: File) {
        if (!packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, R.string.allow_install, Toast.LENGTH_LONG).show()
            try {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                )
            } catch (e: ActivityNotFoundException) {
                // abaikan
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.update_failed, Toast.LENGTH_LONG).show()
        }
    }

    // ------------------------------------------------------------ result actions

    private fun copyResult() {
        val url = resultUrl ?: return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Gaspass", url))
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    private fun openResult() {
        val url = resultUrl ?: return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.err_no_browser, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareResult() {
        val url = resultUrl ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        startActivity(Intent.createChooser(send, getString(R.string.btn_share)))
    }
}
