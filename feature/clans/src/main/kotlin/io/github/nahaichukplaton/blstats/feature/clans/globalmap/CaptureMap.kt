package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val MapPadding = 12.dp

/** На единицу раскладки при самом крупном приближении: соседние карты расходятся на палец, около 45 dp. */
private val MaxUnitSize = 26.dp

/**
 * На единицу раскладки, начиная с этого масштаба, одиночное нажатие открывает карту: соседние точки расходятся примерно
 * на 20 dp. Мельче палец накрывает сразу несколько точек, и открылась бы случайная.
 */
private val OpenMapUnitSize = 12.dp

/** Точка дальше этого расстояния от пальца не нажимается. */
private val FingerRadius = 24.dp
private const val DoubleTapZoom = 3f

private val CameraSaver = listSaver<MapCamera, Float>(
    save = { listOf(it.zoom, it.centerX, it.centerY) },
    restore = { (zoom, centerX, centerY) -> MapCamera(zoom, centerX, centerY) },
)

internal fun Density.mapViewport(width: Float, height: Float, layout: GlobalMapLayout) = MapViewport(
    width = width,
    height = height,
    layout = layout,
    padding = MapPadding.toPx(),
    maxScale = MaxUnitSize.toPx(),
)

/** Положение карты; переживает поворот экрана. */
@Composable
internal fun rememberMapCamera(): MutableState<MapCamera> =
    rememberSaveable(stateSaver = CameraSaver) { mutableStateOf(MapCamera()) }

/**
 * Холст карты захватов: двумя пальцами — масштаб, одним — сдвиг, двойное нажатие приближает (а с самого крупного
 * вида возвращает ко всей карте).
 *
 * Одиночное нажатие зависит от масштаба. Пока точки мельче пальца ([OpenMapUnitSize]), оно приближает к месту под
 * пальцем до этого масштаба и ничего не открывает, даже если попало в тег или мимо участков. Дальше оно открывает
 * ближайшую к пальцу карту. Если карт мало и точки крупные сразу, первое же нажатие открывает.
 *
 * Положение карты читается только при отрисовке и в обработчиках жестов: экран при движении не перекомпоновывается.
 */
@Composable
internal fun CaptureMap(
    layout: GlobalMapLayout,
    cameraState: MutableState<MapCamera>,
    onOpenMap: (leaderboardId: String) -> Unit,
    modifier: Modifier,
) {
    var camera by cameraState
    var zooming by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val currentOnOpenMap by rememberUpdatedState(onOpenMap)
    val painter = rememberCaptureMapPainter(layout)

    // При системном «убрать анимации» animate сам приходит к концу в первом же кадре.
    fun zoomSmoothly(viewport: MapViewport, start: MapCamera, target: Float, focus: Offset) {
        zooming?.cancel()
        zooming = scope.launch {
            animate(start.zoom, target) { zoom, _ ->
                // От начального вида, а не от прошлого кадра: иначе вид, упёршийся в край карты в начале пути, увёл бы
                // нужное место из-под пальца.
                camera = viewport.zoomTo(start, zoom, focus.x, focus.y)
            }
        }
    }
    Spacer(
        modifier = modifier
            .clipToBounds()
            .pointerInput(layout) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    zooming?.cancel()
                    val viewport = mapViewport(size.width.toFloat(), size.height.toFloat(), layout)
                    val start = viewport.clamp(camera)
                    val zoomed = viewport.zoomTo(start, start.zoom * zoom, centroid.x, centroid.y)
                    camera = viewport.pan(zoomed, pan.x, pan.y)
                }
            }
            .pointerInput(layout) {
                detectTapGestures(
                    onDoubleTap = { focus ->
                        val viewport = mapViewport(size.width.toFloat(), size.height.toFloat(), layout)
                        val start = viewport.clamp(camera)
                        val target = if (start.zoom < viewport.maxZoom) start.zoom * DoubleTapZoom else 1f
                        zoomSmoothly(viewport, start, target.coerceAtMost(viewport.maxZoom), focus)
                    },
                    onTap = { finger ->
                        val viewport = mapViewport(size.width.toFloat(), size.height.toFloat(), layout)
                        val start = viewport.clamp(camera)
                        val openZoom = viewport.zoomFor(OpenMapUnitSize.toPx())
                        if (start.zoom < openZoom) {
                            zoomSmoothly(viewport, start, openZoom, finger)
                        } else {
                            layout.mapUnder(finger, viewport, start, FingerRadius.toPx())?.let(currentOnOpenMap)
                        }
                    },
                )
            }
            .drawWithCache {
                val viewport = mapViewport(size.width, size.height, layout)
                onDrawBehind { painter.draw(this, viewport, viewport.clamp(camera)) }
            },
    )
}

/** Увеличение, при котором на единицу раскладки приходится [scale] пикселей. Если вся карта и так крупнее, это 1. */
private fun MapViewport.zoomFor(scale: Float): Float = (scale / scale(MapCamera(zoom = 1f))).coerceIn(1f, maxZoom)

private fun GlobalMapLayout.mapUnder(finger: Offset, viewport: MapViewport, camera: MapCamera, reach: Float): String? =
    nearestMap(
        x = viewport.mapX(camera, finger.x),
        y = viewport.mapY(camera, finger.y),
        maxDistance = reach / viewport.scale(camera),
    )
