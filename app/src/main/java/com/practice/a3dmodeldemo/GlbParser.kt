package com.practice.a3dmodeldemo

import java.io.InputStream
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class PartLabel(
    val nodeIndex: Int,
    val name: String,
    val labelText: String
)

fun parseGlbLabels(inputStream: InputStream): List<PartLabel> {
    val labels = mutableListOf<PartLabel>()
    try {
        val header = ByteArray(12)
        if (inputStream.read(header) != 12) return labels
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buffer.getInt()
        if (magic != 0x46546C67) return labels // glTF
        val version = buffer.getInt()
        val length = buffer.getInt()

        val chunk0Header = ByteArray(8)
        if (inputStream.read(chunk0Header) != 8) return labels
        val chunk0Buffer = ByteBuffer.wrap(chunk0Header).order(ByteOrder.LITTLE_ENDIAN)
        val chunk0Length = chunk0Buffer.getInt()
        val chunk0Type = chunk0Buffer.getInt()
        if (chunk0Type != 0x4E4F534A) return labels // JSON

        val jsonData = ByteArray(chunk0Length)
        if (inputStream.read(jsonData) != chunk0Length) return labels
        val jsonStr = String(jsonData, Charsets.UTF_8)
        val json = JSONObject(jsonStr)

        if (json.has("nodes")) {
            val nodes = json.getJSONArray("nodes")
            for (i in 0 until nodes.length()) {
                val node = nodes.getJSONObject(i)
                if (node.has("extras")) {
                    val extras = node.getJSONObject("extras")
                    if (extras.has("prop")) {
                        val prop = extras.getString("prop")
                        val name = if (node.has("name")) node.getString("name") else "Node_$i"
                        labels.add(PartLabel(i, name, prop))
                    }
                }
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return labels
}
