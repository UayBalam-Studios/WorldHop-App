package com.uaybalam.worldhop.data.links

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

class ExternalLinkOpener : LinkOpener {
    override fun open(context: Context, url: String): LinkResult {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val handler =
            context.packageManager
                .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo
                ?.packageName
        return try {
            context.startActivity(intent)
            LinkResult(ok = true, handler = handler, reason = null)
        } catch (e: ActivityNotFoundException) {
            LinkResult(ok = false, handler = null, reason = "no_handler")
        } catch (e: SecurityException) {
            LinkResult(ok = false, handler = handler, reason = "error")
        }
    }
}
