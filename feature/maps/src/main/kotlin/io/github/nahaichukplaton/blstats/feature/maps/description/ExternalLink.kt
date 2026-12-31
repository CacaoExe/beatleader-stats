package io.github.nahaichukplaton.blstats.feature.maps.description

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Открывает ссылку вне приложения. `false`, если открыть её на устройстве нечем. */
internal fun Context.openExternalLink(url: String): Boolean = try {
    // BROWSABLE оставляет только экраны, которые сами согласны открываться по ссылкам из интернета.
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    // Ссылку перехватил экран чужого приложения, который нельзя запускать снаружи.
    false
}
