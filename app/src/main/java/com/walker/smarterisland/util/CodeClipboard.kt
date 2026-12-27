package com.walker.smarterisland.util

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import com.walker.smarterisland.R

/** Clipboard helper for one-time codes: marked sensitive so neither the keyboard nor the copy preview shows it. */
object CodeClipboard {

    fun copy(context: Context, code: String): Boolean =
        runCatchingLogged("CodeClipboard", "Code could not be copied") {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("One-time code", code)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                clip.description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
            clipboard.setPrimaryClip(clip)
            // Android 13 and later confirm a copy themselves.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, R.string.otp_copied, Toast.LENGTH_SHORT).show()
            }
            true
        } ?: false
}
