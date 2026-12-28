package video.typetype.tv.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import video.typetype.tv.data.InstanceUrls
import video.typetype.tv.data.session.KnownAccount
import video.typetype.tv.resources.R
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.InkBackground
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.util.LocalScreenCovered
import video.typetype.tv.ui.util.LocalPerformance
import video.typetype.tv.ui.util.requestFocusWhenReady

@Composable
fun WhoWatchesScreen(
    accounts: List<KnownAccount>,
    apiBase: HttpUrl,
    currentSlot: String?,
    lastSlot: String,
    onChoose: (KnownAccount) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
) {
    val smooth = LocalPerformance.current.smoothAnimations
    val scope = rememberCoroutineScope()
    val first = remember { FocusRequester() }
    val zoom = remember { Animatable(0f) }
    var into by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var chosen by remember { mutableStateOf(false) }
    val start = (currentSlot ?: lastSlot).takeIf { slot -> accounts.any { it.slot == slot } } ?: accounts.firstOrNull()?.slot
    val screenCovered = LocalScreenCovered.current
    LaunchedEffect(screenCovered) { if (!screenCovered) first.requestFocusWhenReady() }
    BackHandler(enabled = onCancel != null) { if (!chosen) onCancel?.invoke() }

    fun choose(account: KnownAccount) {
        if (chosen) return
        chosen = true
        scope.launch {
            // The whole zoom runs before the other account is opened: a slow box composing a new home at the same time
            // would drop its frames.
            if (smooth && account.slot != currentSlot) zoom.animateTo(1f, tween(ZOOM_MS, easing = ZOOM_EASING))
            onChoose(account)
        }
    }

    Box(modifier.fillMaxSize().onGloballyPositioned { root = it }) {
        InkBackground()
        Column(
            Modifier.fillMaxSize().graphicsLayer {
                val progress = zoom.value
                if (progress == 0f) return@graphicsLayer
                scaleX = 1f + (ZOOM_SCALE - 1f) * progress
                scaleY = scaleX
                alpha = ((1f - progress) / FADE_FROM).coerceIn(0f, 1f)
                transformOrigin = screenCenter(root, into)
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(85.dp))
            TextLabel(stringResource(R.string.who_watches_title), Type.Display, Modifier.semantics { heading() }, maxLines = 1)
            Spacer(Modifier.height(52.dp))
            LazyRow(
                Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = Dimens.SafeStart, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            ) {
                items(accounts, key = { "account-${it.slot}" }) { account ->
                    val name = account.displayName()
                    val current = account.slot == currentSlot
                    Watcher(
                        name = name,
                        description = stringResource(
                            if (current) R.string.who_watches_current_description else R.string.who_watches_description,
                            name,
                        ),
                        note = if (current) stringResource(R.string.who_watches_current) else "",
                        onClick = { choose(account) },
                        onLit = { into = it },
                        modifier = if (account.slot == start) Modifier.focusRequester(first) else Modifier,
                    ) { lit -> WatcherPicture(account, InstanceUrls.resolve(apiBase, account.avatarUrl), lit) }
                }
                item(key = "add") {
                    Watcher(
                        name = stringResource(R.string.who_watches_add),
                        description = stringResource(R.string.who_watches_add_description),
                        note = "",
                        onClick = { if (!chosen) onAdd() },
                        onLit = {},
                        modifier = if (start == null) Modifier.focusRequester(first) else Modifier,
                    ) { lit -> PlusMark(lit) }
                }
            }
        }
    }
}

@Composable
private fun Watcher(
    name: String,
    description: String,
    note: String,
    onClick: () -> Unit,
    onLit: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable (lit: Boolean) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val lit by source.collectIsFocusedAsState()
    val smooth = LocalPerformance.current.smoothAnimations
    val scale = animateFloatAsState(if (lit) LIT_SCALE else 1f, if (smooth) tween(180) else snap(), label = "watcher")
    Column(
        modifier
            .width(SMALL_TV_WIDTH)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SmallTv(lit, Modifier.onGloballyPositioned { if (lit) onLit(it) }) { picture(lit) }
        Spacer(Modifier.height(14.dp))
        TextLabel(
            name,
            Type.Title.copy(color = if (lit) Palette.TextHigh else Palette.TextLow, textAlign = TextAlign.Center),
            Modifier.fillMaxWidth().clearAndSetSemantics { },
            maxLines = 1,
        )
        TextLabel(
            note,
            Type.Meta.copy(color = Palette.AccentSoft, textAlign = TextAlign.Center),
            Modifier.fillMaxWidth().clearAndSetSemantics { },
            maxLines = 1,
        )
    }
}

private fun screenCenter(root: LayoutCoordinates?, tv: LayoutCoordinates?): TransformOrigin {
    if (root == null || tv == null || !root.isAttached || !tv.isAttached) return TransformOrigin.Center
    val at = tv.boundsInRoot()
    val center = Offset(at.left + at.width * SCREEN_CENTER.x, at.top + at.height * SCREEN_CENTER.y)
    return TransformOrigin(center.x / root.size.width, center.y / root.size.height)
}

private const val LIT_SCALE = 1.08f
private const val ZOOM_SCALE = 9f
private const val ZOOM_MS = 420
private const val FADE_FROM = 0.35f
private val ZOOM_EASING = CubicBezierEasing(0.6f, 0f, 0.35f, 1f)
