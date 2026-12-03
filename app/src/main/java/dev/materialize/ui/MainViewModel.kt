package dev.materialize.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.materialize.launcher.HomeLauncher
import dev.materialize.model.ConfigStore
import dev.materialize.model.IconConfig
import dev.materialize.pack.BuildProgress
import dev.materialize.pack.InstallResult
import dev.materialize.pack.InstalledPack
import dev.materialize.pack.PackBuilder
import dev.materialize.pack.PackInstaller
import dev.materialize.pack.ThemeHandoff
import dev.materialize.pack.ThemesApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    /** Progress (0..1) while the HyperOS theme is being painted, null otherwise. */
    private val _themeProgress = MutableStateFlow<Float?>(null)
    val themeProgress: StateFlow<Float?> = _themeProgress

    init {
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

    /** Builds the HyperOS theme and hands it to the Themes app (POCO and HyperOS launchers). */
    fun sendToThemes(dark: Boolean) {
        if (_themeProgress.value != null) return
        val app = getApplication<Application>()
        _themeProgress.value = 0f
        viewModelScope.launch {
            try {
                val mtz = builder.buildTheme(_config.value, dark) { progress ->
                    if (progress is BuildProgress.Painting) _themeProgress.value = progress.done / progress.total.toFloat()
                }
                val handoff = withContext(Dispatchers.IO) { ThemesApp.handOff(app, mtz) }
                _pack.value = PackState.Finished(
                    when (handoff) {
                        is ThemeHandoff.Opened -> "Theme sent. Tap Apply in Themes."
                        is ThemeHandoff.ImportByHand -> "Saved ${handoff.savedTo}. Import it in Themes."
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pack.value = PackState.Finished("Couldn't build the theme: ${e.message ?: e.javaClass.simpleName}")
            } finally {
                _themeProgress.value = null
            }
        }
    }

    fun awaitInstallPermission() {
        _pack.value = PackState.AwaitingInstallPermission
    }

    fun onResume() {
        refreshInstalled()
        // The user may have switched launchers while away.
        _launcher.value = HomeLauncher.current(getApplication())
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
