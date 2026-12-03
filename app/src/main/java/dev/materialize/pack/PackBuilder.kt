package dev.materialize.pack

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import dev.materialize.catalog.Catalog
import dev.materialize.catalog.Shapes
import dev.materialize.color.ColorResolver
import dev.materialize.color.IconScheme
import dev.materialize.model.IconConfig
import dev.materialize.render.IconRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

sealed interface BuildProgress {
    data class Painting(val done: Int, val total: Int) : BuildProgress
    data object Signing : BuildProgress
}

/** Builds the signed "Materialize Custom" APK for a configuration. */
class PackBuilder(private val context: Context) {
    private val renderer = IconRenderer(context)

    suspend fun build(config: IconConfig, onProgress: (BuildProgress) -> Unit): File =
        withContext(Dispatchers.Default) {
            val dir = File(context.cacheDir, "pack").apply { mkdirs() }
            val template = File(dir, "template.apk")
            context.assets.open(TEMPLATE_ASSET).use { input ->
                template.outputStream().use { input.copyTo(it) }
            }

            val scheme = ColorResolver.scheme(ColorResolver.palettes(context, config), config.style)
            val apps = Catalog.apps.associateBy { it.id }
            val slots = PackAssembler.iconSlots(template)
            val painted = HashMap<Pair<String, Boolean>, ByteArray>()
            var done = 0

            val unsigned = File(dir, "unsigned.apk")
            PackAssembler.assemble(
                template = template,
                output = unsigned,
                versionCode = nextVersionCode(installedVersionCode()),
                extraEntries = mapOf(PackAssembler.CONFIG_ENTRY to stamp(config, scheme).toByteArray()),
            ) { slot ->
                val app = checkNotNull(apps[slot.iconId]) { "template has an unknown icon: ${slot.iconId}" }
                val dark = slot.night && config.followDarkMode
                painted.getOrPut(app.id to dark) {
                    val shape = Shapes.forApp(config.shapeId, config.mixSeed, app.id)
                    renderer.renderPng(app, shape, scheme.pick(dark), config.shapeScale, config.glyphScale)
                }.also { onProgress(BuildProgress.Painting(++done, slots.size)) }
            }

            onProgress(BuildProgress.Signing)
            val signed = File(dir, "materialize-custom.apk")
            val (key, certificate) = SigningKey.load()
            PackAssembler.sign(unsigned, signed, key, certificate)
            unsigned.delete()
            template.delete()
            signed
        }

    /**
     * Builds the icons-only HyperOS theme for POCO Launcher and the HyperOS launcher. Themes have
     * no night variant, so it takes the colors for [dark] (the mode the phone is in now).
     */
    suspend fun buildTheme(config: IconConfig, dark: Boolean, onProgress: (BuildProgress) -> Unit): File =
        withContext(Dispatchers.Default) {
            val scheme = ColorResolver.scheme(ColorResolver.palettes(context, config), config.style)
            val colors = scheme.pick(dark && config.followDarkMode)
            val icons = Catalog.apps.flatMapIndexed { index, app ->
                val shape = Shapes.forApp(config.shapeId, config.mixSeed, app.id)
                val png = renderer.renderPng(app, shape, colors, config.shapeScale, config.glyphScale)
                onProgress(BuildProgress.Painting(index + 1, Catalog.apps.size))
                app.components.map { it to png }
            }
            // App storage, not the cache: SavedTheme reapplies this file later.
            SavedTheme.file(context).also { file ->
                file.parentFile?.mkdirs()
                file.outputStream().use { MtzTheme.write(it, "Materialize", icons) }
            }
        }

    private fun installedVersionCode(): Long? = try {
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(Catalog.CUSTOM_PACKAGE, 0))
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    companion object {
        const val TEMPLATE_ASSET = "pack-template.apk"

        /**
         * Minutes since 2025, and always past the installed pack, so every rebuild is a real
         * update that launchers notice (a fresh install of this app can't downgrade it either).
         */
        fun nextVersionCode(installed: Long?): Int {
            val minutes = ((System.currentTimeMillis() - EPOCH_2025_MS) / 60_000).toInt() + 2
            return maxOf(minutes.toLong(), (installed ?: 0) + 1).toInt()
        }

        /** What gets written into the pack, so the app can compare it with the current settings. */
        fun stamp(config: IconConfig, scheme: IconScheme): String = JSONObject()
            .put("config", config.toJson())
            .put("colors", schemeJson(scheme))
            .toString()

        fun schemeJson(scheme: IconScheme): JSONArray = JSONArray(
            listOf(scheme.light.background, scheme.light.foreground, scheme.dark.background, scheme.dark.foreground),
        )

        private const val EPOCH_2025_MS = 1_735_689_600_000L
    }
}
