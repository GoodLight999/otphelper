package io.github.jd1378.otphelper

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.app.ActivityCompat
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.AndroidEntryPoint
import io.github.jd1378.otphelper.di.AutoUpdatingListenerUtils
import io.github.jd1378.otphelper.di.DETECTION_LOCK
import io.github.jd1378.otphelper.di.RecentDetectedCodesHolder
import io.github.jd1378.otphelper.di.RecentDetectedMessage
import io.github.jd1378.otphelper.di.RecentDetectedMessageHolder
import io.github.jd1378.otphelper.repository.IgnoredNotifsRepository
import io.github.jd1378.otphelper.utils.AppLogger
import io.github.jd1378.otphelper.worker.CodeDetectedWorker
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

@AndroidEntryPoint
class SmsListener : BroadcastReceiver() {

  @Inject
  lateinit var autoUpdatingListenerUtils: AutoUpdatingListenerUtils

  @Inject
  lateinit var recentDetectedMessageHolder: RecentDetectedMessageHolder

  @Inject lateinit var ignoredNotifsRepository: IgnoredNotifsRepository

  @Inject lateinit var recentDetectedCodesHolder: RecentDetectedCodesHolder

  companion object {
    val TAG = "SmsListener"
    const val SMS_FALLBACK_PACKAGE = "android.telephony.sms"

    fun hasSmsPermission(context: Context): Boolean {
      return ActivityCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
          PackageManager.PERMISSION_GRANTED &&
          ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
          PackageManager.PERMISSION_GRANTED
    }

    fun isSmsListenerServiceEnabled(context: Context): Boolean {
      val componentName = ComponentName(context, SmsListener::class.java)
      val pm = context.packageManager
      val enabledSetting = pm.getComponentEnabledSetting(componentName)
      return when (enabledSetting) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> {
          // Default state: check if declared in manifest as enabled
          try {
            val info = pm.getReceiverInfo(componentName, 0)
            info.enabled
          } catch (e: Exception) {
            false
          }
        }

        else -> false
      }
    }

    fun disable(context: Context) {
      context.packageManager.setComponentEnabledSetting(
          ComponentName(
              context,
              SmsListener::class.java,
          ),
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
          PackageManager.DONT_KILL_APP,
      )
    }

    fun enable(context: Context) {
      context.packageManager.setComponentEnabledSetting(
          ComponentName(
              context,
              SmsListener::class.java,
          ),
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
          PackageManager.DONT_KILL_APP,
      )
    }
  }

  override fun onReceive(context: Context, intent: Intent?) {
    AppLogger.i(TAG, "onReceive: action=${intent?.action}")
    if (!autoUpdatingListenerUtils.awaitCodeExtractor()) return
    val listenerSettings = autoUpdatingListenerUtils.current()
    if (listenerSettings.modeOfOperation != ModeOfOperation.SMS) {
      AppLogger.d(
          TAG,
          "ignoring: mode is ${listenerSettings.modeOfOperation}, not SMS",
      )
      return
    }
    if (intent?.action.equals(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)) {

      val originToBodyMap = mutableMapOf<String, String>()
      // a long sms may be in multiple fragments
      for (smsMessage in Telephony.Sms.Intents.getMessagesFromIntent(intent)) {
        if (smsMessage.messageBody.isNullOrBlank()) continue
        var originatingAddress = smsMessage.displayOriginatingAddress
        if (originatingAddress.isNullOrBlank()) {
          originatingAddress = context.getString(R.string.unknown_sender)
        }
        originToBodyMap.merge(
            originatingAddress,
            smsMessage.messageBody,
        ) { old, new ->
          old + new
        }
      }

      AppLogger.d(TAG, "received SMS from ${originToBodyMap.size} origin(s)")

      for ((displayOrigin, messageBody) in originToBodyMap) {
        val codeExtractor = listenerSettings.codeExtractor ?: return
        if (codeExtractor.shouldIgnore(messageBody)) {
          AppLogger.d(TAG, "message ignored by ignore phrases")
          continue
        }
        val text = codeExtractor.cleanup(messageBody)

        if (text.isNotEmpty()) {
          val code = codeExtractor.getCode(messageBody)
          if (code.isNullOrEmpty()) {
            AppLogger.d(TAG, "no code found in message")
          } else {
            // null means the lookup failed or timed out. CodeDetectedWorker repeats the
            // authoritative ignore check, so an unknown state still delivers the code but never
            // registers the message for automatic read/dismiss actions.
            val ignored: Boolean? =
                try {
                  runBlocking {
                    withTimeoutOrNull(1_000) {
                      ignoredNotifsRepository.isIgnored("", null, null, smsOrigin = displayOrigin)
                    }
                  }
                } catch (error: Exception) {
                  AppLogger.e(TAG, "SMS ignore lookup failed; deferring to worker", error)
                  null
                }
            if (ignored == true) {
              AppLogger.d(TAG, "code detected but sms origin is in ignored list")
              continue
            }
            // Multi-part SMS and carrier re-deliveries can repeat the same code (upstream PR #244).
            val signature = RecentDetectedCodesHolder.signature("sms:$displayOrigin", code)
            if (recentDetectedCodesHolder.isDuplicate(signature, System.currentTimeMillis())) {
              AppLogger.d(TAG, "duplicate SMS detection skipped")
              continue
            }
            AppLogger.i(TAG, "code detected in SMS, enqueueing CodeDetectedWorker")
            val data: Data
            try {
              data =
                  workDataOf(
                      // getDefaultSmsPackage can be null on tablets, secondary users or when no
                      // SMS role holder exists (upstream PR #243).
                      "packageName" to
                          (Telephony.Sms.getDefaultSmsPackage(context) ?: SMS_FALLBACK_PACKAGE),
                      "is_sms" to true,
                      "smsOrigin" to displayOrigin,
                      "text" to text,
                      "code" to code,
                  )
            } catch (e: Throwable) {
              AppLogger.e(TAG, "SMS too large to check, skipping it...", e)
              return
            }
            if (ignored == false) {
              synchronized(DETECTION_LOCK) {
                recentDetectedMessageHolder.message =
                    RecentDetectedMessage(
                        messageBody.substring(0, minOf(messageBody.length, 25)),
                        System.currentTimeMillis(),
                    )
              }
            }
            val work = OneTimeWorkRequestBuilder<CodeDetectedWorker>().setInputData(data).build()
            WorkManager.getInstance(context).enqueue(work)
          }
        }
      }
    }
  }
}
