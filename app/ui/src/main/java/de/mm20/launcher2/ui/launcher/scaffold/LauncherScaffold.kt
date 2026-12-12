package de.mm20.launcher2.ui.launcher.scaffold

import android.app.WallpaperManager
import android.view.animation.PathInterpolator
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.draggable2D
import androidx.compose.foundation.gestures.rememberDraggable2DState
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.waterfall
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeCap.Companion
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.preferences.KeyboardFilterBarItem
import de.mm20.launcher2.preferences.SearchBarStyle
import de.mm20.launcher2.search.SearchFilters
import de.mm20.launcher2.searchactions.actions.SearchAction
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.animation.FixedDurationScale
import de.mm20.launcher2.ui.component.SearchBarLevel
import de.mm20.launcher2.ui.ktx.toPixels
import de.mm20.launcher2.ui.launcher.SharedLauncherActivity
import de.mm20.launcher2.ui.launcher.helper.WallpaperBlur
import de.mm20.launcher2.ui.launcher.scaffold.animation.Offset3D
import de.mm20.launcher2.ui.launcher.scaffold.animation.PushScaffoldAnimationController
import de.mm20.launcher2.ui.launcher.scaffold.animation.RubberbandScaffoldAnimationController
import de.mm20.launcher2.ui.launcher.scaffold.animation.ScaffoldAnimationController
import de.mm20.launcher2.ui.launcher.scaffold.animation.ZoomInScaffoldAnimationController
import de.mm20.launcher2.ui.launcher.scaffold.components.ScaffoldComponent
import de.mm20.launcher2.ui.launcher.scaffold.components.SearchComponent
import de.mm20.launcher2.ui.launcher.search.SearchVM
import de.mm20.launcher2.ui.launcher.search.filters.KeyboardFilterBar
import de.mm20.launcher2.ui.launcher.searchbar.LauncherSearchBar
import androidx.compose.runtime.key
import androidx.compose.ui.draw.drawBehind
import de.mm20.launcher2.ui.theme.transparency.transparency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue
import kotlin.math.pow
import kotlin.math.roundToInt

enum class ScaffoldAnimation {
    Rubberband,
    Push,
    ZoomIn,
}

internal data class ScaffoldGesture(
    val component: ScaffoldComponent,
    val animation: ScaffoldAnimation,
)

enum class SearchBarPosition {
    Top,
    Bottom,
}

internal data class ScaffoldConfiguration(
    /**
     * The main component
     */
    val homeComponent: ScaffoldComponent,
    /**
     * Search component that is activated when the search bar is tapped.
     */
    val searchComponent: SearchComponent,
    val swipeUp: ScaffoldGesture? = null,
    val swipeDown: ScaffoldGesture? = null,
    val swipeLeft: ScaffoldGesture? = null,
    val swipeRight: ScaffoldGesture? = null,
    val doubleTap: ScaffoldGesture? = null,
    val longPress: ScaffoldGesture? = null,
    val homeButton: ScaffoldGesture? = null,
    /**
     * Position of the search bar
     */
    val searchBarPosition: SearchBarPosition = SearchBarPosition.Top,
    val searchBarStyle: SearchBarStyle = SearchBarStyle.Hidden,
    /**
     * If true, the search bar does not scroll out of view
     */
    val fixedSearchBar: Boolean = false,
    /**
     * The color that is used as background for secondary pages.
     */
    val backgroundColor: Color,
    /**
     * Wallpaper blur radius. 0 to disable.
     */
    val wallpaperBlurRadius: Dp = 32.dp,
    /**
     * Show the navigation bar
     */
    val showNavBar: Boolean = true,
    val darkNavBarIcons: Boolean = false,
    /**
     * Show the status bar
     */
    val showStatusBar: Boolean = true,
    val darkStatusBarIcons: Boolean = false,
    /**
     * Finishes the activity when back is pressed while on home component.
     * Used for assistant mode.
     */
    val finishOnBack: Boolean = false,
    val darkSearchBar: Boolean = false,
) {
    val searchBarTap = ScaffoldGesture(
        component = searchComponent,
        animation = ScaffoldAnimation.ZoomIn,
    )

    /**
     * Returns true if the given config prevents the user from accessing search or settings,
     * so that the user is locked out and the launcher is soft-bricked
     */
    fun isUseless(): Boolean {
        return searchBarStyle == SearchBarStyle.Hidden &&
                listOfNotNull(
                    swipeUp,
                    swipeDown,
                    swipeLeft,
                    swipeRight,
                    doubleTap,
                    longPress,
                    homeButton,
                ).none { it.component.showSearchBar }
    }
}

private operator fun ScaffoldConfiguration.get(gesture: Gesture): ScaffoldGesture? {
    return when (gesture) {
        Gesture.SwipeUp -> swipeUp
        Gesture.SwipeDown -> swipeDown
        Gesture.SwipeLeft -> swipeLeft
        Gesture.SwipeRight -> swipeRight
        Gesture.DoubleTap -> doubleTap
        Gesture.LongPress -> longPress
        Gesture.HomeButton -> homeButton
        Gesture.TapSearchBar -> searchBarTap
    }
}

enum class Gesture(val orientation: Orientation?) {
    SwipeUp(Orientation.Vertical),
    SwipeDown(Orientation.Vertical),
    SwipeLeft(Orientation.Horizontal),
    SwipeRight(Orientation.Horizontal),
    DoubleTap(null),
    LongPress(null),
    TapSearchBar(null),
    HomeButton(null),
}

internal class LauncherScaffoldState(
    private val config: ScaffoldConfiguration,
    val size: Size,
    private val touchSlop: Float,
    /**
     * The threshold (in px) where a rubberband gesture is considered to be over the threshold
     * (releasing it would snap to the next page)
     */
    private val rubberbandThreshold: Float,
    /**
     * The minimum velocity (in px/s) where a fling will snap to the next page, regardless of the
     * current offset.
     */
    private val velocityThreshold: Float,
    private val maxSearchBarOffset: Float,
    private val onHapticFeedback: (HapticFeedbackType) -> Unit,
    initialGesture: Gesture? = null,
    initialIsLocked: Boolean = false,
    initialIsSearchBarHidden: Boolean = false,
    private val coroutineScope: CoroutineScope,
) {
    private val rubberbandAnimationController = RubberbandScaffoldAnimationController(
        rubberbandThreshold = rubberbandThreshold,
        velocityThreshold = velocityThreshold,
    )
    private val pushAnimationController = PushScaffoldAnimationController(
        velocityThreshold = velocityThreshold,
    )

    private fun getAnimationController(animation: ScaffoldAnimation?): ScaffoldAnimationController? {
        return when (animation) {
            ScaffoldAnimation.Rubberband -> rubberbandAnimationController
            ScaffoldAnimation.Push -> pushAnimationController
            ScaffoldAnimation.ZoomIn -> ZoomInScaffoldAnimationController
            null -> null
        }
    }

    private fun getAnimationController(gesture: Gesture?): ScaffoldAnimationController? {
        val animation = gesture?.let { config[it]?.animation }
        return getAnimationController(animation)
    }

    private val initialOffset3D: Offset3D = initialGesture?.let { gesture ->
        getAnimationController(config[gesture]?.animation)?.initialOffset(gesture, size)
    } ?: Offset3D.Zero

    private val currentPage: ScaffoldPage
        get() = if (isSettledOnSecondaryPage) ScaffoldPage.Secondary else ScaffoldPage.Home

    private var currentOffset3D by mutableStateOf(initialOffset3D)

    val currentOffset: Offset
        get() = currentOffset3D.toOffset2D()
    val currentZOffset: Float
        get() = currentOffset3D.z
    var currentGesture by mutableStateOf<Gesture?>(initialGesture)
        private set

    /**
     * True if the search is animating to open after tapping the search bar or performing a tap gesture.
     */
    private var isOpeningSearch by mutableStateOf(false)
    val currentSearchBarOffset by derivedStateOf {
        val base = when {
            currentComponent?.showSearchBar == false -> homePageSearchBarOffset
            else -> homePageSearchBarOffset * (1 - currentProgress) + secondaryPageSearchBarOffset * currentProgress
        }
        base + if (currentAnimation == ScaffoldAnimation.Rubberband && !isOpeningSearch) currentOffset.y else 0f
    }
    private var homePageSearchBarOffset by mutableFloatStateOf(0f)
    private var secondaryPageSearchBarOffset by mutableFloatStateOf(0f)

    var isSearchBarFocused by mutableStateOf(config.homeComponent is SearchComponent)

    val statusBarScrim by derivedStateOf {
        !isAtTop
    }

    val navBarScrim by derivedStateOf {
        !isAtBottom
    }

    val darkStatusBarIcons by derivedStateOf {
        val isLightBackground = config.backgroundColor.luminance() > 0.5f
        when {
            statusBarScrim -> isLightBackground
            currentProgress < 0.5f && !config.homeComponent.drawBackground -> {
                config.darkStatusBarIcons
            }

            currentProgress >= 0.5f && currentComponent?.drawBackground == false -> {
                config.darkStatusBarIcons
            }

            else -> {
                isLightBackground
            }
        }
    }
    val darkNavBarIcons by derivedStateOf {
        val isLightBackground = config.backgroundColor.luminance() > 0.5f
        when {
            navBarScrim -> isLightBackground
            currentProgress < 0.5f && !config.homeComponent.drawBackground -> {
                config.darkNavBarIcons
            }

            currentProgress >= 0.5f && currentComponent?.drawBackground == false -> {
                config.darkNavBarIcons
            }

            else -> {
                isLightBackground
            }
        }
    }

    val isAtTop by derivedStateOf {
        val component = if (!isSettledOnSecondaryPage) null else currentComponent
        (component?.isAtTop?.value ?: config.homeComponent.isAtTop.value) != false
    }

    val isAtBottom by derivedStateOf {
        val component = if (!isSettledOnSecondaryPage) null else currentComponent
        (component?.isAtBottom?.value ?: config.homeComponent.isAtBottom.value) != false
    }

    val searchBarLevel by derivedStateOf {
        val component = currentComponent

        val homeLevel = if (config.searchBarPosition == SearchBarPosition.Top) {
            when (config.homeComponent.isAtTop.value) {
                true if config.homeComponent.drawBackground -> SearchBarLevel.Active
                true -> SearchBarLevel.Resting
                false -> SearchBarLevel.Raised
                null -> null
            }
        } else {
            when (config.homeComponent.isAtBottom.value) {
                true if config.homeComponent.drawBackground -> SearchBarLevel.Active
                true -> SearchBarLevel.Resting
                false -> SearchBarLevel.Raised
                null -> null
            }
        }

        val secondaryLevel = if (config.searchBarPosition == SearchBarPosition.Top) {
            when (component?.isAtTop?.value) {
                true if (component.drawBackground) -> SearchBarLevel.Active
                true -> SearchBarLevel.Resting
                false -> SearchBarLevel.Raised
                null -> null
            }
        } else {
            when (component?.isAtBottom?.value) {
                true if (component.drawBackground) -> SearchBarLevel.Active
                true -> SearchBarLevel.Resting
                false -> SearchBarLevel.Raised
                null -> null
            }
        }

        when (currentProgress) {
            0f -> homeLevel ?: SearchBarLevel.Active
            1f -> secondaryLevel ?: homeLevel ?: SearchBarLevel.Active
            else if homeLevel != null && secondaryLevel != null -> maxOf(homeLevel, secondaryLevel)
            else if homeLevel != null -> homeLevel
            else -> SearchBarLevel.Active
        }
    }

    /**
     * True if any page is open, false if on home page.
     */
    var isSettledOnSecondaryPage by mutableStateOf(initialGesture != null)
        private set

    /**
     * 0..1 current progress
     * 0: home page
     * 1: any other page
     */
    val currentProgress by derivedStateOf {
        val dir = currentGesture ?: return@derivedStateOf 0f
        val controller = getAnimationController(dir) ?: return@derivedStateOf 0f
        controller.calculateProgress(
            direction = dir,
            offset = currentOffset3D,
            currentPage = currentPage,
            size = size,
        )
    }

    val currentAnimation by derivedStateOf {
        val dir = currentGesture ?: return@derivedStateOf null
        config[dir]?.animation
    }

    val currentComponent by derivedStateOf {
        val dir = currentGesture ?: return@derivedStateOf null
        config[dir]?.component
    }

    /**
     * The timestamp (millis) when a sticky component can be dismissed on drag end.
     * Before this timestamp, the page does not change even if the drag is over the threshold.
     */
    private var unstickTimer = Animatable(0f)

    val unstickProgress by derivedStateOf { unstickTimer.value }

    private val offsetAnimatable =
        Animatable(Offset3D.Zero, Offset3D.VectorConverter)

    private suspend fun animateOffset3DTo(
        target: Offset3D,
        initialVelocity: Offset3D = Offset3D.Zero,
        animationSpec: AnimationSpec<Offset3D> = spring(),
    ) {
        offsetAnimatable.snapTo(currentOffset3D)
        offsetAnimatable.animateTo(
            target,
            animationSpec = animationSpec,
            initialVelocity = initialVelocity,
        ) {
            currentOffset3D = this.value
        }
    }

    private val searchBarAnimatable =
        Animatable(0f, Float.VectorConverter)

    var isDragged by mutableStateOf(false)
        private set

    suspend fun onDragStarted() {
        if (isLocked || currentZOffset > 0f) return
        isDragged = true
        offsetAnimatable.stop()
    }


    fun onDrag(offset: Offset) {
        if (isLocked || currentZOffset > 0f) return
        if (currentGesture == null || (!isSettledOnSecondaryPage && currentOffset.x.absoluteValue <= touchSlop && currentOffset.y.absoluteValue <= touchSlop)) {
            currentGesture = getSwipeDirection(config, offset)
        }

        val direction = currentGesture ?: return

        val gesture = config[direction] ?: return
        val controller = getAnimationController(gesture.animation) ?: return

        val previousTargetPage = controller.calculateTargetPage(
            direction,
            currentOffset3D,
            Velocity.Zero,
            currentPage,
            size
        )

        val targetOffset = controller.calculateOffset(
            direction = direction,
            currentOffset = currentOffset3D,
            delta = Offset3D.from2D(offset),
            currentPage = currentPage,
            size = size,
            isAtTop = isAtTop,
            isAtBottom = isAtBottom,
        )
        currentOffset3D = targetOffset

        val targetPage = controller.calculateTargetPage (
            direction,
            targetOffset,
            Velocity.Zero,
            currentPage,
            size
        )

        if (targetPage != previousTargetPage) {
            onHapticFeedback(controller.getHapticFeedbackType())

            if (currentComponent?.isSticky == true && currentAnimation == ScaffoldAnimation.Rubberband) {
                if (targetPage != currentPage) {
                    coroutineScope.launch {
                        unstickTimer.snapTo(0f)
                        withContext(FixedDurationScale) {
                            unstickTimer.animateTo(1f, tween(300))
                        }
                        onHapticFeedback(HapticFeedbackType.LongPress)
                    }
                } else {
                    coroutineScope.launch {
                        unstickTimer.snapTo(0f)
                    }
                }
            }
        }
    }

    private fun getSwipeDirection(config: ScaffoldConfiguration, offset: Offset): Gesture? {
        when {
            (offset.x >= 0 && offset.y >= 0) -> {
                return if (offset.x > offset.y && config.swipeRight != null) {
                    Gesture.SwipeRight
                } else if (offset.x < offset.y && config.swipeDown != null && isAtTop) {
                    Gesture.SwipeDown
                } else {
                    null
                }
            }

            (offset.x < 0 && offset.y < 0) -> {
                return if (offset.x < offset.y && config.swipeLeft != null) {
                    Gesture.SwipeLeft
                } else if (offset.x > offset.y && config.swipeUp != null && isAtBottom) {
                    Gesture.SwipeUp
                } else {
                    null
                }
            }

            (offset.x >= 0 && offset.y < 0) -> {
                return if (offset.x > -offset.y && config.swipeRight != null) {
                    Gesture.SwipeRight
                } else if (offset.x < -offset.y && config.swipeUp != null && isAtBottom) {
                    Gesture.SwipeUp
                } else {
                    null
                }
            }

            (offset.x < 0 && offset.y >= 0) -> {
                return if (offset.x < -offset.y && config.swipeLeft != null) {
                    Gesture.SwipeLeft
                } else if (offset.x > -offset.y && config.swipeDown != null && isAtTop) {
                    Gesture.SwipeDown
                } else {
                    null
                }
            }
        }
        return null
    }

    /**
     * Called when the drag gesture is stopped.
     * This will perform the fling animation and snap to the next page if needed.
     * @param velocity The velocity at the end of the drag gesture.
     * @param disallowPageChange If true, the page will not change even if the velocity is over the threshold.
     */
    suspend fun onDragStopped(velocity: Velocity, disallowPageChange: Boolean = false) {
        isDragged = false
        if (isLocked || currentZOffset > 0f) return
        val velocity = when {
            !isAtTop && !isAtBottom -> velocity.copy(y = 0f)
            !isAtTop -> velocity.copy(y = velocity.y.coerceAtMost(0f))
            !isAtBottom -> velocity.copy(y = velocity.y.coerceAtLeast(0f))
            else -> velocity
        }
        if (currentGesture == null) {
            currentOffset3D = Offset3D.Zero
        }
        val direction = currentGesture ?: return
        val wasPageOpen = isSettledOnSecondaryPage

        val gesture = config[direction] ?: return

        val controller = getAnimationController(gesture.animation) ?: return
        val currentOffset3DValue = currentOffset3D

        val canChangePages = if (currentAnimation == ScaffoldAnimation.Rubberband) {
            currentComponent?.isSticky != true || unstickTimer.value == 1f
        } else {
            true
        }
        unstickTimer.snapTo(0f)

        val targetPage = if (disallowPageChange || !canChangePages) {
            currentPage
        } else {
            controller.calculateTargetPage(
                direction = direction,
                offset = currentOffset3DValue,
                velocity = velocity,
                currentPage = currentPage,
                size = size,
            )
        }
        isSettledOnSecondaryPage = targetPage == ScaffoldPage.Secondary

        val targetOffset = controller.calculateTargetOffset(
            direction = direction,
            targetPage = targetPage,
            size = size,
        )

        val didPageChange = isSettledOnSecondaryPage != wasPageOpen
        if (didPageChange) {
            onHapticFeedback(controller.getHapticFeedbackType())
        }


        val settleTarget = currentOffset3D.copy(x = targetOffset.x, y = targetOffset.y)
        if (didPageChange) {
            transitionToPage(
                targetPage = if (isSettledOnSecondaryPage) ScaffoldPage.Secondary else ScaffoldPage.Home,
                component = gesture.component,
            ) {
                animateOffset3DTo(
                    target = settleTarget,
                    initialVelocity = Offset3D(velocity.x, velocity.y, 0f),
                )
            }
        } else {
            animateOffset3DTo(
                target = settleTarget,
                initialVelocity = Offset3D(velocity.x, velocity.y, 0f),
            )
        }

        if (!isSettledOnSecondaryPage) currentGesture = null
    }

    suspend fun onDoubleTap() {
        performTapGesture(Gesture.DoubleTap)
    }

    suspend fun onLongPress() {
        performTapGesture(Gesture.LongPress)
    }

    suspend fun onHomeButtonPress() {
        performTapGesture(Gesture.HomeButton)

    }

    suspend fun onSearchBarTap() {
        if (currentComponent is SearchComponent) return
        openSearch()
    }

    /**
     * Called by components to notify the scaffold that a child component has been scrolled vertically.
     * Used to update the search bar position and visibility.
     * Note that we aren't interested in horizontal scroll events.
     *
     * @param delta The y delta of the scroll event, in pixels.
     */
    fun onComponentScroll(delta: Float) {
        if (isSearchBarHidden || config.fixedSearchBar) return
        if (isSettledOnSecondaryPage) {
            secondaryPageSearchBarOffset = if (config.searchBarPosition == SearchBarPosition.Top) {
                (secondaryPageSearchBarOffset - delta).coerceIn(-maxSearchBarOffset, 0f)
            } else {
                (secondaryPageSearchBarOffset + delta).coerceIn(0f, maxSearchBarOffset)
            }
        } else {
            homePageSearchBarOffset = if (config.searchBarPosition == SearchBarPosition.Top) {
                (homePageSearchBarOffset - delta).coerceIn(-maxSearchBarOffset, 0f)
            } else {
                (homePageSearchBarOffset + delta).coerceIn(0f, maxSearchBarOffset)
            }
        }
    }

    fun setProgress(progress: Float) {
        val gesture = currentGesture ?: return
        val anim = currentAnimation ?: return

        when (gesture) {
            Gesture.TapSearchBar, Gesture.DoubleTap, Gesture.LongPress -> {
                currentOffset3D = Offset3D(z = progress)
            }

            else -> {
                val x = when (gesture) {
                    Gesture.SwipeLeft -> -1f
                    Gesture.SwipeRight -> 1f
                    else -> 0f
                }
                val y = when (gesture) {
                    Gesture.SwipeUp -> -1f
                    Gesture.SwipeDown -> 1f
                    else -> 0f
                }

                currentOffset3D = if (anim == ScaffoldAnimation.Push) {
                    Offset3D(
                        x * size.width * progress,
                        y * size.height * progress
                    )
                } else {
                    Offset3D(
                        x * rubberbandThreshold * (1f - progress),
                        y * rubberbandThreshold * (1f - progress)
                    )
                }

            }
        }
    }

    private val backInterpolation = PathInterpolator(0f, 0f, 0f, 1f)
    fun onPredictiveBack(progress: Float) {
        if (!isSettledOnSecondaryPage) return
        val controller = getAnimationController(currentAnimation) ?: return

        val progress = backInterpolation.getInterpolation(progress)

        val p = controller.calculatePredictiveBackProgress(progress)

        setProgress(p)
    }

    suspend fun onPredictiveBackCancel() {
        val gesture = currentGesture ?: return
        val anim = currentAnimation ?: return

        if (gesture.orientation == null) {
            animateOffset3DTo(
                currentOffset3D.copy(z = 1f),
                animationSpec = tween(100),
            )
        } else {
            val targetOffset = if (anim == ScaffoldAnimation.Rubberband) {
                Offset.Zero
            } else {
                when (gesture) {
                    Gesture.SwipeLeft -> Offset(-size.width, 0f)
                    Gesture.SwipeRight -> Offset(size.width, 0f)
                    Gesture.SwipeUp -> Offset(0f, -size.height)
                    Gesture.SwipeDown -> Offset(0f, size.height)
                    else -> Offset.Zero
                }
            }

            animateOffset3DTo(currentOffset3D.copy(x = targetOffset.x, y = targetOffset.y))
        }
    }

    /**
     * End the predictive back gesture and return to the home page.
     */
    suspend fun onPredictiveBackEnd() {
        navigateBack()
    }

    suspend fun navigateBack(fast: Boolean = false) {
        val gesture = currentGesture ?: return
        val component = currentComponent ?: return

        unlock()
        isSettledOnSecondaryPage = false

        transitionToPage(ScaffoldPage.Home, component) {
            if (gesture.orientation == null) {
                animateOffset3DTo(
                    Offset3D.Zero,
                    animationSpec = tween(100),
                )
            } else {
                animateOffset3DTo(
                    Offset3D.Zero,
                    animationSpec = if (fast) tween(150) else spring(),
                )
            }
        }
    }

    private suspend fun performTapGesture(gesture: Gesture) {
        val component = config[gesture]?.component ?: return

        if (component.hapticFeedback) onHapticFeedback(HapticFeedbackType.LongPress)

        if (component is SearchComponent && gesture != Gesture.TapSearchBar) {
            openSearch()
            return
        }
        currentGesture = gesture

        currentOffset3D = currentOffset3D.copy(z = 0f)
        transitionToPage(ScaffoldPage.Secondary, component) {
            animateOffset3DTo(
                Offset3D(z = 1f),
                animationSpec = tween(350),
            )
            isSettledOnSecondaryPage = true
        }
    }

    private suspend fun transitionToPage(
        targetPage: ScaffoldPage,
        component: ScaffoldComponent,
        animate: suspend () -> Unit,
    ) = withContext(NonCancellable) {
        when (targetPage) {
            ScaffoldPage.Secondary -> {
                config.homeComponent.onPreDismiss(this@LauncherScaffoldState)
                component.onPreActivate(this@LauncherScaffoldState)
            }

            ScaffoldPage.Home -> {
                component.onPreDismiss(this@LauncherScaffoldState)
                config.homeComponent.onPreActivate(this@LauncherScaffoldState)
            }
        }

        animate()

        when (targetPage) {
            ScaffoldPage.Secondary -> {
                component.onActivate(this@LauncherScaffoldState)
                config.homeComponent.onDismiss(this@LauncherScaffoldState)
                homePageSearchBarOffset = 0f
            }

            ScaffoldPage.Home -> {
                config.homeComponent.onActivate(this@LauncherScaffoldState)
                component.onDismiss(this@LauncherScaffoldState)
                currentGesture = null
                secondaryPageSearchBarOffset = 0f
            }
        }
    }

    private suspend fun openSearch() {
        if (currentComponent != null && currentComponent !is SearchComponent) {
            navigateBack(fast = true)
        }

        if (config.homeComponent is SearchComponent) {
            return
        }

        // If there is any swipe gesture that is a SearchComponent, this takes precedence over the tap
        // This allows to close the search with a reversed swipe
        val gestures =
            listOf(Gesture.SwipeDown, Gesture.SwipeUp, Gesture.SwipeLeft, Gesture.SwipeRight)
        val gesture = gestures.find { config[it]?.component is SearchComponent }

        if (gesture == null) {
            performTapGesture(Gesture.TapSearchBar)
            return
        }
        isOpeningSearch = true
        navigateToPage(gesture)
        isOpeningSearch = false
    }

    suspend fun navigateToPage(gesture: Gesture) {
        currentGesture = gesture
        val anim = config[gesture]?.animation ?: return
        val component = config[gesture]!!.component

        transitionToPage(ScaffoldPage.Secondary, component) {
            if (anim == ScaffoldAnimation.Rubberband) {
                val targetOffset = when (gesture) {
                    Gesture.SwipeLeft -> Offset(-rubberbandThreshold, 0f)
                    Gesture.SwipeRight -> Offset(rubberbandThreshold, 0f)
                    Gesture.SwipeUp -> Offset(0f, -rubberbandThreshold)
                    Gesture.SwipeDown -> Offset(0f, rubberbandThreshold)
                    else -> Offset.Zero
                }

                animateOffset3DTo(currentOffset3D.copy(x = targetOffset.x, y = targetOffset.y))
                isSettledOnSecondaryPage = true
                animateOffset3DTo(currentOffset3D.copy(x = 0f, y = 0f))
            } else {
                val targetOffset = when (gesture) {
                    Gesture.SwipeLeft -> Offset(-size.width, 0f)
                    Gesture.SwipeRight -> Offset(size.width, 0f)
                    Gesture.SwipeUp -> Offset(0f, -size.height)
                    Gesture.SwipeDown -> Offset(0f, size.height)
                    else -> Offset.Zero
                }
                animateOffset3DTo(currentOffset3D.copy(x = targetOffset.x, y = targetOffset.y))
                isSettledOnSecondaryPage = true
            }
        }
    }

    suspend fun reset() {
        isSearchBarFocused = false
        currentOffset3D = Offset3D.Zero
        unlock()
        isSettledOnSecondaryPage = false

        currentComponent?.let {
            transitionToPage(ScaffoldPage.Home, it) {
                // No extra animation required on reset.
            }
        }
    }

    /**
     * If true, all gestures are ignored.
     */
    var isLocked by mutableStateOf(initialIsLocked)
        private set
    var isSearchBarHidden by mutableStateOf(initialIsSearchBarHidden)
        private set

    /**
     * Lock the scaffold to the current page, disable all gestures and animations.
     * Optionally hide the search bar.
     */
    suspend fun lock(hideSearchBar: Boolean = false) {
        isLocked = true
        if (hideSearchBar) {
            isSearchBarHidden = true
            searchBarAnimatable.snapTo(currentSearchBarOffset)
            searchBarAnimatable.animateTo(
                if (config.searchBarPosition == SearchBarPosition.Bottom) maxSearchBarOffset else -maxSearchBarOffset,
                tween(500)
            ) {
                if (isSettledOnSecondaryPage) {
                    secondaryPageSearchBarOffset = this.value
                } else {
                    homePageSearchBarOffset = this.value
                }
            }
        }
    }

    suspend fun unlock() {
        isLocked = false
        if (isSearchBarHidden) {
            isSearchBarHidden = false
            resetSearchBarOffset()
        }
    }

    suspend fun resetSearchBarOffset() {
        searchBarAnimatable.snapTo(currentSearchBarOffset)
        searchBarAnimatable.animateTo(
            0f,
            tween(500)
        ) {
            if (isSettledOnSecondaryPage) {
                secondaryPageSearchBarOffset = this.value
            } else {
                homePageSearchBarOffset = this.value
            }
        }
    }
}

@Composable
internal fun LauncherScaffold(
    modifier: Modifier,
    config: ScaffoldConfiguration,
) {
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = LocalActivity.current as ComponentActivity
    val view = LocalView.current

    val density = LocalDensity.current
    val systemBarInsets = WindowInsets.displayCutout
        .union(WindowInsets.waterfall)
        .let { if (config.showStatusBar) it.union(WindowInsets.statusBars) else it }
        .let { if (config.showNavBar) it.union(WindowInsets.navigationBars) else it }

    val searchVM = viewModel<SearchVM>()
    val searchActions = searchVM.searchActionResults
    val highlightedResult by searchVM.bestMatch
    val filters by searchVM.filters
    val filterBar by searchVM.filterBar.collectAsState(false)
    val filterBarItems by searchVM.filterBarItems.collectAsState(emptyList())
    val launchOnEnter by searchVM.launchOnEnter.collectAsState(false)

    BoxWithConstraints(
        modifier = modifier,
    ) {
        val width = this.maxWidth
        val height = this.maxHeight
        val widthPx = width.toPixels()
        val heightPx = height.toPixels()

        val touchSlop = LocalViewConfiguration.current.touchSlop
        val minFlingVelocity = 125.dp.toPixels()
        val rubberbandThreshold = 64.dp.toPixels()
        val maxSearchBarOffset = (
                if (config.searchBarPosition == SearchBarPosition.Top) systemBarInsets.getTop(
                    density
                )
                else systemBarInsets.getBottom(density)
                ) + 128.dp.toPixels()

        val hapticFeedback = LocalHapticFeedback.current

        val state =
            rememberSaveable(
                widthPx, heightPx, touchSlop, rubberbandThreshold, minFlingVelocity, config,
                saver = listSaver(
                    save = {
                        listOf(
                            it.currentGesture,
                            it.isSearchBarHidden,
                            it.isLocked,
                        )
                    },
                    restore = {
                        LauncherScaffoldState(
                            config = config,
                            size = Size(widthPx, heightPx),
                            touchSlop = touchSlop,
                            rubberbandThreshold = rubberbandThreshold,
                            velocityThreshold = minFlingVelocity,
                            maxSearchBarOffset = maxSearchBarOffset,
                            onHapticFeedback = {
                                hapticFeedback.performHapticFeedback(it)
                            },
                            initialGesture = it[0] as Gesture?,
                            initialIsSearchBarHidden = it[1] as Boolean,
                            initialIsLocked = it[2] as Boolean,
                            coroutineScope = scope,
                        )
                    }
                )
            ) {
                LauncherScaffoldState(
                    config = config,
                    size = Size(widthPx, heightPx),
                    touchSlop = touchSlop,
                    rubberbandThreshold = rubberbandThreshold,
                    velocityThreshold = minFlingVelocity,
                    maxSearchBarOffset = maxSearchBarOffset,
                    onHapticFeedback = {
                        hapticFeedback.performHapticFeedback(it)
                    },
                    coroutineScope = scope,
                )
            }

        LaunchedEffect(state.isAtTop, state.isAtBottom) {
            if (state.currentProgress > 0f && state.currentProgress < 1f) {
                return@LaunchedEffect
            }
            when (state.currentComponent?.reverseScrolling) {
                true -> if (state.isAtBottom) state.resetSearchBarOffset()
                false -> if (state.isAtTop) state.resetSearchBarOffset()
                else -> {}
            }
        }

        val searchBarHeight by animateDpAsState(
            if (state.isSearchBarHidden) 0.dp
            else if (searchActions.isEmpty()) 56.dp
            else 104.dp
        )

        val isSearchSettledForFilterBar by remember(state, config.homeComponent) {
            derivedStateOf {
                state.currentProgress == 1f && state.currentComponent is SearchComponent ||
                        state.currentProgress == 0f && config.homeComponent is SearchComponent
            }
        }
        val showFilterBarSlot = isSearchSettledForFilterBar && filterBar

        val hasProgress by remember(state) { derivedStateOf { state.currentProgress > 0f } }
        val showUnstick by remember(state) { derivedStateOf { state.unstickProgress > 0f } }
        val unstickAtTop by remember(state) { derivedStateOf { state.currentOffset.y > 0f } }

        LaunchedEffect(state) {
            config.homeComponent.onPreActivate(state)
            config.homeComponent.onActivate(state)

            val activity = (activity as? SharedLauncherActivity) ?: return@LaunchedEffect

            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    if (activity.pauseTime > 0L && System.currentTimeMillis() - activity.pauseTime < 50L && activity.isNewIntent) {
                        if (!state.isLocked) {
                            if (state.currentProgress > 0f) {
                                state.onPredictiveBackEnd()
                            } else {
                                state.onHomeButtonPress()
                            }
                        } else {
                            activity.onBackPressedDispatcher.onBackPressed()
                        }
                    } else if (activity.pauseTime > 0L && System.currentTimeMillis() - activity.pauseTime > 5000L) {
                        if (!state.isLocked) {
                            if (state.currentComponent?.survivesPause != true) {
                                state.reset()
                            }
                            searchVM.reset()
                        }
                    }
                    awaitCancellation()
                } finally {
                    activity.pauseTime = System.currentTimeMillis()
                    activity.pauseOnHome = !state.isSettledOnSecondaryPage
                }
            }
        }


        val lastInsetsState = remember(activity, view) {
            object {
                var lightStatus: Boolean? = null
                var lightNav: Boolean? = null
                var showStatus: Boolean? = null
                var showNav: Boolean? = null
            }
        }
        LaunchedEffect(
            config.showStatusBar,
            config.showNavBar,
            activity,
            view,
            state.darkStatusBarIcons,
            state.darkNavBarIcons,
        ) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val insetsController = WindowInsetsControllerCompat(activity.window, view)
                if (lastInsetsState.lightStatus != state.darkStatusBarIcons) {
                    insetsController.isAppearanceLightStatusBars = state.darkStatusBarIcons
                    lastInsetsState.lightStatus = state.darkStatusBarIcons
                }
                if (lastInsetsState.lightNav != state.darkNavBarIcons) {
                    insetsController.isAppearanceLightNavigationBars = state.darkNavBarIcons
                    lastInsetsState.lightNav = state.darkNavBarIcons
                }
                if (lastInsetsState.showStatus != config.showStatusBar) {
                    if (config.showStatusBar) {
                        insetsController.show(WindowInsetsCompat.Type.statusBars())
                    } else {
                        insetsController.hide(WindowInsetsCompat.Type.statusBars())
                    }
                    lastInsetsState.showStatus = config.showStatusBar
                }
                if (lastInsetsState.showNav != config.showNavBar) {
                    if (config.showNavBar) {
                        insetsController.show(WindowInsetsCompat.Type.navigationBars())
                    } else {
                        insetsController.hide(WindowInsetsCompat.Type.navigationBars())
                    }
                    lastInsetsState.showNav = config.showNavBar
                }
            }
        }

        if (config.wallpaperBlurRadius > 0.dp) {
            val maxRadius = config.wallpaperBlurRadius.toPixels()
            WallpaperBlur { (maxRadius * state.currentProgress).toInt() }
        }

        if (!config.finishOnBack || hasProgress) {
            PredictiveBackHandler {
                try {
                    state.lock()
                    it.collect {
                        state.onPredictiveBack(it.progress)
                    }
                    scope.launch { state.onPredictiveBackEnd() }
                } catch (_: CancellationException) {
                    scope.launch { state.onPredictiveBackCancel() }
                } finally {
                    state.unlock()
                }
            }
        }

        val nestedScrollConnection = remember(state) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput) return Offset.Zero

                    if (state.currentProgress != 0f && state.currentProgress != 1f) {
                        state.onDrag(available)
                        return available
                    }

                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (source == NestedScrollSource.UserInput) {
                        state.onDrag(available)
                        return available
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    return super.onPreFling(available)
                }

                override suspend fun onPostFling(
                    consumed: Velocity,
                    available: Velocity
                ): Velocity {

                    if (state.currentProgress > 0f && !state.isSettledOnSecondaryPage) {
                        state.onDragStopped(available)
                        return available
                    } else if (state.currentProgress < 1f && state.isSettledOnSecondaryPage) {
                        state.onDragStopped(available)
                        return available
                    } else {
                        state.onDragStopped(available, disallowPageChange = true)
                        return available
                    }
                }
            }
        }

        var draggableOrientation by remember {
            mutableStateOf(state.currentGesture?.orientation)
        }

        LaunchedEffect(state.isSettledOnSecondaryPage) {
            if (!state.isSettledOnSecondaryPage) {
                draggableOrientation = null
            } else {
                draggableOrientation = state.currentGesture?.orientation
            }
        }


        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
                .draggable2D(
                    state = rememberDraggable2DState {
                        state.onDrag(it)
                    },
                    enabled = draggableOrientation == null,
                    onDragStarted = {
                        scope.launch {
                            state.onDragStarted()
                        }
                    },
                    onDragStopped = { velocity ->
                        scope.launch {
                            state.onDragStopped(velocity)
                        }
                    }
                )
                .draggable(
                    state = rememberDraggableState {
                        state.onDrag(Offset(0f, it))
                    },
                    orientation = Orientation.Vertical,
                    enabled = draggableOrientation == Orientation.Vertical,
                    onDragStarted = {
                        scope.launch {
                            state.onDragStarted()
                        }
                    },
                    onDragStopped = { velocity ->
                        scope.launch {
                            state.onDragStopped(Velocity(0f, velocity))
                        }
                    },
                )
                .draggable(
                    state = rememberDraggableState {
                        state.onDrag(Offset(it, 0f))
                    },
                    orientation = Orientation.Horizontal,
                    enabled = draggableOrientation == Orientation.Horizontal,
                    onDragStarted = {
                        scope.launch {
                            state.onDragStarted()
                        }
                    },
                    onDragStopped = { velocity ->
                        scope.launch {
                            state.onDragStopped(Velocity(velocity, 0f))
                        }
                    }
                )
        ) {
            val searchBarInsets = WindowInsets(
                top = if (config.searchBarPosition == SearchBarPosition.Top) searchBarHeight + 8.dp else 8.dp,
                bottom = if (config.searchBarPosition == SearchBarPosition.Bottom) searchBarHeight + 8.dp else 8.dp
            )

            val filterBarInsets = WindowInsets(
                bottom = if (showFilterBarSlot && WindowInsets.isImeVisible) 50.dp else 0.dp
            )

            val systemGestureBottomInset =
                WindowInsets.systemGestures.getBottom(LocalDensity.current)

            CompositionLocalProvider(
                LocalScaffoldPage provides ScaffoldPage.Home,
            ) {
                config.homeComponent.Component(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(
                            activity,
                            config.doubleTap,
                            config.longPress,
                            systemGestureBottomInset,
                        ) {
                            detectTapGestures(
                                onDoubleTap = config.doubleTap?.let {
                                    { scope.launch { state.onDoubleTap() } }
                                },
                                onLongPress = config.longPress?.let {
                                    { offset ->
                                        if (offset.y < (size.height - systemGestureBottomInset).toFloat()) {
                                            scope.launch { state.onLongPress() }
                                        }
                                    }
                                },
                                onTap = {
                                    WallpaperManager.getInstance(activity).sendWallpaperCommand(
                                        view.windowToken,
                                        WallpaperManager.COMMAND_TAP,
                                        it.x.toInt(),
                                        it.y.toInt(),
                                        0,
                                        null
                                    )
                                }
                            )
                        }
                        .homePageAnimation(
                            state,
                            if (config.homeComponent.drawBackground) {
                                config.backgroundColor.copy(alpha = MaterialTheme.transparency.background)
                            } else {
                                Color.Transparent
                            }
                        ),
                    insets = systemBarInsets
                        .let { if (config.homeComponent.hasIme) it.union(WindowInsets.ime) else it }
                        .let {
                            if (config.searchBarStyle == SearchBarStyle.Hidden) it else it.add(
                                searchBarInsets
                            )
                        }
                        .asPaddingValues(),
                    state
                )
            }

            SecondaryPage(
                state = state,
                config = config,
                modifier = Modifier
                    .fillMaxSize(),
                insets = systemBarInsets
                    .let { if (state.currentComponent?.hasIme == true) it.union(WindowInsets.ime) else it }
                    .add(searchBarInsets).add(filterBarInsets)
                    .asPaddingValues(),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .searchBarAnimation(
                        state,
                        config,
                        systemBarInsets
                            .let {
                                if (config.searchBarPosition == SearchBarPosition.Bottom) {
                                    it.union(WindowInsets.ime).add(filterBarInsets)
                                } else {
                                    it
                                }
                            }
                            .asPaddingValues()
                    )
            ) {
                LauncherSearchBar(
                    modifier = Modifier
                        .widthIn(max = 916.dp)
                        .align(
                            if (config.searchBarPosition == SearchBarPosition.Top) Alignment.TopCenter
                            else Alignment.BottomCenter
                        ),
                    searchBarOffset = { state.currentSearchBarOffset.roundToInt() },
                    style = config.searchBarStyle,
                    focused = state.isSearchBarFocused,
                    actions = searchActions,
                    level = { state.searchBarLevel },
                    bottomSearchBar = config.searchBarPosition == SearchBarPosition.Bottom,
                    onFocusChange = {
                        if (it) {
                            scope.launch { state.onSearchBarTap() }
                        }
                        state.isSearchBarFocused = it
                    },
                    onKeyboardActionGo = if (launchOnEnter) {
                        { searchVM.launchBestMatchOrAction(activity) }
                    } else null,
                    highlightedAction = highlightedResult as? SearchAction,
                    darkColors = config.darkSearchBar,
                    isSearchOpen = state.currentComponent is SearchComponent && state.isSettledOnSecondaryPage ||
                            config.homeComponent is SearchComponent && !state.isSettledOnSecondaryPage,
                )
            }
            if (showFilterBarSlot) {
                KeyboardFilterBarOverlay(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    filters = filters,
                    onFiltersChange = { searchVM.setFilters(it) },
                    items = filterBarItems,
                )
            }

            CapturedAnimatedVisibility(
                showUnstick,
                modifier = Modifier
                    .systemBarsPadding()
                    .padding(vertical = 28.dp)
                    .align(if (unstickAtTop) Alignment.TopCenter else Alignment.BottomCenter),
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
                Row(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surface)
                        .height(40.dp)
                        .padding(start = 4.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        CircularWavyProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            progress = { state.unstickProgress },
                            stroke = Stroke(
                                width =
                                    with(LocalDensity.current) {
                                        2.dp.toPx()
                                    },
                                cap = StrokeCap.Round,
                            ),
                            trackStroke = Stroke(
                                width =
                                    with(LocalDensity.current) {
                                        2.dp.toPx()
                                    },
                                cap = StrokeCap.Round,
                            )
                        )
                        Icon(
                            painter = painterResource(R.drawable.close_20px),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = null,
                        )
                    }
                    Text(
                        stringResource(
                            if (state.unstickProgress < 1f) R.string.hold_to_close else R.string.release_to_close,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmallEmphasized,
                        modifier = Modifier.animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec()),
                    )
                }
            }
        }


        AnimatedVisibility(
            state.statusBarScrim,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            val scrimColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = MaterialTheme.transparency.background)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to scrimColor,
                            0.85f to scrimColor,
                            1f to scrimColor.copy(alpha = 0f),
                        )
                    )
                    .statusBarsPadding()
            )
        }
        AnimatedVisibility(
            state.navBarScrim,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            val scrimColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = MaterialTheme.transparency.background)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to scrimColor.copy(alpha = 0f),
                            0.15f to scrimColor,
                            1f to scrimColor,
                        )
                    )
                    .navigationBarsPadding()
            )
        }
    }
}

@Composable
private fun SecondaryPage(
    state: LauncherScaffoldState,
    config: ScaffoldConfiguration,
    modifier: Modifier = Modifier,
    insets: PaddingValues,
) {
    val activeComponent = state.currentComponent
    // Lazy-mount on first use (0ms cold start cost!), then retain Search & Widgets slot tables
    // while hiding inactive ones via zero-measure/zero-draw layout(0, 0) so repeat swipes have 0 recomposition!
    val retainedComponents = remember { androidx.compose.runtime.mutableStateListOf<ScaffoldComponent>() }
    if (activeComponent != null &&
        (activeComponent is SearchComponent || activeComponent is de.mm20.launcher2.ui.launcher.scaffold.components.WidgetsComponent) &&
        activeComponent !in retainedComponents
    ) {
        retainedComponents.add(activeComponent)
    }

    val componentsToRender = if (activeComponent != null && activeComponent !in retainedComponents) {
        retainedComponents + activeComponent
    } else {
        retainedComponents
    }
    if (componentsToRender.isEmpty()) return

    val bgColor = config.backgroundColor.copy(alpha = MaterialTheme.transparency.background)

    CompositionLocalProvider(
        LocalScaffoldPage provides ScaffoldPage.Secondary
    ) {
        for (component in componentsToRender) {
            key(component) {
                val isCurrent = component == activeComponent
                val mod = if (isCurrent) {
                    modifier
                        .fillMaxSize()
                        .secondaryPageAnimation(state, bgColor)
                } else {
                    // Keep slot table alive with 0 measure, 0 layout, 0 draw, 0 input cost!
                    Modifier.layout { _, _ -> layout(0, 0) {} }
                }
                component.Component(
                    modifier = mod,
                    insets = insets,
                    state = state,
                )
            }
        }
    }
}

private fun Modifier.homePageAnimation(
    state: LauncherScaffoldState,
    backgroundColor: Color,
): Modifier {
    val dir = state.currentGesture ?: return this.background(backgroundColor)
    val component = state.currentComponent ?: return this.background(backgroundColor)

    if (state.currentAnimation == ScaffoldAnimation.Rubberband) {
        return this then component.homePageModifier(
            state,
            Modifier
                .background(backgroundColor)
                .graphicsLayer {
                    // ModulateAlpha avoids allocating a 12.7MB full-screen Vulkan offscreen FBO on every swipe frame
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    translationX =
                        if (dir.orientation == Orientation.Horizontal) state.currentOffset.x else 0f
                    translationY =
                        if (dir.orientation == Orientation.Vertical) state.currentOffset.y else 0f
                    if (!state.isSettledOnSecondaryPage) {
                        alpha = (1f - state.currentProgress).coerceAtMost(1f)
                        scaleX = 1f - (state.currentProgress * 0.03f)
                        scaleY = 1f - (state.currentProgress * 0.03f)
                    } else {
                        alpha = ((1f - state.currentProgress) * 2f - 1f).coerceAtLeast(0f)
                    }
                }
        )
    }

    if (state.currentAnimation == ScaffoldAnimation.ZoomIn) {
        return this then Modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                scaleX = 1f - (state.currentProgress * 0.03f)
                scaleY = 1f - (state.currentProgress * 0.03f)
                alpha = (1f - state.currentProgress).coerceIn(0f, 1f)
            }
            .background(backgroundColor)
    }

    return this then component.homePageModifier(
        state,
        Modifier
            .background(backgroundColor)
            .graphicsLayer {
                translationX = if (dir.orientation == Orientation.Horizontal) state.currentOffset.x else 0f
                translationY = if (dir.orientation == Orientation.Vertical) state.currentOffset.y else 0f
            })
}

private fun Modifier.secondaryPageAnimation(
    state: LauncherScaffoldState,
    backgroundColor: Color,
): Modifier {
    val dir = state.currentGesture ?: return this
    val component = state.currentComponent ?: return this
    val drawBg = component.drawBackground

    if (state.currentAnimation == ScaffoldAnimation.Rubberband) {
        return this then Modifier
            .drawBehind {
                if (drawBg) {
                    drawRect(backgroundColor.copy(alpha = backgroundColor.alpha * state.currentProgress))
                }
            }
            .graphicsLayer {
                // ModulateAlpha avoids allocating a 12.7MB full-screen Vulkan offscreen FBO during swipe transitions
                compositingStrategy = CompositingStrategy.ModulateAlpha
                translationX =
                    if (dir.orientation == Orientation.Horizontal) state.currentOffset.x else 0f
                translationY =
                    if (dir.orientation == Orientation.Vertical) state.currentOffset.y else 0f
                if (state.isSettledOnSecondaryPage) {
                    alpha = (state.currentProgress).coerceAtMost(1f)
                    scaleX = 1f - ((1f - state.currentProgress) * 0.03f)
                    scaleY = 1f - ((1f - state.currentProgress) * 0.03f)
                } else {
                    alpha = (state.currentProgress * 2f - 1f).coerceAtLeast(0f)
                }
            }
    }
    if (state.currentAnimation == ScaffoldAnimation.ZoomIn) {
        return this then Modifier
            .drawBehind {
                if (drawBg) {
                    drawRect(backgroundColor.copy(alpha = backgroundColor.alpha * state.currentProgress))
                }
            }
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                scaleX = 1f - ((1f - state.currentProgress) * 0.03f)
                scaleY = 1f - ((1f - state.currentProgress) * 0.03f)
                alpha = (state.currentProgress).coerceAtMost(1f)
            }
    }

    return this then Modifier
        .graphicsLayer {
            val baseX = when (state.currentGesture) {
                Gesture.SwipeLeft -> state.size.width
                Gesture.SwipeRight -> -state.size.width
                Gesture.SwipeUp, Gesture.SwipeDown -> 0f
                else -> state.size.width
            }
            val baseY = when (state.currentGesture) {
                Gesture.SwipeUp -> state.size.height
                Gesture.SwipeDown -> -state.size.height
                else -> 0f
            }
            translationX = baseX + if (state.currentGesture?.orientation == Orientation.Horizontal) state.currentOffset.x else 0f
            translationY = baseY + if (state.currentGesture?.orientation == Orientation.Vertical) state.currentOffset.y else 0f
        }
        .drawBehind {
            if (drawBg) {
                drawRect(backgroundColor.copy(alpha = backgroundColor.alpha * state.currentProgress))
            }
        }
}

private fun Modifier.searchBarAnimation(
    state: LauncherScaffoldState,
    config: ScaffoldConfiguration,
    insets: PaddingValues,
): Modifier {
    val offsetFactor = if (config.searchBarPosition == SearchBarPosition.Top) -1f else 1f
    val component = state.currentComponent
    val anim = state.currentAnimation

    val systemBarInset =
        if (config.searchBarPosition == SearchBarPosition.Top) insets.calculateTopPadding() else insets.calculateBottomPadding()

    val modifier = when {
        component?.showSearchBar == false && config.searchBarStyle == SearchBarStyle.Hidden -> {
            Modifier.graphicsLayer {
                alpha = 0f
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
        }
        config.searchBarStyle == SearchBarStyle.Hidden -> {
            val totalDistanceDp = 128.dp + systemBarInset
            Modifier.graphicsLayer {
                val progress = if (anim == ScaffoldAnimation.Rubberband) {
                    (state.currentProgress * 2f).coerceAtMost(1f)
                } else {
                    state.currentProgress
                }
                translationY = offsetFactor * (1f - progress).pow(2) * totalDistanceDp.toPx()
            }
        }
        else -> Modifier
    }

    return this then (component?.searchBarModifier(state, modifier)
        ?: modifier) then Modifier.padding(insets)
}

@Composable
private fun KeyboardFilterBarOverlay(
    modifier: Modifier = Modifier,
    filters: SearchFilters,
    onFiltersChange: (SearchFilters) -> Unit,
    items: List<KeyboardFilterBarItem>,
) {
    if (!WindowInsets.isImeVisible) return
    val density = LocalDensity.current
    val imeCurrent = WindowInsets.ime.getBottom(density).toFloat()
    val imeSource = WindowInsets.imeAnimationSource.getBottom(density).toFloat()
    val imeTarget = WindowInsets.imeAnimationTarget.getBottom(density).toFloat()
    val imeProgress =
        (imeCurrent / (imeSource - imeTarget).absoluteValue.coerceAtLeast(imeCurrent)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = (1f - imeProgress) * 50.dp.toPx()
                alpha = imeProgress
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        KeyboardFilterBar(
            filters = filters,
            onFiltersChange = onFiltersChange,
            items = items,
        )
    }
}