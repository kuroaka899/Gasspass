package com.jelan.gaspass

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.appcompat.app.AppCompatActivity

/** Popup info "masih tahap pengembangan" yang muncul tiap kali aplikasi dibuka. */
object DevPopup {
    private const val DEV_URL = "https://my-djeiwidj.vercel.app/"

    fun show(activity: AppCompatActivity) {
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_dev, null)
        dialog.setContentView(view)
        dialog.setCanceledOnTouchOutside(false)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.7f)
        }

        val btnDev = view.findViewById<View>(R.id.btnDev)

        view.findViewById<View>(R.id.btnCloseDialog).setOnClickListener { dialog.dismiss() }
        btnDev.setOnClickListener {
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DEV_URL)))
            } catch (e: ActivityNotFoundException) {
                CuteToast.show(activity, activity.getString(R.string.err_no_browser))
            }
        }
        dialog.show()
    }
}
