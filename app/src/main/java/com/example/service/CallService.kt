package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AllowedContacts
import com.example.sip.SipManager

class CallService : Service() {

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_HANGUP -> {
        SipManager.hangUp()
        stopForegroundCompat()
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_STOP -> {
        stopForegroundCompat()
        stopSelf()
        return START_NOT_STICKY
      }
      else -> {
        val rawTitle = intent?.getStringExtra(EXTRA_TITLE) ?: getString(R.string.app_name)
        val title = AllowedContacts.findByNumber(rawTitle)?.name ?: rawTitle
        val status = intent?.getStringExtra(EXTRA_STATUS) ?: "Call in progress"
        val notification = buildNotification(title, status)
        try {
          val serviceType =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
              ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            } else {
              0
            }
          ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
        } catch (_: Exception) {
          // Fallback if system blocks foreground service start from background
        }
      }
    }
    return START_NOT_STICKY
  }

  private fun stopForegroundCompat() {
    try {
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    } catch (_: Exception) {
      // Ignore stop errors
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      val existing = manager.getNotificationChannel(CHANNEL_ID)
      if (existing == null) {
        val channel =
          NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
          ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
          }
        manager.createNotificationChannel(channel)
      }
    }
  }

  private fun buildNotification(title: String, status: String): Notification {
    val openAppIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val openAppPendingIntent =
      PendingIntent.getActivity(
        this,
        0,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val hangUpIntent =
      Intent(this, CallService::class.java).apply { action = ACTION_HANGUP }
    val hangUpPendingIntent =
      PendingIntent.getService(
        this,
        1,
        hangUpIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.stat_sys_phone_call)
      .setContentTitle(title)
      .setContentText(status)
      .setCategory(NotificationCompat.CATEGORY_CALL)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setContentIntent(openAppPendingIntent)
      .addAction(
        android.R.drawable.ic_menu_close_clear_cancel,
        getString(R.string.notification_action_hangup),
        hangUpPendingIntent,
      )
      .build()
  }

  companion object {
    private const val CHANNEL_ID = "sip_ongoing_call_channel"
    private const val NOTIFICATION_ID = 4102
    private const val ACTION_START_OR_UPDATE = "com.example.action.START_CALL_SERVICE"
    private const val ACTION_STOP = "com.example.action.STOP_CALL_SERVICE"
    private const val ACTION_HANGUP = "com.example.action.HANGUP_CALL"
    private const val EXTRA_TITLE = "extra_title"
    private const val EXTRA_STATUS = "extra_status"

    fun startOrUpdate(context: Context, title: String, status: String) {
      try {
        val intent =
          Intent(context.applicationContext, CallService::class.java).apply {
            action = ACTION_START_OR_UPDATE
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_STATUS, status)
          }
        ContextCompat.startForegroundService(context.applicationContext, intent)
      } catch (_: Exception) {
        // Ignore if foreground start fails on restricted background states
      }
    }

    fun stop(context: Context) {
      try {
        val appContext = context.applicationContext
        val intent = Intent(appContext, CallService::class.java).apply { action = ACTION_STOP }
        appContext.stopService(intent)
      } catch (_: Exception) {
        // Ignore stop errors
      }
    }
  }
}
