package io.github.nahaichukplaton.blstats.feature.highlights

import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Длина окна, если в `Info.dat` она не задана или равна нулю. */
internal val DefaultWindowLength: Duration = 10.seconds

/** Длина фрагмента реплея: `previewDuration` из `Info.dat`, а без неё 10 с. */
internal val PreviewWindow.replayLength: Duration
    get() = if (duration > Duration.ZERO) duration else DefaultWindowLength

/** Время песни, на котором фрагмент реплея заканчивается. */
internal val PreviewWindow.replayEnd: Duration
    get() = start + replayLength
