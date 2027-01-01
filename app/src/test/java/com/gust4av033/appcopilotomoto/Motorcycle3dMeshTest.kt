package com.gust4av033.appcopilotomoto

import com.gust4av033.appcopilotomoto.presentation.components.Moto3dMesh
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Motorcycle3dMeshTest {
    @Test fun modelContainsIndependentPaintBatches() {
        val mesh = Moto3dMesh.read(RuntimeEnvironment.getApplication().assets.open(Moto3dMesh.ASSET))
        assertEquals(17, mesh.size)
        assertTrue(mesh.map { it.name }.containsAll(Moto3dMesh.paintParts))
        assertTrue(mesh.sumOf { it.indexCount } in 3..180_000)
        assertTrue(mesh.all { it.vertices.isDirect && it.indices.isDirect })
    }
    @Test fun invalidBytesAreRejected() {
        assertTrue(runCatching { Moto3dMesh.read("bad data".byteInputStream()) }.isFailure)
    }
}
