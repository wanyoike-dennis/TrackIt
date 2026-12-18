package com.inventsolutions.trackit.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.data.local.TrackItBackupManager
import com.inventsolutions.trackit.data.local.TrackItDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AutomaticBackup {
    private const val PREFS = "trackit_auto_backup"
    private const val KEY_FOLDER = "folder_uri"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_RESULT = "last_result"
    private const val KEY_LAST_TIME = "last_time"
    private const val REQUEST_CODE = 9341
    private const val ACTION_BACKUP = "com.inventsolutions.trackit.ACTION_WEEKLY_BACKUP"
    private const val CHANNEL_ID = "trackit_backup_status"
    private const val WEEK_MILLIS = 7L * 24 * 60 * 60 * 1000

    fun folder(context: Context): String? = prefs(context).getString(KEY_FOLDER, null)
    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)
    fun lastResult(context: Context): String = prefs(context).getString(KEY_LAST_RESULT, "No automatic backup yet").orEmpty()
    fun lastTime(context: Context): Long = prefs(context).getLong(KEY_LAST_TIME, 0L)

    fun setFolder(context: Context, uri: Uri) {
        prefs(context).edit().putString(KEY_FOLDER, uri.toString()).apply()
        setEnabled(context, true)
    }

    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
        if (value && folder(context) != null) schedule(context) else cancel(context)
    }

    fun schedule(context: Context) {
        if (!enabled(context) || folder(context) == null) return
        val intent = Intent(context, AutomaticBackupReceiver::class.java).setAction(ACTION_BACKUP)
        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + WEEK_MILLIS, pending)
    }

    fun cancel(context: Context) {
        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE,
            Intent(context, AutomaticBackupReceiver::class.java).setAction(ACTION_BACKUP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
    }

    suspend fun runBackup(context: Context): Boolean {
        val app = context.applicationContext
        val treeUri = folder(app)?.let(Uri::parse) ?: error("Choose a backup folder first.")
        check(enabled(app)) { "Automatic backups are disabled." }
        val json = TrackItBackupManager.export(app, TrackItDatabase.getInstance(app))
        val resolver = app.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
        val name = "TrackIt-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".trackit"
        val fileUri = DocumentsContract.createDocument(resolver, rootUri, "application/json", name)
            ?: error("The selected folder could not create a backup file.")
        try {
            resolver.openOutputStream(fileUri, "w")?.bufferedWriter()?.use { it.write(json) }
                ?: error("Could not write to the selected backup folder.")
        } catch (failure: Throwable) {
            runCatching { DocumentsContract.deleteDocument(resolver, fileUri) }
            throw failure
        }
        prefs(app).edit().putString(KEY_LAST_RESULT, "Last backup completed successfully")
            .putLong(KEY_LAST_TIME, System.currentTimeMillis()).apply()
        notify(app, "Automatic backup completed", "Your TrackIt data was backed up successfully.")
        return true
    }

    fun recordFailure(context: Context, failure: Throwable) {
        prefs(context).edit().putString(KEY_LAST_RESULT, "Last backup failed: " +
            (failure.message?.take(100) ?: "Please check the backup folder")).putLong(KEY_LAST_TIME, System.currentTimeMillis()).apply()
        notify(context, "Automatic backup failed", failure.message?.take(160) ?: "Check the selected backup folder.")
    }

    fun notify(context: Context, title: String, message: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Backup status", NotificationManager.IMPORTANCE_DEFAULT))
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title).setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true).build()
        manager.notify(9341, notification)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

class AutomaticBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_TIME_CHANGED ||
            intent?.action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            AutomaticBackup.schedule(app)
            return
        }
        if (intent?.action != "com.inventsolutions.trackit.ACTION_WEEKLY_BACKUP") return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { AutomaticBackup.runBackup(app) }
                    .onFailure { AutomaticBackup.recordFailure(app, it) }
            } finally {
                AutomaticBackup.schedule(app)
                pending.finish()
            }
        }
    }
}
