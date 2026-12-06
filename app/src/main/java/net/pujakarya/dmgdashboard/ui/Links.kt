package net.pujakarya.dmgdashboard.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

object Links {
    private const val SHEETS_PACKAGE = "com.google.android.apps.docs.editors.sheets"

    /** Opens a spreadsheet in the Google Sheets app first; falls back to the browser if Sheets isn't installed. */
    fun openSheet(context: Context, url: String) {
        val uri = Uri.parse(url)
        val sheets = Intent(Intent.ACTION_VIEW, uri)
            .setPackage(SHEETS_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(sheets)
        } catch (_: ActivityNotFoundException) {
            openUrl(context, url)
        } catch (_: SecurityException) {
            openUrl(context, url)
        }
    }

    /** Opens a post link; Instagram/TikTok/YouTube apps pick it up through their app links when installed. */
    fun openUrl(context: Context, url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // Nothing can open it; ignore silently.
        }
    }
}
