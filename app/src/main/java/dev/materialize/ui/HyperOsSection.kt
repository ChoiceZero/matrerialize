package dev.materialize.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.materialize.pack.ThemesState
import dev.materialize.system.ShizukuState
import java.text.DateFormat
import java.util.Date

/** What the HyperOS section shows; the screen reads it from the view model. */
data class HyperOsStatus(
    val themes: ThemesState,
    val keeperOn: Boolean,
    val lastBlocked: Long?,
    val batteryOk: Boolean,
    val shizuku: ShizukuState,
    val shellBusy: Boolean,
)

class HyperOsActions(
    val onKeeper: (Boolean) -> Unit,
    val onBattery: () -> Unit,
    val onAutostart: () -> Unit,
    val onShizuku: () -> Unit,
    val onShizukuKeepAlive: () -> Unit,
    val onUninstallThemesUpdates: () -> Unit,
)

/**
 * POCO Launcher and the HyperOS launcher: keeping the trial theme applied, keeping HyperOS from
 * killing the service that does it, and getting the Themes app's entry point back after an update.
 */
@Composable
fun HyperOsSection(status: HyperOsStatus, actions: HyperOsActions) {
    Column(Modifier.padding(top = 20.dp)) {
        ThemesUpdateCard(status, actions)
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(vertical = 8.dp),
        ) {
            KeeperSwitch(status, actions.onKeeper)
            HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            Text(
                "So HyperOS doesn't stop it",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
            )
            BatteryRow(status, actions.onBattery)
            SetupRow(
                icon = Icons.Rounded.PlayCircle,
                title = "Autostart",
                body = "Lets Materialize start the keeper again after a reboot. Find Materialize " +
                    "in the list and turn it on.",
                action = "Open",
                onAction = actions.onAutostart,
            )
            ShizukuRow(status, actions)
        }
    }
}

@Composable
private fun KeeperSwitch(status: HyperOsStatus, onChange: (Boolean) -> Unit) {
    val body = when {
        !status.keeperOn -> "HyperOS treats themes sent this way as trials and switches back to " +
            "the default after a while. Turn this on so Materialize stops that."
        status.lastBlocked != null -> "Active, with a notification while it runs. It last stopped a " +
            "switch back at " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(status.lastBlocked)) + "."
        else -> "Active, with a notification while it runs. Your theme stays until you turn this off."
    }
    ListItem(
        headlineContent = { Text("Keep theme") },
        supportingContent = { Text(body) },
        trailingContent = { Switch(checked = status.keeperOn, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .toggleable(value = status.keeperOn, role = Role.Switch, onValueChange = onChange),
    )
}

@Composable
private fun BatteryRow(status: HyperOsStatus, onAllow: () -> Unit) {
    if (status.batteryOk) {
        SetupRow(
            icon = Icons.Rounded.CheckCircle,
            title = "No battery restrictions",
            body = "Battery optimization is off for Materialize.",
        )
    } else {
        SetupRow(
            icon = Icons.Rounded.BatteryFull,
            title = "Battery",
            body = "Battery optimization may stop the keeper. Allow Materialize to run in the background.",
            action = "Allow",
            onAction = onAllow,
        )
    }
}

@Composable
private fun ShizukuRow(status: HyperOsStatus, actions: HyperOsActions) {
    val (body, action, onAction) = when (status.shizuku) {
        ShizukuState.NotInstalled -> Triple(
            "Optional. With Shizuku, Materialize sets up battery and Autostart for you and can " +
                "uninstall Themes updates.",
            null, null,
        )
        ShizukuState.NotRunning -> Triple("Installed but not running. Start it, then come back.", "Open", actions.onShizuku)
        ShizukuState.NeedsPermission -> Triple("Running. Allow Materialize to use it.", "Allow", actions.onShizuku)
        ShizukuState.Ready -> Triple(
            "Connected. Set up battery and Autostart in one tap.",
            if (status.shellBusy) "Working…" else "Set up",
            actions.onShizukuKeepAlive.takeUnless { status.shellBusy },
        )
    }
    SetupRow(icon = Icons.Rounded.Terminal, title = "Shizuku", body = body, action = action, onAction = onAction)
}

/**
 * Store updates of the Themes app tend to close the entry point the theme goes through, and
 * uninstalling those updates usually opens it again.
 */
@Composable
private fun ThemesUpdateCard(status: HyperOsStatus, actions: HyperOsActions) {
    val themes = status.themes
    val (title, body) = when {
        themes is ThemesState.Closed && themes.updated -> "Themes is blocking Materialize" to
            "A Themes update closed the way in. Uninstall its updates to get it back, then send " +
            "the theme again."
        themes is ThemesState.Closed -> "Themes is blocking Materialize" to
            "This version of Themes doesn't take themes from other apps."
        themes is ThemesState.Open && themes.updated -> "Themes was updated" to
            "Store updates of Themes can close the way in. If Themes stops opening your theme, " +
            "uninstall its updates and send it again."
        else -> return
    }
    val blocked = themes is ThemesState.Closed
    val shizukuReady = status.shizuku == ShizukuState.Ready
    Column(
        Modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (blocked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(20.dp),
    ) {
        val content = if (blocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
        Row {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = content,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Text(body, style = MaterialTheme.typography.bodyMedium, color = content, modifier = Modifier.padding(top = 6.dp))
        if (!shizukuReady && themes.updated()) {
            Text(
                "On the Themes app page, tap ⋮, then Uninstall updates. If they come back, turn " +
                    "off automatic updates for Themes in GetApps.",
                style = MaterialTheme.typography.bodySmall,
                color = content,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (themes.updated()) {
            FilledTonalButton(
                onClick = actions.onUninstallThemesUpdates,
                enabled = !status.shellBusy,
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Text(if (shizukuReady) "Uninstall Themes updates" else "Open Themes app info")
            }
        }
    }
}

private fun ThemesState.updated(): Boolean = when (this) {
    is ThemesState.Open -> updated
    is ThemesState.Closed -> updated
    ThemesState.Missing -> false
}

@Composable
private fun SetupRow(
    icon: ImageVector,
    title: String,
    body: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        headlineContent = { Text(title) },
        supportingContent = { Text(body) },
        trailingContent = if (action != null) {
            { TextButton(onClick = { onAction?.invoke() }, enabled = onAction != null) { Text(action) } }
        } else {
            null
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}
