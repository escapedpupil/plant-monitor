package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.ZhiYuApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 接收本地非精确闹钟广播，在离线状态下悄悄同步今日解锁时长并检查是否需要发送温柔提醒。
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val app = context.applicationContext as? ZhiYuApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (UsagePermissionHelper.hasUsageStatsPermission(context)) {
                    app.repository.syncUsageAndSettle(lookbackDays = 1)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
