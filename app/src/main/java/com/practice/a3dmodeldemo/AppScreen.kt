package com.practice.a3dmodeldemo

import android.graphics.Paint
import android.view.Choreographer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.sceneview.Scene
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

enum class ContainerMode { NORMAL, INTERACTION }

class ModelContainer(
    val id: Int,
    val name: String,
    val node: ModelNode,
    val baseScale: Float,
    val labels: List<PartLabel>,
    var x: Float,
    var y: Float,
    var size: Float,
    var mode: ContainerMode = ContainerMode.NORMAL,
    var rotX: Float = 0f,
    var rotY: Float = 0f,
    var zoom: Float = 1f,
    var showLabels: Boolean = false
)

@Composable
fun AppScreen() {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current
    
    val containers = remember { mutableStateListOf<ModelContainer>() }
    var screenW by remember { mutableStateOf(1f) }
    var screenH by remember { mutableStateOf(1f) }
    var showAddDialog by remember { mutableStateOf(false) }
    
    val modelsList = listOf("Bulb.glb", "Lungs.glb", "Fiagena.glb", "Microscope.glb", "solarsystem.glb")
    var nextId by remember { mutableStateOf(0) }
    
    val cameraNode = rememberCameraNode(engine) {
        position = Position(0f, 0f, 4f)
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { 
                screenW = it.width.toFloat()
                screenH = it.height.toFloat()
            }
    ) {
        // 3D Scene
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            cameraNode = cameraNode,
            childNodes = containers.map { it.node }
        )
        
        // Update nodes transforms based on latest gestures
        containers.forEach { container ->
            updateNodeTransform(container, screenW, screenH)
        }
        
        // Labels Layer
        var frameTrigger by remember { mutableStateOf(0L) }
        FrameLoop { frameTrigger = System.nanoTime() }
        
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dummy = frameTrigger // force recompose
            val paint = Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 40f
                setShadowLayer(5f, 0f, 0f, android.graphics.Color.BLACK)
            }
            val linePaint = Paint().apply {
                color = android.graphics.Color.WHITE
                strokeWidth = 3f
                style = Paint.Style.STROKE
            }
            
            containers.filter { it.showLabels }.forEach { container ->
                container.labels.forEach { label ->
                    val entity = container.node.modelInstance?.asset?.getFirstEntityByName(label.name)
                    if (entity != null && entity != 0) {
                        val transform = FloatArray(16)
                        val tm = engine.transformManager
                        tm.getWorldTransform(tm.getInstance(entity), transform)
                        val wx = transform[12]
                        val wy = transform[13]
                        val wz = transform[14]
                        
                        val depth = 4f - wz
                        if (depth > 0.1f) {
                            val hWorld = 2f * depth * tan(Math.toRadians(45.0/2.0)).toFloat()
                            val wWorld = hWorld * (screenW / screenH)
                            val screenX = (wx / wWorld + 0.5f) * screenW
                            val screenY = (-wy / hWorld + 0.5f) * screenH
                            
                            drawIntoCanvas { canvas ->
                                // Draw a connector line (from object to label)
                                canvas.nativeCanvas.drawLine(screenX, screenY, screenX + 50f, screenY - 50f, linePaint)
                                canvas.nativeCanvas.drawText(label.labelText, screenX + 55f, screenY - 45f, paint)
                            }
                        }
                    }
                }
            }
        }
        
        // 2D UI Containers
        containers.forEach { container ->
            val sizeDp = with(density) { container.size.toDp() }
            val borderCol = if (container.mode == ContainerMode.INTERACTION) Color.Red else Color.White
            Box(
                modifier = Modifier
                    .offset { IntOffset((container.x - container.size / 2).toInt(), (container.y - container.size / 2).toInt()) }
                    .size(sizeDp)
                    .border(2.dp, borderCol)
                    .pointerInput(container.id, container.mode) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (container.mode == ContainerMode.NORMAL) {
                                container.x += pan.x
                                container.y += pan.y
                                container.size = max(100f, container.size * zoom)
                            } else {
                                container.rotX += pan.y * 0.5f
                                container.rotY += pan.x * 0.5f
                                container.zoom = max(0.1f, container.zoom * zoom)
                            }
                        }
                    }
            ) {
                Row(modifier = Modifier.align(Alignment.TopEnd).background(Color.Black.copy(alpha=0.5f))) {
                    IconButton(onClick = { 
                        container.mode = if(container.mode == ContainerMode.NORMAL) ContainerMode.INTERACTION else ContainerMode.NORMAL 
                    }) {
                        Text(if(container.mode == ContainerMode.NORMAL) "I" else "N", color = Color.White)
                    }
                    IconButton(onClick = { container.showLabels = !container.showLabels }) {
                        Text("L", color = if(container.showLabels) Color.Green else Color.White)
                    }
                    IconButton(onClick = { 
                        container.node.destroy()
                        containers.remove(container) 
                    }) {
                        Text("X", color = Color.Red)
                    }
                }
            }
        }
        
        // Add Button
        Button(
            onClick = { showAddDialog = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Text("Add model")
        }
        
        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Select Model") },
                text = {
                    Column {
                        modelsList.forEach { model ->
                            TextButton(onClick = {
                                showAddDialog = false
                                coroutineScope.launch {
                                    val instance = modelLoader.createModelInstance("models/$model")
                                    if (instance != null) {
                                        val bbox = instance.asset?.boundingBox
                                        val half = bbox?.halfExtent
                                        val maxExt = half?.let { maxOf(it[0], it[1], it[2]) } ?: 1f
                                        val baseSc = 1f / (maxExt * 2f)
                                        
                                        val node = ModelNode(modelInstance = instance)
                                        
                                        // labels
                                        val stream = context.assets.open("models/$model")
                                        val labels = parseGlbLabels(stream)
                                        stream.close()
                                        
                                        containers.add(
                                            ModelContainer(
                                                id = nextId++,
                                                name = model,
                                                node = node,
                                                baseScale = baseSc,
                                                labels = labels,
                                                x = screenW / 2f,
                                                y = screenH / 2f,
                                                size = min(screenW, screenH) * 0.5f
                                            )
                                        )
                                    }
                                }
                            }) {
                                Text(model)
                            }
                        }
                    }
                },
                confirmButton = {}
            )
        }
    }
}

fun updateNodeTransform(container: ModelContainer, screenW: Float, screenH: Float) {
    if (screenW <= 0f || screenH <= 0f) return
    val depth = 4f
    val fov = 45f
    val hWorld = 2f * depth * tan(Math.toRadians(fov / 2.0)).toFloat()
    val wWorld = hWorld * (screenW / screenH)
    
    val xWorld = (container.x / screenW - 0.5f) * wWorld
    val yWorld = -(container.y / screenH - 0.5f) * hWorld
    container.node.position = Position(xWorld, yWorld, 0f)
    
    val worldSize = (container.size / screenH) * hWorld
    val finalScale = worldSize * container.zoom * container.baseScale
    container.node.scale = Scale(finalScale)
    
    container.node.rotation = Rotation(container.rotX, container.rotY, 0f)
}

@Composable
fun FrameLoop(onFrame: () -> Unit) {
    DisposableEffect(Unit) {
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                onFrame()
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        Choreographer.getInstance().postFrameCallback(callback)
        onDispose {
            Choreographer.getInstance().removeFrameCallback(callback)
        }
    }
}
