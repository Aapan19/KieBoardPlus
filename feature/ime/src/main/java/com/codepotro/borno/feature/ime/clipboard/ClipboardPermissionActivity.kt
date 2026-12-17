package com.codepotro.borno.feature.ime.clipboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/** Explains why photo access is needed, then asks for it. Opened from the clipboard panel. */
class ClipboardPermissionActivity : Activity() {
    private var dialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ScreenshotWatcher.hasImageAccess(this)) {
            startWatching()
            finish()
            return
        }
        ScreenshotWatcher.markAsked(this)
        dialog = AlertDialog.Builder(this)
            .setTitle("Screenshot paste")
            .setMessage(
                "স্ক্রিনশট কিবোর্ডে পেস্ট করার জন্য ছবি দেখার অনুমতি লাগবে। " +
                    "শুধু স্ক্রিনশটই ক্লিপবোর্ডে রাখা হবে। পরের ধাপে \"Allow\" দিন।\n\n" +
                    "KieBoard+ needs photo access to show your recent screenshots in the clipboard."
            )
            .setPositiveButton("Continue") { _, _ ->
                requestPermissions(ScreenshotWatcher.requiredPermissions(), REQUEST_CODE)
            }
            .setNegativeButton("Not now") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (ScreenshotWatcher.hasImageAccess(this)) {
            startWatching()
            Toast.makeText(this, "Screenshots enabled", Toast.LENGTH_SHORT).show()
        } else {
            val blocked = permissions.any { !shouldShowRequestPermissionRationale(it) }
            if (blocked) {
                Toast.makeText(this, "Allow photo access in Settings", Toast.LENGTH_LONG).show()
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                    )
                }
            }
        }
        finish()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }

    private fun startWatching() {
        SandboxedClipboardManager.getInstance(applicationContext).screenshotWatcher()?.start()
    }

    private companion object {
        const val REQUEST_CODE = 4107
    }
}
