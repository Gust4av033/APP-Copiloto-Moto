package com.gust4av033.appcopilotomoto.presentation.components

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer

/** Small, bounded offline mesh format generated from the original Blender geometry. */
internal data class Moto3dBatch(
    val name: String,
    val color: FloatArray,
    val vertices: ByteBuffer,
    val indices: ShortBuffer,
    val indexCount: Int
)

internal object Moto3dMesh {
    const val ASSET = "motorcycle3d/hero_ignitor125.m3d"
    val paintParts = setOf("tank", "side_panels", "front_fender", "front_cowl")

    fun read(input: InputStream): List<Moto3dBatch> = input.use { source ->
        val output = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        while (true) {
            val read = source.read(chunk)
            if (read < 0) break
            require(output.size() + read <= 2_000_000)
            output.write(chunk, 0, read)
        }
        val data = output.toByteArray()
        require(data.size in 8..2_000_000)
        val bytes = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        require(bytes.int == 0x3144334d) // M3D1
        val count = bytes.int
        require(count in 1..24)
        val names = mutableSetOf<String>()
        val batches = List(count) {
            val size = bytes.int
            require(size in 1..64 && size <= bytes.remaining())
            val name = ByteArray(size).also { bytes.get(it) }.toString(Charsets.UTF_8)
            require(name.matches(Regex("[a-z_]+")) && names.add(name))
            val color = FloatArray(3) { bytes.float }
            require(color.all { it.isFinite() && it in 0f..1f })
            val vertexCount = bytes.int
            val indexCount = bytes.int
            require(vertexCount in 3..65_535 && indexCount in 3..180_000 && indexCount % 3 == 0)
            require(vertexCount * 12 + indexCount * 2 <= bytes.remaining())
            val vertices = ByteBuffer.allocateDirect(vertexCount * 12).order(ByteOrder.nativeOrder())
            repeat(vertexCount * 6) { vertices.putShort(bytes.short) }
            vertices.flip()
            val indices = ByteBuffer.allocateDirect(indexCount * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
            repeat(indexCount) {
                val index = bytes.short
                require((index.toInt() and 0xffff) < vertexCount)
                indices.put(index)
            }
            indices.flip()
            Moto3dBatch(name, color, vertices, indices, indexCount)
        }
        require(!bytes.hasRemaining() && names.containsAll(paintParts))
        require(batches.sumOf { it.indexCount } <= 180_000)
        batches
    }
}
