package com.nudge.app

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject

class NudgeNotificationService : NotificationListenerService() {

    companion object {
        var notifMap: java.util.concurrent.ConcurrentHashMap<String, String> = java.util.concurrent.ConcurrentHashMap()
        var isRunning: Boolean = false

        // 小米系统服务/常驻垃圾通知，不存进 map（右页那些）
        private val BLOCKED_PACKAGES = setOf(
            "com.android.systemui",       // 系统界面
            "com.miui.securitycenter",    // 安全服务
            "com.milink.service",         // 设备互联
            "com.xiaomi.aicr",            // 小米澎湃AI引擎
            "com.miui.misound",           // 音质音效
            "com.miui.contentextension",  // 传送门
            "com.miui.translationservice", // 传送门-翻译
            "com.xiaomi.finddevice",       // 查找设备
            "com.xiaomi.smarthome"         // 米家
        )

        fun isBlocked(pkg: String): Boolean = pkg in BLOCKED_PACKAGES
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName
        if (isBlocked(pkg)) return
        val extras = sbn.notification.extras
        val title = extras.getString("android.title") ?: ""
        val text = extras.getString("android.text") ?: ""
        val appName = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg }
        val entry = JSONObject().apply {
            put("app", appName)
            put("package", pkg)
            put("title", title)
            put("text", text)
            put("time", System.currentTimeMillis())
        }.toString()
        notifMap[sbn.key] = entry
        if (notifMap.size > 100) {
            val oldest = notifMap.entries.minByOrNull { entry ->
                runCatching { JSONObject(entry.value).optLong("time", Long.MAX_VALUE) }.getOrDefault(Long.MAX_VALUE)
            }
            if (oldest != null) notifMap.remove(oldest.key)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        notifMap.remove(sbn.key)
    }
}
