package com.jelan.gaspass

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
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
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.animation.ValueAnimator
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

        val card = view.findViewById<View>(R.id.devCard)
        val glow = view.findViewById<View>(R.id.devGlow)
        val btnDev = view.findViewById<View>(R.id.btnDev)

        // efek terang berdenyut di belakang tombol Dev
        val pulse = ObjectAnimator.ofPropertyValuesHolder(
            glow,
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.45f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 0.85f, 1.15f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.85f, 1.25f)
        ).apply {
            duration = 1100
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
        }
        // tombol ikut "bernapas" pelan
        val breathe = ObjectAnimator.ofPropertyValuesHolder(
            btnDev,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.04f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.04f)
        ).apply {
            duration = 1100
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }

        view.findViewById<View>(R.id.btnCloseDialog).setOnClickListener { dialog.dismiss() }
        btnDev.setOnClickListener {
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DEV_URL)))
            } catch (e: ActivityNotFoundException) {
                CuteToast.show(activity, activity.getString(R.string.err_no_browser))
            }
        }
        dialog.setOnDismissListener { pulse.cancel(); breathe.cancel() }

        dialog.show()
        pulse.start()
        breathe.start()

        // animasi masuk
        card.alpha = 0f
        card.scaleX = 0.88f
        card.scaleY = 0.88f
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
            .setInterpolator(OvershootInterpolator(1.1f)).start()
    }
}
