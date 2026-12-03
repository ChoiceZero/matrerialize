package dev.materialize.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.materialize.catalog.Catalog
import dev.materialize.catalog.Shapes
import kotlin.random.Random
import dev.materialize.color.ColorResolver
import dev.materialize.color.IconScheme
import dev.materialize.color.Palettes
import dev.materialize.launcher.HomeLauncher
import dev.materialize.launcher.LauncherKind
import dev.materialize.pack.InstalledPack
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
    val themeProgress by viewModel.themeProgress.collectAsStateWithLifecycle()
    val context = LocalContext.current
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { BuildBar(look, previewDark, pack, installed, upToDate, viewModel::buildAndInstall) },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box {
        LazyColumn(
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp),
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
                ApplySteps(launcher, themeProgress) { viewModel.sendToThemes(systemDark) }
            }
        }
        // Keeps scrolled content from running under the status bar icons.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
        )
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

private fun schemeList(scheme: IconScheme): List<Int> {
    val json = PackBuilder.schemeJson(scheme)
    return List(json.length()) { json.getInt(it) }
}

@Composable
private fun BuildBar(
    look: IconLook,
    dark: Boolean,
    pack: PackState,
    installed: InstalledPack?,
    upToDate: Boolean,
    onBuild: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                DockIds.forEach { id ->
                    val app = Catalog.apps.first { it.id == id }
                    MaterialIcon(app.glyph, look.forApp(app.id), dark, Modifier.size(38.dp))
                }
            }
            val busy = pack is PackState.Painting || pack == PackState.Signing || pack == PackState.Installing
            Button(
                onClick = onBuild,
                enabled = !busy,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                modifier = Modifier.height(48.dp),
            ) {
                if (busy) {
                    val progress = (pack as? PackState.Painting)?.let { it.done / it.total.toFloat() }
                    if (progress != null) {
                        CircularProgressIndicator(progress = { progress }, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(
                        when (pack) {
                            is PackState.Painting -> "Painting ${pack.done}/${pack.total}"
                            PackState.Signing -> "Signing"
                            else -> "Installing"
                        },
                    )
                } else {
                    val (icon, label) = when {
                        installed == null -> Icons.Rounded.Download to "Install pack"
                        upToDate -> Icons.Rounded.Refresh to "Rebuild"
                        else -> Icons.Rounded.Sync to "Update pack"
                    }
                    Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(label)
                }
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
private fun ApplySteps(launcher: HomeLauncher, themeProgress: Float?, onSendToThemes: () -> Unit) {
    val name = launcher.label ?: "your launcher"
    val pick = "Pick Materialize Custom for these settings, or Materialize for icons that follow " +
        "your wallpaper on their own."
    val (title, steps) = when (launcher.kind) {
        LauncherKind.Xiaomi -> "Apply it in $name" to listOf(
            "$name doesn't read icon pack apps, only themes. Tap Send to Themes to turn these " +
                "settings into a theme with just icons.",
            "In Themes, tap Apply. If Themes opens on its home page instead, import Materialize.mtz " +
                "from Downloads.",
            "After you change settings, send it again. Apps Materialize doesn't cover keep the " +
                "current theme's icons.",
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
            FilledTonalButton(
                onClick = onSendToThemes,
                enabled = themeProgress == null,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                modifier = Modifier.padding(top = 16.dp).height(48.dp),
            ) {
                if (themeProgress != null) {
                    CircularProgressIndicator(progress = { themeProgress }, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                }
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Send to Themes")
            }
        }
    }
}
