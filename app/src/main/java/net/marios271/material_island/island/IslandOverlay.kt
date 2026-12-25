package net.marios271.material_island.island

import net.marios271.material_island.core.localized
import net.marios271.material_island.core.appLocales
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Region
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import net.marios271.material_island.core.IslandController

/** What the surroundings look like. Decides whether the island may be visible at all. */
data class IslandEnvironment(
    val geometry: CutoutGeometry,
    val landscape: Boolean,
    val fullscreen: Boolean = false,
    val screenOn: Boolean = true,
    val locked: Boolean = false,
    val shadeOpen: Boolean = false,
    /** Counts configuration changes. */
    val configuration: Int = 0,
    /** Fingerprint of the system colors, so that the island follows the theme. */
    val colors: Int = 0,
    /** Language tags of the app, so that a change of language redraws the island. */
    val languages: String = "",
)

/**
 * Owns the overlay window.
 *
 * On Android 13 and later the window keeps a constant size that fits the largest card, and only
 * the area of the capsule receives touches. This way animations never have to resize the window.
 * Older versions cannot restrict touches, so there the window itself follows the capsule.
 */
class IslandOverlay(
    private val service: AccessibilityService,
    private val actions: IslandActions,
) : LifecycleOwner, SavedStateRegistryOwner {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val keyguard = service.getSystemService(KeyguardManager::class.java)
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry get() = savedState.savedStateRegistry

    private var environment by mutableStateOf(readEnvironment())
    private var root: View? = null
    private var content: View? = null
    private var touchArea = Rect()

    private val params = LayoutParams(
        LayoutParams.MATCH_PARENT,
        windowHeight(),
        LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or
            LayoutParams.FLAG_NOT_TOUCH_MODAL or
            LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
        title = "Material Island"
    }

    fun show() {
        actions.controls.previewBrightness = { value ->
            params.screenBrightness = value
            update()
        }
        savedState.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        val container = object : FrameLayout(service) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) IslandController.collapse()
                return super.dispatchTouchEvent(event)
            }
        }
        container.setViewTreeLifecycleOwner(this)
        container.setViewTreeSavedStateRegistryOwner(this)
        val content = ComposeView(service).apply {
            setContent {
                val localized = remember(environment.languages, environment.configuration, environment.colors) {
                    service.localized()
                }
                CompositionLocalProvider(
                    LocalContext provides localized,
                    LocalResources provides localized.resources,
                    LocalConfiguration provides localized.resources.configuration,
                ) { IslandRoot(environment, actions, ::refreshEnvironment, ::setTouchArea) }
            }
        }
        container.addView(content, FrameLayout.LayoutParams(screenWidth(), windowHeight()))
        this.content = content
        root = container
        windowManager.addView(container, params)
        container.post(applyTouchArea)
    }

    fun remove() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        root?.let(windowManager::removeViewImmediate)
        root = null
    }

    /**
     * Windows above the status bar are not told when it hides, and there is no public callback for
     * the lock screen, so both have to be queried. The island calls this regularly, but only while
     * it has something to show.
     */
    private fun refreshEnvironment() {
        val insets = windowManager.maximumWindowMetrics.windowInsets
        environment = environment.copy(
            fullscreen = !insets.isVisible(WindowInsets.Type.statusBars()),
            locked = keyguard.isKeyguardLocked,
            languages = service.appLocales().toLanguageTags(),
            colors = systemColors(),
        )
    }

    // A change of the theme does not reliably reach a service, so the colors themselves are compared.
    private fun systemColors() = intArrayOf(
        android.R.color.system_accent1_200,
        android.R.color.system_accent2_200,
        android.R.color.system_accent3_200,
        android.R.color.system_neutral1_900,
        android.R.color.system_neutral2_700,
    ).map(service::getColor).hashCode()

    fun setShadeOpen(open: Boolean) {
        if (environment.shadeOpen == open) return
        environment = environment.copy(shadeOpen = open, locked = keyguard.isKeyguardLocked)
    }

    fun setScreenOn(on: Boolean) {
        environment = environment.copy(screenOn = on, locked = keyguard.isKeyguardLocked)
        if (!on) IslandController.collapse()
    }

    fun onConfigurationChanged() {
        val fresh = readEnvironment()
        environment = environment.copy(
            geometry = fresh.geometry,
            landscape = fresh.landscape,
            configuration = environment.configuration + 1,
        )
        content?.updateLayoutParams {
            width = screenWidth()
            height = windowHeight()
        }
        params.height = windowHeight()
        update()
    }

    private fun readEnvironment() = IslandEnvironment(
        geometry = CutoutGeometry.read(service),
        languages = service.appLocales().toLanguageTags(),
        colors = systemColors(),
        landscape = service.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
    )

    private fun windowHeight() = (WINDOW_HEIGHT_DP * service.resources.displayMetrics.density).toInt()

    private fun screenWidth() = windowManager.maximumWindowMetrics.bounds.width()

    /** [area] is in screen pixels. An empty area lets every touch pass through. */
    private fun setTouchArea(area: Rect) {
        if (area == touchArea) return
        val shrinks = area.width() < touchArea.width()
        touchArea = area
        root?.removeCallbacks(applyTouchArea)
        if (canRestrictTouches || !shrinks) applyTouchArea.run()
        // Here the window clips the capsule, so it may only shrink after the closing animation.
        else root?.postDelayed(applyTouchArea, SHRINK_DELAY_MS)
    }

    private val applyTouchArea = Runnable {
        val view = root ?: return@Runnable
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            view.rootSurfaceControl?.setTouchableRegion(Region(touchArea))
            view.requestLayout()
        } else {
            val flag = LayoutParams.FLAG_NOT_TOUCHABLE
            if (touchArea.isEmpty) {
                params.flags = params.flags or flag
            } else {
                params.flags = params.flags and flag.inv()
                params.x = touchArea.left
                params.width = touchArea.width()
                params.height = touchArea.bottom
                content?.translationX = -touchArea.left.toFloat()
            }
            update()
        }
    }

    private fun update() {
        root?.let { windowManager.updateViewLayout(it, params) }
    }

    private companion object {
        const val WINDOW_HEIGHT_DP = 720
        const val SHRINK_DELAY_MS = 450L
        val canRestrictTouches = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }
}
