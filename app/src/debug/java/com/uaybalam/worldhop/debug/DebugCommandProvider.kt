package com.uaybalam.worldhop.debug

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import com.uaybalam.worldhop.core.keys.ApiKind
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.DebugCommand
import com.uaybalam.worldhop.platform.GlobeHopApp
import kotlinx.coroutines.launch

class DebugCommandProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method == CMD_API_KEY) return apiKey(arg)
        GhLog.evt("debug_cmd", "cmd" to method, "arg" to arg, "via" to "provider")
        val app = context?.applicationContext as? GlobeHopApp ?: return null
        val sent = app.container.debugCommands.tryEmit(DebugCommand(method, arg))
        return Bundle().apply { putBoolean(KEY_SENT, sent) }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private fun apiKey(arg: String?): Bundle {
        val result = Bundle()
        val uid = Binder.getCallingUid()
        if (uid != SHELL_UID && uid != ROOT_UID) {
            GhLog.evt("debug_cmd_refused", "cmd" to CMD_API_KEY, "reason" to "caller")
            return result.apply { putBoolean(KEY_SENT, false) }
        }
        GhLog.evt("debug_cmd", "cmd" to CMD_API_KEY, "arg" to REDACTED, "via" to "provider")
        val app = context?.applicationContext as? GlobeHopApp
        val kind = ApiKind.fromCode(arg?.substringBefore(' ')?.trim().orEmpty())
        val key = arg?.substringAfter(' ', "")?.trim().orEmpty()
        if (app == null || kind == null || key.isEmpty()) {
            GhLog.evt("debug_cmd_ignored", "cmd" to CMD_API_KEY, "arg" to REDACTED)
            return result.apply { putBoolean(KEY_SENT, false) }
        }
        app.container.mainScope.launch { app.container.apiKeys.save(kind, key) }
        return result.apply { putBoolean(KEY_SENT, true) }
    }

    companion object {
        const val CMD_API_KEY = "api_key"

        private const val KEY_SENT = "sent"
        private const val REDACTED = "<redacted>"

        private const val SHELL_UID = 2000
        private const val ROOT_UID = 0
    }
}
