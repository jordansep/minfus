package eu.kanade.tachiyomi.data.updater

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.notify
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

/** Offers a way back to the app after it updates itself, since installing an update closes it. */
class AppUpdatedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (context.installerPackageName() != context.packageName) return

        // The launcher's own intent, which brings back an app that is already open as it was
        val openApp = Intent.makeMainActivity(ComponentName(context, MainActivity::class.java))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.notify(Notifications.ID_APP_UPDATED, Notifications.CHANNEL_APP_UPDATED) {
            setContentTitle(context.stringResource(MR.strings.app_updated_notification_title))
            setContentText(context.stringResource(MR.strings.app_updated_notification_text))
            setSmallIcon(R.drawable.ic_mihon)
            setContentIntent(PendingIntent.getActivity(context, 0, openApp, PendingIntent.FLAG_IMMUTABLE))
            setAutoCancel(true)
        }
    }

    private fun Context.installerPackageName(): String? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            packageManager.getInstallSourceInfo(packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstallerPackageName(packageName)
        }
    }
}
