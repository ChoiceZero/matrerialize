package dev.materialize.system

import android.content.Context
import android.content.pm.PackageManager
import dev.materialize.pack.ThemesApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

sealed interface ShizukuState {
    data object NotInstalled : ShizukuState
    /** Installed but not started (it has to be started again after every reboot). */
    data object NotRunning : ShizukuState
    data object NeedsPermission : ShizukuState
    data object Ready : ShizukuState
}

data class ShellResult(val exitCode: Int, val output: String) {
    val ok: Boolean get() = exitCode == 0
}

/**
 * Optional Shizuku support. With it, Materialize runs the shell commands a user would otherwise
 * type over adb: uninstalling Themes app updates (which close the entry point the theme goes
 * through) and keeping HyperOS from killing the keeper service.
 */
object ShizukuBridge {
    const val PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE = 7301

    private val _state = MutableStateFlow<ShizukuState>(ShizukuState.NotInstalled)
    val state: StateFlow<ShizukuState> = _state

    private var listening = false

    /** Follows Shizuku starting, stopping and answering the permission request. */
    fun watch(context: Context) {
        val app = context.applicationContext
        refresh(app)
        if (listening) return
        listening = true
        Shizuku.addBinderReceivedListenerSticky { refresh(app) }
        Shizuku.addBinderDeadListener { refresh(app) }
        Shizuku.addRequestPermissionResultListener { _, _ -> refresh(app) }
    }

    fun refresh(context: Context) {
        _state.value = when {
            !isInstalled(context) -> ShizukuState.NotInstalled
            !Shizuku.pingBinder() || Shizuku.isPreV11() -> ShizukuState.NotRunning
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> ShizukuState.NeedsPermission
            else -> ShizukuState.Ready
        }
    }

    fun requestPermission() {
        if (Shizuku.pingBinder()) Shizuku.requestPermission(REQUEST_CODE)
    }

    fun openShizuku(context: Context) {
        context.packageManager.getLaunchIntentForPackage(PACKAGE)?.let { context.startActivity(it) }
    }

    private fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Runs [command] as Shizuku's user (shell, or root). */
    suspend fun run(command: List<String>): ShellResult = withContext(Dispatchers.IO) {
        if (_state.value != ShizukuState.Ready) return@withContext ShellResult(-1, "Shizuku isn't ready")
        try {
            val process = newProcess.invoke(null, command.toTypedArray(), null, null) as Process
            val output = process.inputStream.bufferedReader().readText() + process.errorStream.bufferedReader().readText()
            ShellResult(process.waitFor(), output.trim())
        } catch (e: Exception) {
            ShellResult(-1, (e.cause ?: e).message ?: e.javaClass.simpleName)
        }
    }

    /** Runs each command in turn; the result of the last one, or of the first that failed. */
    suspend fun runAll(commands: List<List<String>>): ShellResult {
        var last = ShellResult(0, "")
        for (command in commands) {
            last = run(command)
            if (!last.ok) return last
        }
        return last
    }

    // Shizuku 13 made newProcess private in favor of user services; for a few one-off shell
    // commands it is still the simplest way, and theme tools use it the same way.
    private val newProcess by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
        ).apply { isAccessible = true }
    }
}

/** The shell commands Materialize runs through Shizuku. */
object ShellCommands {
    /** Rolls the Themes app back to the version the phone shipped with, reopening its entry point. */
    val uninstallThemesUpdates: List<List<String>> =
        listOf(listOf("pm", "uninstall-system-updates", ThemesApp.PACKAGE))

    /**
     * Lets [packageName] run in the background: off the battery optimization list and allowed to
     * run in the background. Plain Android commands, so a failure is a real error.
     */
    fun keepAlive(packageName: String): List<List<String>> = listOf(
        listOf("cmd", "deviceidle", "whitelist", "+$packageName"),
        listOf("cmd", "appops", "set", packageName, "RUN_ANY_IN_BACKGROUND", "allow"),
    )

    /**
     * HyperOS's Autostart switch, which is app op 10008. Other Androids reject the op, and HyperOS
     * builds may too, so this one is best-effort.
     */
    fun autostart(packageName: String): List<String> =
        listOf("cmd", "appops", "set", packageName, MIUI_AUTOSTART_OP, "allow")

    const val MIUI_AUTOSTART_OP = "10008"
}
