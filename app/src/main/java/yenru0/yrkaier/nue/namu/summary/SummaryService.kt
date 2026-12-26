package yenru0.yrkaier.nue.namu.summary

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import yenru0.yrkaier.nue.namu.MainActivity
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings

class SummaryService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("InlinedApi")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching { ServiceCompat.startForeground(this, 1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, Strings.aiSummary, NotificationManager.IMPORTANCE_LOW))
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_auto_awesome).setContentTitle(Strings.summarizing)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE)).setProgress(0, 0, true).setOngoing(true).build()
    }

    companion object {
        private const val CHANNEL = "summary"

        fun start(context: Context) { runCatching { context.startService(Intent(context, SummaryService::class.java)) } }
        fun stop(context: Context) { context.stopService(Intent(context, SummaryService::class.java)) }
    }
}
