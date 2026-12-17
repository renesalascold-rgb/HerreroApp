package com.rene.herrero.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.filament.Skybox
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.TrackingFailureReason
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.Design
import com.rene.herrero.model.weightKg
import io.github.sceneview.Scene
import io.github.sceneview.SceneView
import io.github.sceneview.ar.ARScene
import io.github.sceneview.ar.arcore.createAnchorOrNull
import io.github.sceneview.ar.arcore.getUpdatedPlanes
import io.github.sceneview.ar.arcore.isValid
import io.github.sceneview.ar.node.AnchorNode
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.gesture.transform
import io.github.sceneview.math.Direction
import io.github.sceneview.math.Position
import io.github.sceneview.node.Node
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberCollisionSystem
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberOnGestureListener
import io.github.sceneview.rememberView
import kotlinx.coroutines.delay
import kotlin.math.pow
import kotlin.math.sqrt

private enum class CamPreset(val label: String) { ISO("3D"), FRONT("Frente"), SIDE("Lado"), TOP("Arriba") }

/** Filament oscurece los colores como una película; este es el que hay que darle para que en la pantalla se vea [c]. */
private fun beforeFilmic(c: Float): Float {
    val y = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    val a = 2.51f - 2.43f * y
    val b = 0.03f - 0.59f * y
    return (-b + sqrt(b * b + 4 * a * 0.14f * y)) / (2 * a)
}

/** Visor 3D realista (SceneView/Filament): material de acero y madera, con luz. */
@Composable
fun RealisticViewerScreen(store: AppStore, designId: String, onBack: () -> Unit, onAr: () -> Unit) {
    val design = remember(designId) { store.design(designId) }
    if (design == null) {
        Text("No se encontró el proyecto.", Modifier.padding(24.dp)); return
    }
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val modelLoader = rememberModelLoader(engine)
    val cameraNode = rememberCameraNode(engine)
    val scene3d = remember(engine) { Scene3D(engine, materialLoader, design) { store.profile(it) } }
    DisposableEffect(scene3d) { onDispose { scene3d.destroy() } }

    // El mismo fondo que las fotos y los dibujos, con la luz desde arriba a la izquierda
    val canvas = MaterialTheme.taller.canvas
    val environmentLoader = rememberEnvironmentLoader(engine)
    val environment = remember(engine, canvas) {
        val factory = SceneView.createEnvironment(environmentLoader)
        factory.skybox?.let { engine.destroySkybox(it) }
        val sky = Skybox.Builder().color(beforeFilmic(canvas.red), beforeFilmic(canvas.green), beforeFilmic(canvas.blue), 1f).build(engine)
        factory.copy(skybox = sky)
    }
    DisposableEffect(environment) { onDispose { environmentLoader.destroyEnvironment(environment) } }
    val light = rememberMainLightNode(engine) {
        intensity = 60_000f
        lightDirection = Direction(-0.35f, -1f, -0.6f)
    }

    var selected by remember { mutableStateOf<String?>(null) }
    var explode by remember { mutableStateOf(0f) }
    var welds by remember { mutableStateOf(false) }
    var preset by remember { mutableStateOf(CamPreset.ISO) }
    var resetTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(selected, explode, welds) { scene3d.apply(selected, explode, welds) }

    val (lx, ly, lz) = scene3d.sizeM
    val d = maxOf(lx, ly, lz) * 1.9f + 0.4f
    val target = Position(0f, lz / 2, 0f)
    val home = when (preset) {
        CamPreset.ISO -> Position(d * 0.75f, lz / 2 + d * 0.55f, d * 0.85f)
        CamPreset.FRONT -> Position(0f, lz / 2, d * 1.1f)
        CamPreset.SIDE -> Position(d * 1.1f, lz / 2, 0f)
        CamPreset.TOP -> Position(0f, lz / 2 + d * 1.2f, 0.01f)
    }
    val ar = rememberArAvailability()

    Column(Modifier.fillMaxSize()) {
        BackBar(design.name, onBack)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            // La cámara en órbita se crea solo al cambiar de vista (no al tocar piezas)
            val manipulator = remember(preset, resetTick) { SceneView.createDefaultCameraManipulator(home, target) }
            // La biblioteca no mueve la cámara hasta que alguien toca la pantalla: sin esto el mueble no se veía al abrir
            LaunchedEffect(manipulator) { cameraNode.transform = manipulator.transform }
            Scene(
                // Recortada: hasta Android 10, el hueco por el que se ve el 3D borraba también la barra de arriba y el fondo
                modifier = Modifier.fillMaxSize().clipToBounds(),
                engine = engine,
                modelLoader = modelLoader,
                materialLoader = materialLoader,
                environment = environment,
                mainLightNode = light,
                cameraNode = cameraNode,
                cameraManipulator = manipulator,
                onViewUpdated = { if (width > 0) cameraManipulator?.setViewport(width, height) },
                childNodes = scene3d.allNodes,
                onGestureListener = rememberOnGestureListener(
                    onSingleTapConfirmed = { _, node -> selected = scene3d.idOf(node) },
                ),
            )
            Text(
                "${Units.num(lx * 1000.0)} × ${Units.num(ly * 1000.0)} × ${Units.len(lz * 1000.0)}",
                color = Color.White, style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                    .background(Color(0xCC16191C), MaterialTheme.shapes.extraSmall).padding(horizontal = 10.dp, vertical = 6.dp),
            )
            selected?.let { id -> PieceCard(store, design, id, Modifier.align(Alignment.BottomEnd).padding(10.dp)) { selected = null } }
        }
        Column(Modifier.padding(horizontal = Edge, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Switcher(CamPreset.values().toList(), preset, { it.label }, { preset = it; resetTick++ }, Modifier.fillMaxWidth(), fill = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Separar piezas", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 14.dp))
                PlainSlider(explode, { explode = it }, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("Soldaduras", welds, { welds = !welds }, icon = HIcons.Spark)
                if (ar.supported) MainButton("Ver en mi cuarto", onAr, Modifier.weight(1f), icon = HIcons.Room)
            }
            Text(
                if (ar.checked && !ar.supported && ar.reason.isNotEmpty()) ar.reason
                else "Arrastra para girar y toca una pieza para ver sus medidas.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Tarjeta de la pieza tocada: nombre, material, medidas, corte y peso. */
@Composable
private fun PieceCard(store: AppStore, design: Design, id: String, modifier: Modifier, onClose: () -> Unit) {
    val m = design.members.firstOrNull { it.id == id }
    val p = design.panels.firstOrNull { it.id == id }
    val h = design.hardware.firstOrNull { it.id == id }
    Surface(modifier.width(250.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(start = 14.dp, bottom = 14.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m?.name ?: p?.name ?: h?.name ?: "", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(HIcons.Close, contentDescription = "Cerrar", modifier = Modifier.size(20.dp)) }
            }
            when {
                m != null -> {
                    val prof = store.profile(m.profileId)
                    Text(prof.name)
                    Text("Largo ${Units.len(m.length)}")
                    Text("Sección ${profileDesc(prof)}")
                    Text("Corte ${m.cutA}° / ${m.cutB}°")
                    Text("Peso ${kg(m.weightKg(prof))}")
                }
                p != null -> {
                    Text(p.material)
                    Text(Units.dims(p.sx, p.sy, p.sz))
                    Text("Peso ${kg(p.weightKg(store.settings.value.densities))}")
                }
                h != null -> {
                    Text(h.type.label)
                    Text(h.type.tip, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------
// Realidad aumentada
// ------------------------------------------------------------------------------------------

class ArAvailability(val checked: Boolean, val supported: Boolean, val reason: String)

/** Revisa si el teléfono puede usar ARCore sin tronar si no es compatible. */
@Composable
fun rememberArAvailability(): ArAvailability {
    val context = LocalContext.current
    var state by remember { mutableStateOf(ArAvailability(false, false, "")) }
    LaunchedEffect(Unit) {
        var a = runCatching { ArCoreApk.getInstance().checkAvailability(context) }.getOrNull()
        var tries = 0
        while (a != null && a.isTransient && tries < 20) {
            delay(250); tries++
            a = runCatching { ArCoreApk.getInstance().checkAvailability(context) }.getOrNull()
        }
        state = when {
            a == null -> ArAvailability(true, false, "")
            a.isSupported -> ArAvailability(true, true, "")
            a == ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE ->
                ArAvailability(true, false, "\"Ver en mi cuarto\" no está disponible: este teléfono no es compatible con ARCore (realidad aumentada de Google).")
            else -> ArAvailability(true, false, "\"Ver en mi cuarto\" no está disponible ahora: no se pudo confirmar la compatibilidad con ARCore.")
        }
    }
    return state
}

private fun hasCamera(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** Coloca el mueble a escala real 1:1 sobre el piso detectado; se mueve y gira con el dedo. */
@Composable
fun ArRoomScreen(store: AppStore, designId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val design = remember(designId) { store.design(designId) }
    if (design == null) {
        Text("No se encontró el proyecto.", Modifier.padding(24.dp)); return
    }
    var granted by remember { mutableStateOf(hasCamera(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    val ar = rememberArAvailability()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            !granted -> CenterMessage("Para ver el mueble en tu cuarto, la app necesita usar la cámara.", "Dar permiso") { ask.launch(Manifest.permission.CAMERA) }
            !ar.checked -> CenterMessage("Revisando realidad aumentada…", null) {}
            !ar.supported -> CenterMessage(ar.reason, null) {}
            else -> ArContent(store, design)
        }
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp).background(Color(0x88000000), RoundedCornerShape(50))) {
            Icon(HIcons.Back, contentDescription = "Regresar", tint = Color.White)
        }
    }
}

@Composable
private fun CenterMessage(text: String, button: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = Color.White, textAlign = TextAlign.Center)
        if (button != null) {
            Spacer(Modifier.height(12.dp))
            MainButton(button, onClick)
        }
    }
}

@Composable
private fun ArContent(store: AppStore, design: Design) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)
    val cameraNode = rememberARCameraNode(engine)
    val view = rememberView(engine)
    val collisionSystem = rememberCollisionSystem(view)
    val childNodes = rememberNodes()
    val scene3d = remember(engine) { Scene3D(engine, materialLoader, design) { store.profile(it) } }
    DisposableEffect(scene3d) { onDispose { scene3d.destroy() } }
    var failMsg by remember { mutableStateOf<String?>(null) }
    var placed by remember { mutableStateOf<AnchorNode?>(null) }
    var frame by remember { mutableStateOf<Frame?>(null) }
    var failure by remember { mutableStateOf<TrackingFailureReason?>(null) }
    var planeFound by remember { mutableStateOf(false) }

    fun place(anchor: com.google.ar.core.Anchor) {
        val anchorNode = AnchorNode(engine = engine, anchor = anchor)
        // Grupo editable: se mueve y gira con el dedo, sin escalar (1:1)
        val group = Node(engine).apply {
            isEditable = true
            isPositionEditable = true
            isRotationEditable = true
            isScaleEditable = false
        }
        scene3d.pieces.forEach { group.addChildNode(it.node) }
        anchorNode.addChildNode(group)
        childNodes += anchorNode
        placed = anchorNode
    }

    Box(Modifier.fillMaxSize()) {
        ARScene(
            modifier = Modifier.fillMaxSize().clipToBounds(),
            childNodes = childNodes,
            engine = engine,
            view = view,
            modelLoader = modelLoader,
            materialLoader = materialLoader,
            collisionSystem = collisionSystem,
            cameraNode = cameraNode,
            planeRenderer = placed == null,
            sessionConfiguration = { session, config ->
                config.planeFindingMode = Config.PlaneFindingMode.HORIZONTAL
                config.lightEstimationMode = Config.LightEstimationMode.ENVIRONMENTAL_HDR
                config.depthMode = if (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) Config.DepthMode.AUTOMATIC else Config.DepthMode.DISABLED
            },
            onTrackingFailureChanged = { failure = it },
            onSessionFailed = { failMsg = "No se pudo iniciar la realidad aumentada: ${it.message ?: "error de ARCore"}" },
            onSessionUpdated = { _, updated ->
                frame = updated
                if (!planeFound && updated.getUpdatedPlanes().any { it.type == Plane.Type.HORIZONTAL_UPWARD_FACING }) planeFound = true
            },
            onGestureListener = rememberOnGestureListener(
                onSingleTapConfirmed = { e, node ->
                    if (placed == null && node == null) {
                        frame?.hitTest(e.x, e.y)
                            ?.firstOrNull { it.isValid(depthPoint = false, point = false) }
                            ?.createAnchorOrNull()
                            ?.let { place(it) }
                    }
                },
            ),
        )
        val (lx, ly, lz) = scene3d.sizeM
        Column(Modifier.align(Alignment.TopCenter).padding(top = 56.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                when {
                    failMsg != null -> failMsg!!
                    failure != null -> "Mueve el teléfono despacio: hay poca luz o poca textura."
                    placed != null -> "Arrastra para moverlo y gíralo con dos dedos"
                    planeFound -> "Toca el piso donde quieras poner el mueble"
                    else -> "Apunta al piso y mueve el teléfono despacio para detectarlo"
                },
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.background(Color(0x99000000), RoundedCornerShape(10.dp)).padding(10.dp),
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${design.name}, ${Units.num(lx * 1000.0)} × ${Units.num(ly * 1000.0)} × ${Units.len(lz * 1000.0)} en tamaño real",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.background(Color(0xAA111111), RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
            )
            if (placed != null) {
                Spacer(Modifier.height(8.dp))
                MainButton("Quitar y volver a colocar", onClick = {
                    placed?.let { a ->
                        scene3d.pieces.forEach { it.node.parent = null }
                        childNodes -= a
                        runCatching { a.anchor.detach() }
                        a.destroy()
                    }
                    placed = null
                })
            }
        }
    }
}
