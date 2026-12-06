package com.jelan.gaspass

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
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
