package dev.materialize.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.materialize.catalog.Catalog
import dev.materialize.catalog.Shapes
import kotlin.random.Random
import dev.materialize.color.ColorResolver
import dev.materialize.color.IconScheme
import dev.materialize.color.Palettes
import dev.materialize.launcher.ApplyOutcome
import dev.materialize.launcher.HomeLauncher
import dev.materialize.launcher.LauncherApply
import dev.materialize.launcher.LauncherOnPhone
import dev.materialize.launcher.LauncherKind
import dev.materialize.pack.ApplyMethod
import dev.materialize.pack.InstalledPack
import dev.materialize.pack.ThemesApp
import dev.materialize.system.KeepAlive
import dev.materialize.system.ShizukuBridge
import dev.materialize.system.ShizukuState
import dev.materialize.pack.PackBuilder
import dev.materialize.pack.PackInstaller
import java.text.DateFormat
import java.util.Date

@Composable
fun MainScreen(viewModel: MainViewModel, palettes: Palettes, systemDark: Boolean) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val pack by viewModel.pack.collectAsStateWithLifecycle()
    val installed by viewModel.installed.collectAsStateWithLifecycle()
    val launcher by viewModel.launcher.collectAsStateWithLifecycle()
    val launchers by viewModel.launchers.collectAsStateWithLifecycle()
    val themeProgress by viewModel.themeProgress.collectAsStateWithLifecycle()
    val themes by viewModel.themes.collectAsStateWithLifecycle()
    val keeperOn by viewModel.keeperRunning.collectAsStateWithLifecycle()
    val lastBlocked by viewModel.keeperLastBlocked.collectAsStateWithLifecycle()
    val batteryOk by viewModel.batteryOk.collectAsStateWithLifecycle()
    val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
    val shellBusy by viewModel.shellBusy.collectAsStateWithLifecycle()
    val savedThemeAt by viewModel.savedThemeAt.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // The keeper's notification is how the user knows Materialize is active, so ask for the
    // notification permission (Android 13+) before the first thing that starts it.
    var afterNotificationPrompt by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPrompt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        afterNotificationPrompt?.invoke()
        afterNotificationPrompt = null
    }
    val withNotifications: (() -> Unit) -> Unit = { then ->
        val missing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (missing) {
            afterNotificationPrompt = then
            notificationPrompt.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            then()
        }
    }
    val sendToThemes: (ApplyMethod) -> Unit = { method ->
        withNotifications { viewModel.sendToThemes(systemDark, method) }
    }
    val hyperOsActions = remember(viewModel, context) {
        HyperOsActions(
            onKeeper = { on -> if (on) withNotifications { viewModel.setKeeper(true) } else viewModel.setKeeper(false) },
            onBattery = { context.tryStart(KeepAlive.batteryIntent(context)) },
            onAutostart = { context.tryStart(KeepAlive.autostartIntent(context)) },
            onShizuku = {
                if (ShizukuBridge.state.value == ShizukuState.NeedsPermission) {
                    viewModel.requestShizuku()
                } else {
                    ShizukuBridge.openShizuku(context)
                }
            },
            onShizukuKeepAlive = viewModel::keepAliveWithShizuku,
            onUninstallThemesUpdates = {
                if (ShizukuBridge.state.value == ShizukuState.Ready) {
                    viewModel.uninstallThemesUpdates()
                } else {
                    context.tryStart(ThemesApp.detailsIntent())
                }
            },
        )
    }
    val snackbar = remember { SnackbarHostState() }
    var previewDark by remember(systemDark) { mutableStateOf(systemDark) }

    val scheme = remember(palettes, config.style) { ColorResolver.scheme(palettes, config.style) }
    val look = IconLook.of(config, scheme)
    val upToDate = installed?.let { it.config == config && it.colors == schemeList(scheme) } ?: false

    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    LaunchedEffect(pack) {
        val finished = pack as? PackState.Finished ?: return@LaunchedEffect
        snackbar.showSnackbar(finished.message)
        viewModel.dismiss()
    }

    var tab by rememberSaveable { mutableStateOf(Tab.Customize) }
    // Hoisted so the editor keeps its scroll position while the Icons tab is open.
    val customizeList = rememberLazyListState()
    BackHandler(enabled = tab != Tab.Customize) { tab = Tab.Customize }

    // Content scrolls under the floating toolbar, so both tabs leave room for it at the end.
    val toolbarSpace = FloatingToolbarDefaults.ContainerSize + FloatingToolbarDefaults.ScreenOffset * 2
    val bottomSpace = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + toolbarSpace

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding().padding(bottom = toolbarSpace)) },
        contentWindowInsets = WindowInsets(0),
    ) { _ ->
        Box(Modifier.fillMaxSize()) {
        if (tab == Tab.Collection) {
            IconsScreen(look, previewDark, PaddingValues(bottom = bottomSpace))
        } else LazyColumn(
            state = customizeList,
            contentPadding = PaddingValues(bottom = bottomSpace + 8.dp),
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 20.dp)) {
                    Text(
                        "Materialize",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Material You icons for your launcher",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            item {
                PreviewStage(look, palettes, previewDark, { previewDark = it }, Modifier.padding(horizontal = 12.dp))
            }
            item {
                SectionTitle("Shape")
                ShapePicker(look, previewDark, config.shapeId) { id -> viewModel.update { it.copy(shapeId = id, mixSeed = if (id == Shapes.MIX) Random.nextInt() else it.mixSeed) } }
            }
            item {
                SectionTitle("Colors")
                ColorControls(config, palettes, viewModel::update)
            }
            item {
                SectionTitle("Style")
                StylePicker(palettes, look, previewDark, config.style) { s -> viewModel.update { it.copy(style = s) } }
            }
            item {
                SectionTitle("Size")
                SizeControls(config, viewModel::update)
                Spacer(Modifier.height(8.dp))
                DarkModeToggle(config.followDarkMode) { on -> viewModel.update { it.copy(followDarkMode = on) } }
            }
            item {
                SectionTitle("Your pack")
                PackStatus(installed, upToDate)
                ApplySteps(
                    launcher,
                    themeProgress,
                    savedThemeAt,
                    onSendToThemes = sendToThemes,
                    onReapply = { withNotifications { viewModel.reapplyTheme() } },
                    onDownload = { viewModel.downloadTheme(systemDark) },
                )
                if (launcher.kind == LauncherKind.Xiaomi) {
                    HyperOsSection(
                        HyperOsStatus(themes, keeperOn, lastBlocked, batteryOk, shizuku, shellBusy),
                        hyperOsActions,
                    )
                }
            }
            item {
                // The custom pack once it's installed, otherwise the one that follows the wallpaper.
                val (pack, packName) = if (installed != null) {
                    Catalog.CUSTOM_PACKAGE to "Materialize Custom"
                } else {
                    Catalog.DYNAMIC_PACKAGE to "Materialize"
                }
                SectionTitle("Apply to a launcher")
                LauncherGrid(launchers, packName) { on -> context.applyTo(on, pack, packName) }
            }
        }
        // Keeps scrolled content from running under the status bar icons.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
        )
        NavToolbar(
            tab,
            onSelect = { tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = FloatingToolbarDefaults.ScreenOffset),
        ) {
            BuildButton(pack, installed, upToDate, viewModel::buildAndInstall)
        }
        }
    }

    when (pack) {
        PackState.NeedsInstallPermission -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text("Allow Materialize to install your pack") },
            text = {
                Text(
                    "Android asks once before an app can install other apps. Turn on " +
                        "\"Allow from this source\" and come back; the pack builds right away.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.awaitInstallPermission()
                    context.startActivity(PackInstaller.allowInstallsIntent(context))
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismiss) { Text("Not now") } },
        )
        PackState.SignatureConflict -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text("Remove the old custom pack") },
            text = {
                Text(
                    "The installed Materialize Custom was signed by an earlier install of this app, " +
                        "so Android won't update it. Uninstall it, then build the pack again.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismiss()
                    context.startActivity(PackInstaller.uninstallIntent())
                }) { Text("Uninstall") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismiss) { Text("Cancel") } },
        )
        else -> Unit
    }
}

/** Opens a system screen; some ROMs leave out the ones HyperOS and AOSP usually have. */
private fun Context.tryStart(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "This phone doesn't have that settings page.", Toast.LENGTH_SHORT).show()
    }
}

private fun Context.applyTo(on: LauncherOnPhone, pack: String, packName: String) {
    val name = on.launcher.name
    val (message, length) = when (LauncherApply.apply(this, on, pack)) {
        ApplyOutcome.Sent -> "Sent $packName to $name." to Toast.LENGTH_SHORT
        ApplyOutcome.OpenedSettings ->
            "In $name's settings, open Icon pack and pick $packName." to
                Toast.LENGTH_LONG
        ApplyOutcome.Failed -> "Couldn't open $name." to Toast.LENGTH_SHORT
    }
    Toast.makeText(this, message, length).show()
}

private fun schemeList(scheme: IconScheme): List<Int> {
    val json = PackBuilder.schemeJson(scheme)
    return List(json.length()) { json.getInt(it) }
}

/** The app's two places: the editor and the full icon collection. */
private enum class Tab(val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    Customize("Customize", Icons.Rounded.Palette, Icons.Outlined.Palette),
    Collection("Icons", Icons.Rounded.GridView, Icons.Outlined.GridView),
}

/**
 * A floating pill that switches tabs: the open tab shows its name, the other only its icon.
 * [fab] sits beside it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavToolbar(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
    fab: @Composable () -> Unit,
) {
    HorizontalFloatingToolbar(
        expanded = true,
        floatingActionButton = fab,
        modifier = modifier.selectableGroup(),
    ) {
        Tab.entries.forEach { tab -> NavToolbarItem(tab, tab == selected) { onSelect(tab) } }
    }
}

@Composable
private fun NavToolbarItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, label = "tabContainer",
    )
    val content by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tabContent",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(container)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = tab.label }
            .animateContentSize()
            .padding(horizontal = 16.dp),
    ) {
        Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null, tint = content)
        if (selected) {
            Text(
                tab.label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** Builds and installs the pack; its icon says whether that's a first install, an update or a rebuild. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BuildButton(pack: PackState, installed: InstalledPack?, upToDate: Boolean, onBuild: () -> Unit) {
    val busy = pack is PackState.Painting || pack == PackState.Signing || pack == PackState.Installing
    val (icon, label) = when {
        busy -> null to when (pack) {
            is PackState.Painting -> "Painting ${pack.done} of ${pack.total}"
            PackState.Signing -> "Signing"
            else -> "Installing"
        }
        installed == null -> Icons.Rounded.Download to "Install pack"
        upToDate -> Icons.Rounded.Refresh to "Rebuild pack"
        else -> Icons.Rounded.Sync to "Update pack"
    }
    FloatingToolbarDefaults.StandardFloatingActionButton(
        onClick = { if (!busy) onBuild() },
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null)
        } else {
            val progress = (pack as? PackState.Painting)?.let { it.done / it.total.toFloat() }
            if (progress != null) {
                CircularProgressIndicator(progress = { progress }, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
            } else {
                CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun PackStatus(installed: InstalledPack?, upToDate: Boolean) {
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(20.dp),
    ) {
        val (title, body) = when {
            installed == null -> "Not installed yet" to
                "Build the pack to use these settings in your launcher. It installs as a separate " +
                "app called Materialize Custom."
            upToDate -> "Up to date" to "Built ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(installed.updatedAt))}."
            else -> "Changes not applied" to "Your launcher still shows the previous look. Update the pack to apply it."
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (installed != null && installed.sample.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
                installed.sample.forEach { bitmap ->
                    Image(bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
                }
            }
            Text(
                "Read from the installed pack, the way your launcher reads it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** Setup steps for the launcher the home button opens: each kind takes icons differently. */
@Composable
private fun ApplySteps(
    launcher: HomeLauncher,
    themeProgress: Float?,
    savedThemeAt: Long?,
    onSendToThemes: (ApplyMethod) -> Unit,
    onReapply: () -> Unit,
    onDownload: () -> Unit,
) {
    val name = launcher.label ?: "your launcher"
    val pick = "Pick Materialize Custom for these settings, or Materialize for icons that follow " +
        "your wallpaper on their own."
    val (title, steps) = when (launcher.kind) {
        LauncherKind.Xiaomi -> "Apply it in $name" to listOf(
            "$name doesn't read icon pack apps, only themes, and outside China the Themes app " +
                "can't import files. Tap Send to Themes: Materialize hands it an icons-only " +
                "theme the way MTZ Tester does.",
            "If Themes asks, tap Apply. Apps Materialize doesn't cover keep the current theme's icons.",
            "Leave Keep theme on (below). HyperOS treats the theme as a trial and would switch " +
                "back to the default after a while.",
            "After you change settings, send it again. If the theme switched back, or you " +
                "turned Keep theme off, tap Reapply to bring your last theme back.",
            "Didn't apply? Try the other way, or tap Download .mtz to save the theme and open " +
                "it yourself with Themes or MTZ Tester.",
        )
        LauncherKind.Samsung -> "Apply it in $name" to listOf(
            "One UI takes icon packs through Theme Park. Install Good Lock from the Galaxy Store, " +
                "then add Theme Park from it.",
            "In Theme Park, open Icon, tap Create new, then Icon pack.",
            "$pick Then tap Apply.",
        )
        LauncherKind.Unsupported -> "$name doesn't take icon packs" to listOf(
            "Switch to a launcher that does, such as Lawnchair, Nova or Smart Launcher. Set it " +
                "as your home app in Settings.",
            "Open its settings and find Icon pack (sometimes under Home screen or Appearance).",
            pick,
        )
        LauncherKind.IconPack, LauncherKind.Unknown -> "Apply it in $name" to listOf(
            "Long-press an empty spot on the home screen and open the launcher's settings. On " +
                "ColorOS and OxygenOS, use Settings, then Wallpapers & style.",
            "Open Icon pack. Depending on the launcher it's under Home screen, Icons, Icon style " +
                "or Appearance.",
            pick,
        )
    }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        steps.forEachIndexed { index, step ->
            Row(Modifier.padding(top = 12.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    step,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 3.dp),
                )
            }
        }
        if (launcher.kind == LauncherKind.Xiaomi) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
                FilledTonalButton(
                    onClick = { onSendToThemes(ApplyMethod.Apply) },
                    enabled = themeProgress == null,
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                    modifier = Modifier.height(48.dp),
                ) {
                    if (themeProgress != null) {
                        CircularProgressIndicator(progress = { themeProgress }, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    }
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Send to Themes")
                }
                // Sends the last theme again, without repainting: after Themes switched back, after
                // Keep theme was turned off, or just to reload it.
                OutlinedButton(
                    onClick = onReapply,
                    enabled = themeProgress == null && savedThemeAt != null,
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Reapply")
                }
            }
            Text(
                if (savedThemeAt == null) {
                    "Reapply turns on once you've sent a theme."
                } else {
                    "Reapply sends the theme from " +
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(savedThemeAt)) +
                        " again and turns Keep theme back on."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
            )
            FlowRow(Modifier.padding(top = 4.dp)) {
                // MTZ Tester's other way in, for Themes versions that ignore the default one.
                TextButton(onClick = { onSendToThemes(ApplyMethod.Legacy) }, enabled = themeProgress == null) {
                    Text("Try the other way")
                }
                // The theme as a file in Downloads, opened in the app the user picks to apply it.
                TextButton(
                    onClick = onDownload,
                    enabled = themeProgress == null,
                    contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Download .mtz")
                }
            }
        }
    }
}
