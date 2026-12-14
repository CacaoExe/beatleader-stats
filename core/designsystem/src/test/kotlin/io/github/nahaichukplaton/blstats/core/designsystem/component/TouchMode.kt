package io.github.nahaichukplaton.blstats.core.designsystem.component

import android.view.View
import org.robolectric.util.ReflectionHelpers

/**
 * Robolectric стартует в режиме клавиатуры, где `clearFocus` возвращает фокус полю; на телефоне режим касаний.
 * Звать из `runOnUiThread`. `requestInputMode(Touch)` в Robolectric возвращает false, поэтому через ViewRootImpl.
 */
internal fun enterTouchMode(view: View) {
    ReflectionHelpers.callInstanceMethod<Any>(
        view.rootView.parent,
        "ensureTouchMode",
        ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, true),
    )
}
