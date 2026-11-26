package dev.materialize.pack

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import dev.materialize.catalog.Catalog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.io.File

sealed interface InstallResult {
    data object Installed : InstallResult
    data object Cancelled : InstallResult
    /** An installed pack was signed by a key this install doesn't have. */
    data object SignatureConflict : InstallResult
    data class Failed(val message: String) : InstallResult
}

object PackInstaller {
    private const val ACTION_RESULT = "dev.materialize.action.INSTALL_RESULT"

    private val _results = MutableSharedFlow<InstallResult>(extraBufferCapacity = 8)
    val results: SharedFlow<InstallResult> = _results

    /** Android 8+ asks the user to allow each app that installs other apps. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun allowInstallsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    fun uninstallIntent(): Intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${Catalog.CUSTOM_PACKAGE}"))

    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(Catalog.CUSTOM_PACKAGE)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            setSize(apk.length())
            // After the first install, updates from the same installer can skip the prompt.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("pack.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val callback = Intent(context, InstallResultReceiver::class.java).setAction(ACTION_RESULT)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, sessionId, callback, flags).intentSender)
        }
    }

    internal fun onResult(context: Context, intent: Intent) {
        val result = when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                return
            }
            PackageInstaller.STATUS_SUCCESS -> InstallResult.Installed
            PackageInstaller.STATUS_FAILURE_ABORTED -> InstallResult.Cancelled
            PackageInstaller.STATUS_FAILURE_CONFLICT -> InstallResult.SignatureConflict
            else -> InstallResult.Failed(
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Install failed (status $status)",
            )
        }
        _results.tryEmit(result)
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = PackInstaller.onResult(context, intent)
}
