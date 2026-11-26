package dev.materialize.pack

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Edits a compiled (binary XML) AndroidManifest.xml in place. Only a fixed-size attribute value
 * is touched, so no chunk sizes or string pools change.
 */
object BinaryManifest {
    private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180
    private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    private const val ATTR_VERSION_CODE = 0x0101021b
    private const val TYPE_INT_DEC: Byte = 0x10

    /** Returns a copy of [manifest] whose `<manifest android:versionCode>` is [versionCode]. */
    fun withVersionCode(manifest: ByteArray, versionCode: Int): ByteArray {
        val buf = ByteBuffer.wrap(manifest.copyOf()).order(ByteOrder.LITTLE_ENDIAN)
        val attr = versionCodeAttribute(buf)
        buf.putInt(attr + 8, -1) // no raw string value
        buf.put(attr + 15, TYPE_INT_DEC)
        buf.putInt(attr + 16, versionCode)
        return buf.array()
    }

    fun versionCode(manifest: ByteArray): Int {
        val buf = ByteBuffer.wrap(manifest).order(ByteOrder.LITTLE_ENDIAN)
        return buf.getInt(versionCodeAttribute(buf) + 16)
    }

    /** Offset of the versionCode attribute record (ResXMLTree_attribute) on the root element. */
    private fun versionCodeAttribute(buf: ByteBuffer): Int {
        var offset = buf.u16(2) // skip the file header
        var versionCodeName = -1
        while (offset + 8 <= buf.limit()) {
            val type = buf.u16(offset)
            val headerSize = buf.u16(offset + 2)
            val size = buf.getInt(offset + 4)
            require(size > 0) { "corrupt chunk at $offset" }
            when (type) {
                // Framework attribute names map, by string index, to their resource ids.
                RES_XML_RESOURCE_MAP_TYPE -> for (i in 0 until (size - headerSize) / 4) {
                    if (buf.getInt(offset + headerSize + 4 * i) == ATTR_VERSION_CODE) versionCodeName = i
                }
                // The first element is <manifest>.
                RES_XML_START_ELEMENT_TYPE -> {
                    require(versionCodeName >= 0) { "manifest has no versionCode attribute" }
                    val ext = offset + headerSize
                    val attrStart = buf.u16(ext + 8)
                    val attrSize = buf.u16(ext + 10)
                    for (i in 0 until buf.u16(ext + 12)) {
                        val attr = ext + attrStart + i * attrSize
                        if (buf.getInt(attr + 4) == versionCodeName) return attr
                    }
                    error("versionCode is not set on <manifest>")
                }
            }
            offset += size
        }
        error("no <manifest> element")
    }

    private fun ByteBuffer.u16(index: Int): Int = getShort(index).toInt() and 0xFFFF
}
