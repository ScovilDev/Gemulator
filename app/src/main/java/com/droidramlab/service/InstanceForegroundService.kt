package com.droidramlab.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.droidramlab.MainActivity
import com.droidramlab.R
import com.droidramlab.domain.model.InstanceState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground-сервис: держит виртуальные экземпляры живыми, пока пользователь
 * работает в лаборатории. Android 12+ ограничивает фон — сервис показывает
 * уведомление с честным статусом RUNNING/ERROR.
 */
class InstanceForegroundService : android.app.Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TRACK -> {
                val id = intent.getStringExtra(EXTRA_INSTANCE_ID) ?: return START_NOT_STICKY
                val name = intent.getStringExtra(EXTRA_INSTANCE_NAME) ?: "Экземпляр"
                startAsForeground()
                notifyStatus(id, name, InstanceState.RUNNING)
            }
            ACTION_UNTRACK -> stopIfEmpty()
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            buildNotification("Лаборатория активна", "Виртуальные экземпляры работают"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
    }

    private fun notifyStatus(id: String, name: String, state: InstanceState) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id.hashCode(), buildNotification("«$name» — $state", statusText(state)))
    }

    private fun statusText(state: InstanceState) = when (state) {
        InstanceState.RUNNING -> "Гость запущен. Остановите перед удалением."
        InstanceState.ERROR -> "Ошибка: проверьте отчёт возможностей и журнал."
        else -> state.name
    }

    private fun stopIfEmpty() {
        // Простая эвристика MVP: если трекинга нет — останавливаемся
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(title: String, text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "Виртуальные экземпляры",
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = "Статус работающих виртуальных Android-сред" }
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    companion object {
        const val ACTION_TRACK = "com.droidramlab.action.TRACK"
        const val ACTION_UNTRACK = "com.droidramlab.action.UNTRACK"
        const val EXTRA_INSTANCE_ID = "instance_id"
        const val EXTRA_INSTANCE_NAME = "instance_name"
        private const val CHANNEL_ID = "instances"
        private const val NOTIF_ID = 42

        fun track(context: Context, id: String, name: String) {
            context.startForegroundService(
                Intent(context, InstanceForegroundService::class.java)
                    .setAction(ACTION_TRACK)
                    .putExtra(EXTRA_INSTANCE_ID, id)
                    .putExtra(EXTRA_INSTANCE_NAME, name),
            )
        }

        fun untrack(context: Context) {
            context.startService(
                Intent(context, InstanceForegroundService::class.java)
                    .setAction(ACTION_UNTRACK),
            )
        }
    }
}
