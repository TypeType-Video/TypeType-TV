package video.typetype.tv.ui.settings

import video.typetype.tv.ui.util.tryLoad
import video.typetype.tv.ui.components.ScreenFailure
import video.typetype.tv.ui.util.UiMessage
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import video.typetype.tv.resources.R
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.SettingActions
import video.typetype.tv.data.SettingsGroup
import video.typetype.tv.theme.Dimens
import video.typetype.tv.theme.Palette
import video.typetype.tv.theme.Shapes
import video.typetype.tv.theme.Type
import video.typetype.tv.ui.components.FocusSurface
import video.typetype.tv.ui.components.InkBackground
import video.typetype.tv.ui.components.TextLabel
import video.typetype.tv.ui.components.Glyph
import video.typetype.tv.ui.util.focusEntersAt
import video.typetype.tv.ui.util.requestFocusWhenReady
import video.typetype.tv.ui.util.trapFocusDown

@Composable
fun SettingsScreen(
    repository: ContentRepository,
    session: SettingsSession,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
    onHomeChanged: () -> Unit = {},
) {
    var loaded by remember { mutableStateOf<List<SettingsGroup>?>(null) }
    var failure by remember { mutableStateOf<UiMessage?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        failure = null
        loaded = tryLoad({ failure = it }) { repository.settings() } ?: loaded
    }
    val scope = rememberCoroutineScope()
    val onChange = { change: SettingChange ->
        scope.launch {
            try {
                repository.updateSetting(change.id, change.value)
                if (SettingActions.changesHome(change.id)) onHomeChanged()
            } catch (failure: java.io.IOException) {
                change.revert()
            }
        }
        Unit
    }
    var linkingTwitch by remember { mutableStateOf(false) }
    val handleAction = { id: String ->
        val channel = SettingActions.unblockedChannel(id)
        when {
            channel != null -> scope.launch {
                tryLoad({}) { repository.unblockChannel(channel) }
                attempt++
            }
            id == SettingActions.TWITCH_LINK -> linkingTwitch = true
            id == SettingActions.TWITCH_UNLINK -> scope.launch {
                tryLoad({}) { repository.twitchAccount?.unlink() }
                attempt++
            }
            else -> onAction(id)
        }
        Unit
    }
    val groups = loaded
    if (groups == null) {
        if (failure != null) ScreenFailure(failure, onRetry = { attempt++ }, modifier = modifier) else InkBackground(modifier)
        return
    }
    val firstRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstRequester.requestFocusWhenReady() }
    var choosing by remember { mutableStateOf<ChoiceRequest?>(null) }
    var editing by remember { mutableStateOf<TextRequest?>(null) }
    var reading by remember { mutableStateOf<GuideRequest?>(null) }
    // The picker keeps the focus while it is shown, so the row gets it back only once the picker is gone.
    var returning by remember { mutableStateOf<(() -> Unit)?>(null) }
    LaunchedEffect(choosing, editing, reading, returning) {
        val restore = returning ?: return@LaunchedEffect
        if (choosing != null || editing != null || reading != null) return@LaunchedEffect
        withFrameNanos { }
        restore()
        returning = null
    }
    Box(modifier.fillMaxSize()) {
        InkBackground()
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = Dimens.SafeStart,
                    end = Dimens.SafeEnd,
                    top = Dimens.TabContentTop,
                ),
            horizontalArrangement = Arrangement.spacedBy(36.dp),
        ) {
            Column(Modifier.width(232.dp).trapFocusDown()) {
                TextLabel(stringResource(R.string.settings_title), Type.Headline)
                Spacer(Modifier.height(20.dp))
                // The groups no longer fit the height of a TV screen: the rail scrolls to the focused one.
                Column(
                    modifier = Modifier
                        .focusEntersAt(firstRequester)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    groups.forEachIndexed { index, group ->
                        GroupItem(
                            group = group,
                            selected = index == session.selectedGroup,
                            onFocused = { session.selectedGroup = index },
                            modifier = if (index == session.selectedGroup) Modifier.focusRequester(firstRequester) else Modifier,
                        )
                    }
                }
            }
            AnimatedContent(
                targetState = session.selectedGroup,
                transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
                modifier = Modifier.weight(1f).fillMaxHeight().trapFocusDown(),
                label = "settings-panel",
            ) { index ->
                GroupPanel(
                    group = groups[index],
                    session = session,
                    onAction = handleAction,
                    onChange = onChange,
                    onChoose = { choosing = it },
                    onEdit = { editing = it },
                    onRead = { reading = it },
                )
            }
        }
        repository.twitchAccount?.takeIf { linkingTwitch }?.let { link ->
            TwitchLinkPanel(
                link = link,
                onLinked = {
                    linkingTwitch = false
                    attempt++
                },
                onClose = { linkingTwitch = false },
            )
        }
        choosing?.let { request ->
            val item = request.item
            ChoicePicker(
                item = item,
                current = session.choiceIndex(item),
                onPick = { index ->
                    val previous = session.choiceIndex(item)
                    session.setChoice(item, index)
                    if (index != previous) onChange(SettingChange(item.id, item.wireValues[index]) { session.setChoice(item, previous) })
                    returning = request.restoreFocus
                    choosing = null
                },
                onClose = {
                    returning = request.restoreFocus
                    choosing = null
                },
            )
        }
        reading?.let { request ->
            GuideDialog(request.item) {
                returning = request.restoreFocus
                reading = null
            }
        }
        editing?.let { request ->
            val item = request.item
            TextSettingEditor(
                item = item,
                current = session.text(item),
                onSave = { value ->
                    val previous = session.text(item)
                    session.setText(item, value)
                    if (value != previous) onChange(SettingChange(item.id, value) { session.setText(item, previous) })
                    returning = request.restoreFocus
                    editing = null
                },
                onClose = {
                    returning = request.restoreFocus
                    editing = null
                },
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GroupPanel(
    group: SettingsGroup,
    session: SettingsSession,
    onAction: (String) -> Unit,
    onChange: (SettingChange) -> Unit,
    onChoose: (ChoiceRequest) -> Unit,
    onEdit: (TextRequest) -> Unit,
    onRead: (GuideRequest) -> Unit,
) {
    // Coming from the rail lands on the first row while it is in view, not on the row level with the group's name.
    val list = rememberLazyListState()
    val firstRow = remember(group.id) { FocusRequester() }
    Column(Modifier.fillMaxSize()) {
        TextLabel(stringResource(group.titleRes).uppercase(), Type.Label)
        Spacer(Modifier.height(14.dp))
        LazyColumn(
            state = list,
            modifier = Modifier.focusProperties {
                enter = { if (list.firstVisibleItemIndex == 0) firstRow else FocusRequester.Default }
            },
            contentPadding = PaddingValues(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(group.items, key = { _, item -> item.id }) { index, item ->
                Box(if (index == 0) Modifier.focusRequester(firstRow) else Modifier) {
                    SettingRow(item, session, onAction, onChange, onChoose, onEdit, onRead)
                }
            }
        }
    }
}

@Composable
private fun GroupItem(
    group: SettingsGroup,
    selected: Boolean,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        onClick = onFocused,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Tab
                this.selected = selected
            },
        shape = Shapes.Panel,
        focusedScale = 1.03f,
        onFocused = onFocused,
    ) { focused ->
        val container = animateColorAsState(
            targetValue = when {
                focused -> Palette.TextHigh
                selected -> Palette.Glass
                else -> Palette.Surface.copy(alpha = 0f)
            },
            animationSpec = tween(160),
            label = "group-container",
        )
        val content = animateColorAsState(
            targetValue = when {
                focused -> Palette.Ink
                selected -> Palette.TextHigh
                else -> Palette.TextMid
            },
            animationSpec = tween(160),
            label = "group-content",
        )
        val bar = animateDpAsState(if (selected && !focused) 18.dp else 0.dp, tween(200), label = "group-bar")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(container.value)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(3.dp).height(bar.value).background(Palette.Accent, Shapes.Chip))
            Glyph(group.icon(), content.value, 20)
            TextLabel(stringResource(group.titleRes), Type.Button.copy(color = content.value), maxLines = 1)
        }
    }
}
