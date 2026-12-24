package io.github.nahaichukplaton.blstats.feature.clans.globalmap

/**
 * Что видно на карте захватов. Размера экрана не знает, поэтому переживает поворот: в середине остаётся то же место.
 *
 * @property zoom увеличение относительно вида, в который карта помещается целиком.
 * @property centerX точка раскладки в середине экрана.
 */
data class MapCamera(val zoom: Float = 1f, val centerX: Float = 0f, val centerY: Float = 0f)

/**
 * Перевод между раскладкой и экраном размером [width] на [height] пикселей. Сам вид ([MapCamera]) не хранит:
 * функции возвращают новый, уже ограниченный краями карты.
 *
 * @param padding поле вокруг карты, пикселей.
 * @param maxScale самое крупное приближение, пикселей на единицу раскладки.
 */
class MapViewport(
    val width: Float,
    val height: Float,
    layout: GlobalMapLayout,
    val padding: Float,
    maxScale: Float,
) {
    private val mapWidth = layout.right - layout.left
    private val mapHeight = layout.bottom - layout.top
    private val middleX = (layout.left + layout.right) / 2
    private val middleY = (layout.top + layout.bottom) / 2

    /** Масштаб, при котором видна вся карта. У экрана без размера и карты без точек он условный, но не нулевой. */
    private val fitScale: Float = minOf(
        fit(width, mapWidth, maxScale),
        fit(height, mapHeight, maxScale),
    )

    val maxZoom: Float = maxScale / fitScale

    private fun fit(screen: Float, map: Float, maxScale: Float): Float =
        if (map <= 0f) maxScale else ((screen - 2 * padding) / map).coerceIn(maxScale / MaxZoomLimit, maxScale)

    /**
     * Пикселей на единицу раскладки. Насколько карта приближена для пальца, судят по этому числу в dp, а не по
     * [MapCamera.zoom]: тот отсчитан от вида «вся карта», а он зависит от размера экрана и числа карт.
     */
    fun scale(camera: MapCamera): Float = fitScale * camera.zoom

    fun screenX(camera: MapCamera, x: Float): Float = (x - camera.centerX) * scale(camera) + width / 2

    fun screenY(camera: MapCamera, y: Float): Float = (y - camera.centerY) * scale(camera) + height / 2

    fun mapX(camera: MapCamera, x: Float): Float = (x - width / 2) / scale(camera) + camera.centerX

    fun mapY(camera: MapCamera, y: Float): Float = (y - height / 2) / scale(camera) + camera.centerY

    /** Попадает ли прямоугольник (в пикселях) на экран хотя бы краем. */
    fun sees(left: Float, top: Float, right: Float, bottom: Float): Boolean =
        right > 0 && left < width && bottom > 0 && top < height

    /** Не даёт увести карту за край экрана. По стороне, где карта помещается целиком, она стоит посередине. */
    fun clamp(camera: MapCamera): MapCamera {
        val zoom = camera.zoom.coerceIn(1f, maxZoom)
        val scale = fitScale * zoom
        val freeX = ((mapWidth + (2 * padding - width) / scale) / 2).coerceAtLeast(0f)
        val freeY = ((mapHeight + (2 * padding - height) / scale) / 2).coerceAtLeast(0f)
        val centerX = camera.centerX.coerceIn(middleX - freeX, middleX + freeX)
        val centerY = camera.centerY.coerceIn(middleY - freeY, middleY + freeY)
        // Вид уже в границах: возвращаем его же, чтобы кадр не создавал новый объект.
        val isInside = zoom == camera.zoom && centerX == camera.centerX && centerY == camera.centerY
        return if (isInside) camera else MapCamera(zoom, centerX, centerY)
    }

    /** Сдвигает карту вслед за пальцем на [dx] и [dy] пикселей. */
    fun pan(camera: MapCamera, dx: Float, dy: Float): MapCamera {
        val scale = scale(camera)
        return clamp(camera.copy(centerX = camera.centerX - dx / scale, centerY = camera.centerY - dy / scale))
    }

    /** Меняет увеличение так, чтобы место под точкой экрана ([focusX], [focusY]) осталось под ней. */
    fun zoomTo(camera: MapCamera, zoom: Float, focusX: Float, focusY: Float): MapCamera {
        val target = zoom.coerceIn(1f, maxZoom)
        val scale = fitScale * target
        return clamp(
            MapCamera(
                zoom = target,
                centerX = mapX(camera, focusX) - (focusX - width / 2) / scale,
                centerY = mapY(camera, focusY) - (focusY - height / 2) / scale,
            ),
        )
    }

    private companion object {
        /** Предел увеличения, когда экран почти не имеет размера: иначе масштаб стал бы нулевым. */
        const val MaxZoomLimit = 200f
    }
}
