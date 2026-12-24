package io.github.nahaichukplaton.blstats.feature.clans.clan

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Открывает ссылку вне приложения. `false`, если открыть её на устройстве нечем. */
internal fun Context.openExternalLink(url: String): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    // Ссылку перехватил экран чужого приложения, который нельзя запускать снаружи.
    false
}
