package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gust4av033.appcopilotomoto.MotorcycleAppearance
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.partColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.pow

private sealed interface MeshState {
    data object Loading : MeshState
    data object Failed : MeshState
    data class Ready(val batches: List<Moto3dBatch>) : MeshState
}

@Composable
internal fun Motorcycle3dDialog(appearance: MotorcycleAppearance, onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mesh by produceState<MeshState>(MeshState.Loading, context) {
        value = withContext(Dispatchers.IO) {
            try { MeshState.Ready(Moto3dMesh.read(context.assets.open(Moto3dMesh.ASSET))) }
            catch (_: Exception) { MeshState.Failed }
        }
    }
    var angle by remember { mutableStateOf(0f) }
    var zoom by remember { mutableStateOf(1f) }
    var failed by remember { mutableStateOf(false) }
    val defaultArgb = appearance.body.color().toArgb()
    val colors = remember(appearance, defaultArgb) {
        Moto3dMesh.paintParts.associateWith { id ->
            val argb = appearance.partColor("hero_ignitor125", id)?.toInt() ?: defaultArgb
            FloatArray(3) { i ->
                val value = ((argb ushr ((2-i)*8)) and 255) / 255f
                if (value <= .04045f) value / 12.92f else ((value + .055f) / 1.055f).pow(2.4f)
            }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = true)) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.moto_3d_title), style = MaterialTheme.typography.titleLarge)
                when (val state = mesh) {
                    MeshState.Loading -> Text(stringResource(R.string.moto_3d_loading))
                    MeshState.Failed -> Text(stringResource(R.string.moto_3d_error))
                    is MeshState.Ready -> if (failed) Text(stringResource(R.string.moto_3d_error)) else {
                        val viewRef = remember { mutableStateOf<Motorcycle3dView?>(null) }
                        AndroidView(
                            factory = { ctx ->
                                Motorcycle3dView(ctx, state.batches, colors) { failed = true }
                                    .also { viewRef.value = it }
                            },
                            modifier = Modifier.fillMaxWidth().height(252.dp).testTag("moto_3d_view"),
                            update = { it.pose(angle, zoom) },
                            onRelease = { it.onPause(); viewRef.value = null }
                        )
                        val view = viewRef.value
                        DisposableEffect(lifecycle, view) {
                            val observer = LifecycleEventObserver { _, event ->
                                when (event) {
                                    Lifecycle.Event.ON_RESUME -> view?.onResume()
                                    Lifecycle.Event.ON_PAUSE -> view?.onPause()
                                    else -> Unit
                                }
                            }
                            lifecycle.addObserver(observer)
                            onDispose { lifecycle.removeObserver(observer) }
                        }
                        Text(stringResource(R.string.moto_3d_rotation))
                        Slider(value = angle, onValueChange = { angle = it }, valueRange = -180f..180f)
                        Text(stringResource(R.string.moto_3d_zoom))
                        Slider(value = zoom, onValueChange = { zoom = it }, valueRange = .8f..1.4f)
                        ActionButton(stringResource(R.string.moto_3d_reset), onClick = { angle = 0f; zoom = 1f })
                    }
                }
                Text(stringResource(R.string.moto_3d_approx), style = MaterialTheme.typography.bodySmall)
                ActionButton(stringResource(R.string.moto_3d_close), onClick = onDismiss)
            }
        }
    }
}
