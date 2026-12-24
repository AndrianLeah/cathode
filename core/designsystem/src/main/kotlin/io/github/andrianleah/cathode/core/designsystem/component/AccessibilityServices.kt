package io.github.andrianleah.cathode.core.designsystem.component

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityManager.AccessibilityStateChangeListener
import android.view.accessibility.AccessibilityManager.TouchExplorationStateChangeListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Whether a screen reader is on, that somebody hears the page by. Many a TV has a service on that may read the screen and
 * only hears the remote's keys: that is none.
 */
@Composable
fun rememberScreenReader(): State<Boolean> =
    rememberWhether { isTouchExplorationEnabled || haveOne { it.feedbackType and TOLD != 0 } }

/** Whether a service is on that may show a part of the screen larger, and follow the focus with it. */
@Composable
internal fun rememberMagnifier(): State<Boolean> =
    rememberWhether { haveOne { it.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_CONTROL_MAGNIFICATION != 0 } }

/**
 * What [look] finds among the services that are on. It looks again when the first service comes or the last goes, when one
 * asks for touches or no longer does, and as the app comes back, as from Android's settings.
 */
@Composable
private fun rememberWhether(look: AccessibilityManager.() -> Boolean): State<Boolean> {
    val services = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val isOn = remember(services) { mutableStateOf(services.look()) }
    fun look() {
        isOn.value = services.look()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { look() }
    DisposableEffect(services) {
        val any = AccessibilityStateChangeListener { look() }
        val touches = TouchExplorationStateChangeListener { look() }
        services.addAccessibilityStateChangeListener(any)
        services.addTouchExplorationStateChangeListener(touches)
        onDispose {
            services.removeAccessibilityStateChangeListener(any)
            services.removeTouchExplorationStateChangeListener(touches)
        }
    }
    return isOn
}

private fun AccessibilityManager.haveOne(that: (AccessibilityServiceInfo) -> Boolean) =
    getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any(that)

private const val TOLD = AccessibilityServiceInfo.FEEDBACK_SPOKEN or AccessibilityServiceInfo.FEEDBACK_BRAILLE
