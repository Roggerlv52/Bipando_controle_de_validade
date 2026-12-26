package com.rogger.bp.util

import android.content.Context
import android.content.Intent
import com.rogger.bp.R

object ShareUtil {

    fun shareApp(context: Context) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            val message = context.getString(R.string.share_app_message)
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(
            Intent.createChooser(
                shareIntent,
                context.getString(R.string.share_app_title)
            )
        )
    }

    fun shareUserCode(context: Context, code: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            val message = context.getString(R.string.share_user_code_message, code)
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(
            Intent.createChooser(
                shareIntent,
                context.getString(R.string.share_user_code_title)
            )
        )
    }

    fun rateApp(context: Context) {
        val packageName = context.packageName
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$packageName")))
        } catch (_: android.content.ActivityNotFoundException) {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
        }
    }
}
