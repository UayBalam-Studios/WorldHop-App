package com.uaybalam.worldhop.platform

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import com.uaybalam.worldhop.core.config.L10nConfig
import com.uaybalam.worldhop.log.GhLog

class RestartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pid = intent.getIntExtra(EXTRA_PID, 0)
        val started = SystemClock.elapsedRealtime()
        if (pid > 0 && pid != Process.myPid()) {
            Process.killProcess(pid)
            val manager = getSystemService(ActivityManager::class.java)
            val deadline = started + L10nConfig.RESTART_DEATH_WAIT_MS
            while (SystemClock.elapsedRealtime() < deadline && manager?.runningAppProcesses.orEmpty().any { it.pid == pid }) {
                SystemClock.sleep(L10nConfig.RESTART_POLL_MS)
            }
        }
        GhLog.evt("app_restart", "step" to "launch", "waited_ms" to SystemClock.elapsedRealtime() - started)
        applicationContext.startActivity(Intent.makeRestartActivityTask(ComponentName(this, LaunchActivity::class.java)))
        finish()
    }

    companion object {
        const val EXTRA_PID = "com.uaybalam.worldhop.extra.PID"

        const val PROCESS_SUFFIX = ":restart"
    }
}
