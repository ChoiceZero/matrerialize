package dev.materialize.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.materialize.keep.ThemeKeeper
import dev.materialize.launcher.HomeLauncher
import dev.materialize.launcher.LauncherApply
import dev.materialize.launcher.LauncherOnPhone
import dev.materialize.launcher.LauncherKind
import dev.materialize.model.ConfigStore
import dev.materialize.model.IconConfig
import dev.materialize.pack.BuildProgress
import dev.materialize.pack.InstallResult
import dev.materialize.pack.InstalledPack
import dev.materialize.pack.PackBuilder
import dev.materialize.pack.PackInstaller
import dev.materialize.pack.ApplyMethod
import dev.materialize.pack.SavedTheme
import dev.materialize.pack.message
import dev.materialize.pack.ThemeHandoff
import dev.materialize.pack.ThemesApp
import dev.materialize.pack.ThemesState
import dev.materialize.system.KeepAlive
import dev.materialize.system.ShellCommands
import dev.materialize.system.ShellResult
import dev.materialize.system.ShizukuBridge
import dev.materialize.system.ShizukuState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface PackState {
    data object Idle : PackState
    data class Painting(val done: Int, val total: Int) : PackState
    data object Signing : PackState
    /** Handed to the system installer; it may show its own confirmation. */
    data object Installing : PackState
    data object NeedsInstallPermission : PackState
    /** The user went to settings to allow installs; build when they come back. */
    data object AwaitingInstallPermission : PackState
    data object SignatureConflict : PackState
    data class Finished(val message: String) : PackState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ConfigStore(application)
    private val builder = PackBuilder(application)

    private val _config = MutableStateFlow(store.load())
    val config: StateFlow<IconConfig> = _config

    private val _pack = MutableStateFlow<PackState>(PackState.Idle)
    val pack: StateFlow<PackState> = _pack

    private val _installed = MutableStateFlow<InstalledPack?>(null)
    val installed: StateFlow<InstalledPack?> = _installed

    private val _launcher = MutableStateFlow(HomeLauncher.current(application))
    val launcher: StateFlow<HomeLauncher> = _launcher

    private val _launchers = MutableStateFlow(LauncherApply.onPhone(application))
    /** The third-party launchers the pack can be applied to, installed ones first. */
    val launchers: StateFlow<List<LauncherOnPhone>> = _launchers

    /** Progress (0..1) while the HyperOS theme is being painted, null otherwise. */
    private val _themeProgress = MutableStateFlow<Float?>(null)
    val themeProgress: StateFlow<Float?> = _themeProgress

    private val _themes = MutableStateFlow(ThemesApp.state(application))
    /** Whether the Themes app can take a theme (POCO and HyperOS launchers). */
    val themes: StateFlow<ThemesState> = _themes

    private val _batteryOk = MutableStateFlow(KeepAlive.ignoresBatteryOptimizations(application))
    val batteryOk: StateFlow<Boolean> = _batteryOk

    val keeperRunning: StateFlow<Boolean> = ThemeKeeper.running
    val keeperLastBlocked: StateFlow<Long?> = ThemeKeeper.lastBlocked
    val shizuku: StateFlow<ShizukuState> = ShizukuBridge.state

    private val _savedThemeAt = MutableStateFlow(SavedTheme.sentAt(application))
    /** When the theme that Reapply sends was last sent, or null if there is none yet. */
    val savedThemeAt: StateFlow<Long?> = _savedThemeAt

    /** A Shizuku command is running. */
    private val _shellBusy = MutableStateFlow(false)
    val shellBusy: StateFlow<Boolean> = _shellBusy

    init {
        ThemeKeeper.loadLastBlocked(application)
        ShizukuBridge.watch(application)
        // Back on after the app was killed, if the user left it on.
        if (_launcher.value.kind == LauncherKind.Xiaomi) ThemeKeeper.restore(application)
        viewModelScope.launch {
            PackInstaller.results.collect { result ->
                _pack.value = when (result) {
                    InstallResult.Installed -> PackState.Finished(
                        "Pack installed. Choose Materialize Custom in your launcher's icon pack settings.",
                    )
                    InstallResult.Cancelled -> PackState.Finished("Install cancelled.")
                    InstallResult.SignatureConflict -> PackState.SignatureConflict
                    is InstallResult.Failed -> PackState.Finished("Install failed: ${result.message}")
                }
                refreshInstalled()
            }
        }
    }

    fun update(transform: (IconConfig) -> IconConfig) {
        _config.update(transform)
        store.save(_config.value)
    }

    fun buildAndInstall() {
        val app = getApplication<Application>()
        if (!PackInstaller.canInstall(app)) {
            _pack.value = PackState.NeedsInstallPermission
            return
        }
        viewModelScope.launch {
            try {
                val apk = builder.build(_config.value) { progress ->
                    _pack.value = when (progress) {
                        is BuildProgress.Painting -> PackState.Painting(progress.done, progress.total)
                        BuildProgress.Signing -> PackState.Signing
                    }
                }
                _pack.value = PackState.Installing
                withContext(Dispatchers.IO) { PackInstaller.install(app, apk) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pack.value = PackState.Finished("Couldn't build the pack: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    /**
     * Builds the HyperOS theme and hands it to the Themes app (POCO and HyperOS launchers), then
     * starts the keeper so the trial theme doesn't revert.
     */
    fun sendToThemes(dark: Boolean, method: ApplyMethod = ApplyMethod.Apply) = paintTheme(dark) { app, mtz ->
        val handoff = ThemesApp.handOff(app, mtz, method)
        if (handoff is ThemeHandoff.Opened) {
            SavedTheme.remember(app, method)
            ThemeKeeper.start(app)
        }
        handoff
    }

    /**
     * Builds the HyperOS theme, saves it to Downloads and opens that file, so the user applies it
     * with the app they pick. Works without the Themes entry point [sendToThemes] needs.
     */
    fun downloadTheme(dark: Boolean) = paintTheme(dark) { app, mtz -> ThemesApp.download(app, mtz) }

    private fun paintTheme(dark: Boolean, deliver: (Application, File) -> ThemeHandoff) {
        if (_themeProgress.value != null) return
        val app = getApplication<Application>()
        _themeProgress.value = 0f
        viewModelScope.launch {
            try {
                val mtz = builder.buildTheme(_config.value, dark) { progress ->
                    if (progress is BuildProgress.Painting) _themeProgress.value = progress.done / progress.total.toFloat()
                }
                val handoff = withContext(Dispatchers.IO) { deliver(app, mtz) }
                _themes.value = ThemesApp.state(app)
                _savedThemeAt.value = SavedTheme.sentAt(app)
                _pack.value = PackState.Finished(handoff.message(reapplied = false))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pack.value = PackState.Finished("Couldn't build the theme: ${e.message ?: e.javaClass.simpleName}")
            } finally {
                _themeProgress.value = null
            }
        }
    }

    /** Sends the last theme again without repainting it, and turns Keep theme back on. */
    fun reapplyTheme() {
        if (_themeProgress.value != null) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val handoff = try {
                withContext(Dispatchers.IO) { SavedTheme.reapply(app) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pack.value = PackState.Finished("Couldn't reapply the theme: ${e.message ?: e.javaClass.simpleName}")
                return@launch
            }
            _themes.value = ThemesApp.state(app)
            _savedThemeAt.value = SavedTheme.sentAt(app)
            _pack.value = PackState.Finished(handoff?.message(reapplied = true) ?: "Send the theme to Themes first.")
        }
    }

    fun setKeeper(on: Boolean) {
        val app = getApplication<Application>()
        if (on) ThemeKeeper.start(app) else ThemeKeeper.stop(app)
    }

    fun requestShizuku() = ShizukuBridge.requestPermission()

    /** Through Shizuku: battery optimization, background running and Autostart, in one go. */
    fun keepAliveWithShizuku() {
        val pkg = getApplication<Application>().packageName
        shell {
            val result = ShizukuBridge.runAll(ShellCommands.keepAlive(pkg))
            when {
                !result.ok -> failure(result)
                ShizukuBridge.run(ShellCommands.autostart(pkg)).ok -> "Battery, background and Autostart set up through Shizuku."
                else -> "Battery and background set up through Shizuku. Turn on Autostart by hand."
            }
        }
    }

    /** Through Shizuku: rolls Themes back to its factory version, which reopens the entry point. */
    fun uninstallThemesUpdates() = shell {
        val result = ShizukuBridge.runAll(ShellCommands.uninstallThemesUpdates)
        if (result.ok) "Themes updates uninstalled. Send the theme again." else failure(result)
    }

    /** The first line of a failed command's output: shell errors come with long stack traces. */
    private fun failure(result: ShellResult): String =
        "Shizuku: " + (result.output.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "command failed")

    private fun shell(work: suspend () -> String) {
        if (_shellBusy.value) return
        _shellBusy.value = true
        viewModelScope.launch {
            val message = work()
            val app = getApplication<Application>()
            _themes.value = ThemesApp.state(app)
            _batteryOk.value = KeepAlive.ignoresBatteryOptimizations(app)
            _shellBusy.value = false
            _pack.value = PackState.Finished(message)
        }
    }

    fun awaitInstallPermission() {
        _pack.value = PackState.AwaitingInstallPermission
    }

    fun onResume() {
        refreshInstalled()
        // The user may have switched launchers while away.
        val app = getApplication<Application>()
        _launcher.value = HomeLauncher.current(app)
        _launchers.value = LauncherApply.onPhone(app)
        // Themes may have been updated (or rolled back), or battery settings changed, meanwhile.
        _themes.value = ThemesApp.state(app)
        _batteryOk.value = KeepAlive.ignoresBatteryOptimizations(app)
        // The notification's Reapply may have sent the theme while the app was away.
        _savedThemeAt.value = SavedTheme.sentAt(app)
        ShizukuBridge.refresh(app)
        if (_pack.value == PackState.AwaitingInstallPermission) {
            if (PackInstaller.canInstall(getApplication())) buildAndInstall() else dismiss()
        }
    }

    fun dismiss() {
        _pack.value = PackState.Idle
    }

    fun refreshInstalled() {
        viewModelScope.launch {
            _installed.value = withContext(Dispatchers.IO) {
                runCatching { InstalledPack.read(getApplication(), SAMPLE_IDS) }.getOrNull()
            }
        }
    }

    companion object {
        val SAMPLE_IDS = listOf("phone", "messages", "chrome", "camera", "photos", "settings")
    }
}
