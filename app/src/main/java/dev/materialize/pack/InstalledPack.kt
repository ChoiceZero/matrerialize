package dev.materialize.pack

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import dev.materialize.catalog.Catalog
import dev.materialize.model.IconConfig
import org.json.JSONObject

/** The custom pack as installed on the device, read the way a launcher reads it. */
data class InstalledPack(
    val versionCode: Long,
    val updatedAt: Long,
    val config: IconConfig?,
    /** Light background/foreground, dark background/foreground baked into the pack. */
    val colors: List<Int>,
    /** A few icons loaded from the pack's own resources. */
    val sample: List<Bitmap>,
) {
    companion object {
        fun read(context: Context, sampleIds: List<String>): InstalledPack? {
            val pm = context.packageManager
            val info = try {
                pm.getPackageInfo(Catalog.CUSTOM_PACKAGE, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                return null
            }
            val stamp = runCatching {
                context.createPackageContext(Catalog.CUSTOM_PACKAGE, 0).assets
                    .open(PackAssembler.CONFIG_ASSET).use { JSONObject(it.reader().readText()) }
            }.getOrNull()
            val resources = pm.getResourcesForApplication(Catalog.CUSTOM_PACKAGE)
            val sample = sampleIds.mapNotNull { id ->
                @Suppress("DiscouragedApi")
                val resId = resources.getIdentifier(id, "drawable", Catalog.CUSTOM_PACKAGE)
                if (resId == 0) null
                else ResourcesCompat.getDrawable(resources, resId, null)?.toBitmap(SAMPLE_PX, SAMPLE_PX)
            }
            return InstalledPack(
                versionCode = PackageInfoCompat.getLongVersionCode(info),
                updatedAt = info.lastUpdateTime,
                config = stamp?.optJSONObject("config")?.let(IconConfig::fromJson),
                colors = stamp?.optJSONArray("colors")?.let { a -> List(a.length()) { a.getInt(it) } }.orEmpty(),
                sample = sample,
            )
        }

        private const val SAMPLE_PX = 144
    }
}
