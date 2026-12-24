package io.github.nahaichukplaton.blstats.feature.clans

import android.view.View
import org.robolectric.util.ReflectionHelpers

/**
 * Копия `enterTouchMode` из `:core:designsystem`. Robolectric стартует в режиме клавиатуры, где `clearFocus` возвращает
 * фокус полю; на телефоне режим касаний. Звать из `runOnUiThread`.
 */
internal fun enterTouchMode(view: View) {
    ReflectionHelpers.callInstanceMethod<Any>(
        view.rootView.parent,
        "ensureTouchMode",
        ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, true),
    )
}
