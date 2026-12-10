package com.anydrop.app.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.anydrop.app.R
import com.anydrop.app.data.repository.BrowserSitesRepository
import com.anydrop.app.ui.components.AppMark
import com.anydrop.app.ui.theme.AccentText
import com.anydrop.app.ui.theme.Amber
import com.anydrop.app.ui.theme.AppFont
import com.anydrop.app.ui.theme.Black
import com.anydrop.app.ui.theme.DarkGray
import com.anydrop.app.ui.theme.Hairline
import com.anydrop.app.ui.theme.LedRed
import com.anydrop.app.ui.theme.MediumGray
import com.anydrop.app.ui.theme.TextMuted
import com.anydrop.app.ui.theme.White
import com.anydrop.app.ui.theme.tracked
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** The group being named: a new one for [tab], or [group] being renamed or recoloured. */
private data class GroupEditor(val group: TabGroup?, val tab: BrowserTab?)

/**
 * Every tab as a card showing its page, two across, as in Chrome or Brave: tap one to show
 * it, close it with its X or a swipe either way, hold it to put it in a group. A group is one
 * card with its tabs' pages inside; tapping it opens the group, whose menu renames, ungroups or
 * closes it, and a swipe closes it with its tabs. Undo brings back what was closed, for a
 * moment. Back leaves the group, then the list.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TabsOverview(
    tabs: BrowserTabs,
    onPick: (BrowserTab) -> Unit,
    onNewTab: (groupId: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    // The group opened from its card; null: all tabs. A group that's gone leaves it.
    var openGroupId by rememberSaveable { mutableStateOf<Long?>(null) }
    val openGroup = tabs.group(openGroupId)
    val back = { if (openGroup != null) openGroupId = null else onDismiss() }
    BackHandler(onBack = back)
    var menu by remember { mutableStateOf(false) }
    var confirmCloseAll by remember { mutableStateOf(false) }
    var groupEditor by remember { mutableStateOf<GroupEditor?>(null) }
    val cards = if (openGroup != null) tabs.tabsIn(openGroup.id).map { TabCard.Single(it.id) }
    else TabList.cards(tabs.tabs.map { it.id to it.groupId }, tabs.groups)

    Column(
        Modifier
            .fillMaxSize()
            // Taps anywhere on the list stay on it, not on the page below.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .background(DarkGray)
    ) {
        Row(
            Modifier.fillMaxWidth().background(Black).padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = back) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_desc), tint = White)
            }
            if (openGroup == null) {
                Text(
                    stringResource(R.string.browser_tabs_title, tabs.tabs.size),
                    color = AccentText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    letterSpacing = tracked(2f),
                    modifier = Modifier.weight(1f)
                )
            } else {
                // The group's name and colour; tap to change them.
                val color = Color(openGroup.argb)
                Row(
                    Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(onClickLabel = stringResource(R.string.browser_edit_group)) { groupEditor = GroupEditor(openGroup, null) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        openGroup.name.ifBlank { stringResource(R.string.browser_group) },
                        color = color,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    CountPill(cards.size, color)
                }
            }
            IconButton(onClick = { onNewTab(openGroup?.id) }) {
                Icon(
                    Icons.Filled.Add,
                    stringResource(if (openGroup == null) R.string.browser_new_tab else R.string.browser_new_tab_in_group),
                    tint = White
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, stringResource(R.string.menu_desc), tint = White)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (openGroup == null) {
                        MenuItem(Icons.Filled.Close, stringResource(R.string.browser_close_all_tabs), danger = true) {
                            menu = false
                            confirmCloseAll = true
                        }
                    } else {
                        MenuItem(Icons.Filled.Edit, stringResource(R.string.browser_edit_group)) {
                            menu = false
                            groupEditor = GroupEditor(openGroup, null)
                        }
                        MenuItem(Icons.Filled.LinkOff, stringResource(R.string.browser_ungroup)) {
                            menu = false
                            tabs.ungroup(openGroup)
                        }
                        MenuItem(Icons.Filled.Close, stringResource(R.string.browser_close_group), danger = true) {
                            menu = false
                            tabs.closeGroupForUndo(openGroup)
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                // Room under the last cards for the Undo message.
                contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 76.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(cards, key = { card ->
                    when (card) {
                        is TabCard.Single -> "tab:${card.id}"
                        is TabCard.Group -> "group:${card.group.id}"
                    }
                }) { card ->
                    when (card) {
                        is TabCard.Single -> {
                            val tab = tabs.tabs.firstOrNull { it.id == card.id } ?: return@items
                            val close = { tabs.closeForUndo(tab) }
                            SwipeToClose(close, Modifier.animateItemPlacement()) {
                                TabCardView(
                                    tab = tab,
                                    current = tab.id == tabs.currentId,
                                    group = tabs.group(tab.groupId),
                                    groups = tabs.groups,
                                    onPick = { onPick(tab) },
                                    onClose = close,
                                    onNewGroup = { groupEditor = GroupEditor(null, tab) },
                                    onMoveTo = { groupId -> tabs.moveToGroup(tab, groupId) }
                                )
                            }
                        }
                        is TabCard.Group -> SwipeToClose({ tabs.closeGroupForUndo(card.group) }, Modifier.animateItemPlacement()) {
                            GroupCardView(
                                group = card.group,
                                members = card.ids.mapNotNull { id -> tabs.tabs.firstOrNull { it.id == id } },
                                holdsCurrent = tabs.currentId in card.ids,
                                onOpen = { openGroupId = card.group.id }
                            )
                        }
                    }
                }
            }
            // Closed a moment ago, here or from the group bar.
            ClosedTabsMessage(tabs, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        }
    }

    groupEditor?.let { editor ->
        GroupDialog(
            group = editor.group,
            newColor = tabs.nextColor(),
            onDismiss = { groupEditor = null },
            onSave = { name, argb ->
                val group = editor.group
                if (group != null) tabs.updateGroup(group.copy(name = name.trim(), argb = argb))
                else editor.tab?.takeIf { it in tabs.tabs }?.let { tabs.newGroup(it, name, argb) }
                groupEditor = null
            }
        )
    }

    if (confirmCloseAll) {
        AlertDialog(
            onDismissRequest = { confirmCloseAll = false },
            containerColor = MediumGray,
            title = { Text(stringResource(R.string.browser_close_all_tabs), color = LedRed, fontFamily = AppFont) },
            text = { Text(stringResource(R.string.browser_close_all_tabs_message, tabs.tabs.size), color = White, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    confirmCloseAll = false
                    tabs.closeAll()
                    onDismiss()
                }) {
                    Text(stringResource(R.string.btn_close), color = LedRed, fontFamily = AppFont)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCloseAll = false }) {
                    Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.6f), fontFamily = AppFont)
                }
            }
        )
    }
}

// The same header height on every card, so the two columns line up.
private val CardHeader = 40.dp
private val CardShape = RoundedCornerShape(14.dp)

/**
 * A card that, dragged sideways, follows the finger and fades; flicked, or let go past a third of
 * its width, either way, it slides off and [onClose] runs (Undo then shows). Else it comes back.
 */
@Composable
private fun SwipeToClose(onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val close by rememberUpdatedState(onClose)
    var width by remember { mutableFloatStateOf(1f) }
    // A flick, as Material's swipe-to-dismiss counts one.
    val fast = with(LocalDensity.current) { 125.dp.toPx() }
    // While it's in the hand it passes over the card beside it, not under.
    val lifted by remember { derivedStateOf { shift.value != 0f } }
    Box(
        modifier
            .zIndex(if (lifted) 1f else 0f)
            .onSizeChanged { width = it.width.toFloat() }
            // Not offset(): that is mirrored in Arabic, away from the finger.
            .graphicsLayer {
                translationX = shift.value
                alpha = 1f - (abs(shift.value) / width).coerceAtMost(1f)
            }
            .draggable(
                state = rememberDraggableState { delta -> scope.launch { shift.snapTo(shift.value + delta) } },
                orientation = Orientation.Horizontal,
                onDragStopped = { speed ->
                    if (TabList.swipeGoesOff(shift.value, speed, far = width / 3, fast = fast)) {
                        shift.animateTo(sign(shift.value) * width, tween(160))
                        close()
                    } else {
                        shift.animateTo(0f)
                    }
                }
            )
    ) { content() }
}

/** A tab: its icon, title and X over a picture of its page. Hold it for the group choices. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabCardView(
    tab: BrowserTab,
    current: Boolean,
    group: TabGroup?,
    groups: List<TabGroup>,
    onPick: () -> Unit,
    onClose: () -> Unit,
    onNewGroup: () -> Unit,
    onMoveTo: (groupId: Long?) -> Unit
) {
    val page = tab.page
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val accent = group?.let { Color(it.argb) } ?: Amber
    Box {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(MediumGray)
                .border(if (current) 2.dp else 1.dp, if (current) accent else Hairline, CardShape)
                .combinedClickable(
                    onClick = onPick,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    }
                )
        ) {
            Row(
                Modifier.fillMaxWidth().height(CardHeader).padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabIcon(page, 20.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    tabTitle(page),
                    color = White,
                    fontSize = 12.sp,
                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(CardHeader)) {
                    Icon(Icons.Filled.Close, stringResource(R.string.browser_close_tab), tint = White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                }
            }
            TabPreview(page, Modifier.fillMaxWidth().aspectRatio(0.8f))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            MenuItem(Icons.Filled.Workspaces, stringResource(R.string.browser_add_to_new_group)) { menu = false; onNewGroup() }
            val unnamed = stringResource(R.string.browser_group)
            groups.filter { it.id != group?.id }.forEach { other ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_move_to_group, other.name.ifBlank { unnamed })) },
                    leadingIcon = { Box(Modifier.size(14.dp).clip(CircleShape).background(Color(other.argb))) },
                    onClick = { menu = false; onMoveTo(other.id) }
                )
            }
            if (group != null) {
                MenuItem(Icons.Filled.LinkOff, stringResource(R.string.browser_remove_from_group)) { menu = false; onMoveTo(null) }
            }
            MenuItem(Icons.Filled.Close, stringResource(R.string.browser_close_tab), danger = true) { menu = false; onClose() }
        }
    }
}

/** A group: its name and number of tabs over up to four of its pages, two by two. Tap to open it. */
@Composable
private fun GroupCardView(group: TabGroup, members: List<BrowserTab>, holdsCurrent: Boolean, onOpen: () -> Unit) {
    val color = Color(group.argb)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MediumGray)
            .border(if (holdsCurrent) 2.dp else 1.5.dp, if (holdsCurrent) color else color.copy(alpha = 0.55f), CardShape)
            .clickable(onClick = onOpen)
    ) {
        Row(
            Modifier.fillMaxWidth().height(CardHeader).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(
                group.name.ifBlank { stringResource(R.string.browser_group) },
                color = color,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            CountPill(members.size, color)
        }
        Column(
            Modifier.fillMaxWidth().aspectRatio(0.8f).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(2) { line ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(2) { column ->
                        val i = line * 2 + column
                        val member = members.getOrNull(i)
                        val more = members.size - 3
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(DarkGray),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                // More than four: the last place counts the rest, as Chrome does.
                                i == 3 && more > 1 -> Text("+" + stringResource(R.string.browser_count, more), color = TextMuted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                member != null -> TabPreview(member.page, Modifier.fillMaxSize(), small = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountPill(count: Int, color: Color) {
    Text(
        stringResource(R.string.browser_count, count),
        color = color,
        fontSize = 12.sp,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 9.dp, vertical = 2.dp)
    )
}

/**
 * The picture of a tab's page as it last was on screen. A tab not shown yet (opened behind, or
 * back after the app was closed) shows its site's letter; the start page the app's mark.
 */
@Composable
internal fun TabPreview(page: BrowserState, modifier: Modifier, small: Boolean = false) {
    val preview = page.preview
    val image = remember(preview) { preview?.asImageBitmap() }
    Box(modifier.background(if (image != null) White else DarkGray), contentAlignment = Alignment.Center) {
        when {
            image != null -> Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            page.currentUrl == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppMark(if (small) 24.dp else 40.dp)
                if (!small) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.browser_start_page), color = TextMuted, fontSize = 12.sp)
                }
            }
            else -> TabIcon(page, if (small) 26.dp else 44.dp)
        }
    }
}

@Composable
private fun tabTitle(page: BrowserState): String =
    page.pageTitle.ifBlank { page.currentUrl?.let(::displayAddress) ?: stringResource(R.string.browser_start_page) }

@Composable
private fun MenuItem(icon: ImageVector, text: String, danger: Boolean = false, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, color = if (danger) LedRed else Color.Unspecified) },
        leadingIcon = { Icon(icon, null, tint = if (danger) LedRed else White.copy(alpha = 0.8f)) },
        onClick = onClick
    )
}

/** A tab's little picture: the site's icon once the page gave it, else its first letter; a house for the start page. */
@Composable
internal fun TabIcon(page: BrowserState, size: Dp, modifier: Modifier = Modifier, ring: Color? = null) {
    val url = page.currentUrl
    val tint = if (url == null) AccentText else Color(BrowserSitesRepository.tintFor(url))
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f))
            .border(if (ring != null) 2.dp else 1.dp, ring ?: tint.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val icon = page.icon
        val image = remember(icon) { icon?.asImageBitmap() }
        when {
            url == null -> Icon(Icons.Filled.Home, null, tint = tint, modifier = Modifier.size(size * 0.5f))
            image != null -> Image(image, null, Modifier.size(size * 0.6f))
            else -> Text(
                BrowserSitesRepository.hostOf(url).firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                color = tint,
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont
            )
        }
    }
}

/** Heights of the [GroupStrip] and of the [GroupBarHandle] left when it goes up: the page below makes room for them. */
internal val GROUP_STRIP_HEIGHT = 52.dp
internal val GROUP_HANDLE_HEIGHT = 20.dp

/**
 * Under the address bar while the tab on screen is in a group (as in Chrome): the group's
 * tabs, one tap away, each with an X to close it; a button for another tab in the group and
 * one to close the whole group. Tabs that don't fit go on under those buttons, a sideways
 * scroll away ([scroll] is kept by the browser, so it stays put as tabs change).
 */
@Composable
internal fun GroupStrip(
    group: TabGroup,
    members: List<BrowserTab>,
    currentId: Long,
    scroll: ScrollState,
    onPick: (BrowserTab) -> Unit,
    onClose: (BrowserTab) -> Unit,
    onAdd: () -> Unit,
    onCloseGroup: () -> Unit
) {
    val color = Color(group.argb)
    Row(
        Modifier.fillMaxWidth().height(GROUP_STRIP_HEIGHT).background(Black).padding(start = 14.dp, end = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(
            group.name.ifBlank { stringResource(R.string.browser_group) },
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 110.dp)
        )
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.horizontalScroll(scroll).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                members.forEach { member ->
                    key(member.id) { StripTab(member, member.id == currentId, color, onPick, onClose) }
                }
            }
            // Shades where tabs go on out of sight, so they read as passing under the name and the buttons.
            Box(Modifier.matchParentSize()) {
                if (scroll.canScrollBackward) EdgeShade(Modifier.align(Alignment.CenterStart), towardsEnd = false)
                if (scroll.canScrollForward) EdgeShade(Modifier.align(Alignment.CenterEnd), towardsEnd = true)
            }
        }
        IconButton(onClick = onAdd) {
            Icon(Icons.Filled.Add, stringResource(R.string.browser_new_tab_in_group), tint = color)
        }
        IconButton(onClick = onCloseGroup) {
            Box(Modifier.size(26.dp).border(1.5.dp, color, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, stringResource(R.string.browser_close_group), tint = color, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** A tab in the [GroupStrip]: its icon, ringed while on screen, and an X on its corner. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StripTab(member: BrowserTab, current: Boolean, color: Color, onPick: (BrowserTab) -> Unit, onClose: (BrowserTab) -> Unit) {
    val label = tabTitle(member.page)
    val inView = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    // The tab on screen scrolls into sight (picked by a swipe on the address bar, or just opened),
    // clear of the edge shades so it isn't left dimmed under one.
    LaunchedEffect(current) {
        if (current) with(density) {
            val shade = SHADE_WIDTH.toPx()
            inView.bringIntoView(Rect(-shade, 0f, 38.dp.toPx() + shade, 38.dp.toPx()))
        }
    }
    Box(Modifier.size(38.dp).bringIntoViewRequester(inView)) {
        TabIcon(
            member.page,
            30.dp,
            ring = if (current) color else null,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .clip(CircleShape)
                .semantics {
                    contentDescription = label
                    selected = current
                }
                .clickable { onPick(member) }
        )
        // After the icon, so a touch on the corner is the X's.
        Box(
            Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).clickable { onClose(member) },
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(16.dp).clip(CircleShape).background(MediumGray).border(1.5.dp, Black, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Close, stringResource(R.string.browser_close_tab), tint = White, modifier = Modifier.size(10.dp))
            }
        }
    }
}

private val SHADE_WIDTH = 20.dp

/** Black fading in toward the strip's [towardsEnd] edge (mirrored in Arabic). */
@Composable
private fun EdgeShade(modifier: Modifier, towardsEnd: Boolean) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val toRight = towardsEnd != rtl
    Box(
        modifier
            .fillMaxHeight()
            .width(SHADE_WIDTH)
            // Clear in the bar's own colour, so a light bar doesn't fade through grey.
            .background(Brush.horizontalGradient(if (toRight) listOf(Black.copy(alpha = 0f), Black) else listOf(Black, Black.copy(alpha = 0f))))
    )
}

/**
 * What's left of the [GroupStrip] once it went up behind the address bar: a thin edge under the
 * bar with an arrow in the group's colour, covering none of the page; a tap brings the strip back.
 */
@Composable
internal fun GroupBarHandle(group: TabGroup, onShow: () -> Unit) {
    val color = Color(group.argb)
    val label = stringResource(R.string.browser_show_group)
    Row(
        Modifier
            .fillMaxWidth()
            .height(GROUP_HANDLE_HEIGHT)
            .background(Black)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onShow)
            .padding(bottom = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Filled.KeyboardArrowDown, null, tint = color, modifier = Modifier.size(18.dp))
    }
}

/** Asks before [group] and its tabs close. */
@Composable
internal fun CloseGroupDialog(group: TabGroup, count: Int, onClose: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MediumGray,
        title = { Text(stringResource(R.string.browser_close_group), color = LedRed, fontFamily = AppFont) },
        text = {
            Text(
                stringResource(R.string.browser_close_group_message, group.name.ifBlank { stringResource(R.string.browser_group) }, count),
                color = White,
                fontSize = 13.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.btn_close), color = LedRed, fontFamily = AppFont) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.6f), fontFamily = AppFont) }
        }
    )
}

/** Name and colour for a new group, or to change those of [group]. */
@Composable
private fun GroupDialog(
    group: TabGroup?,
    newColor: Long,
    onDismiss: () -> Unit,
    onSave: (name: String, argb: Long) -> Unit
) {
    var name by remember { mutableStateOf(group?.name.orEmpty()) }
    var argb by remember { mutableLongStateOf(group?.argb ?: newColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MediumGray,
        title = {
            Text(
                stringResource(if (group == null) R.string.browser_new_group else R.string.browser_edit_group),
                color = AccentText,
                fontFamily = AppFont
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.replace("\n", "").take(30) },
                    label = { Text(stringResource(R.string.browser_group_name)) },
                    placeholder = { Text(stringResource(R.string.browser_group)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(name, argb) }),
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TabList.COLORS.chunked(5).forEachIndexed { line, colors ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            colors.forEachIndexed { i, c ->
                                val picked = c == argb
                                val label = stringResource(R.string.browser_group_color, line * 5 + i + 1)
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(c))
                                        .border(if (picked) 3.dp else 0.dp, if (picked) White else Color.Transparent, CircleShape)
                                        .semantics {
                                            contentDescription = label
                                            selected = picked
                                        }
                                        .clickable { argb = c },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (picked) Icon(Icons.Filled.Check, null, tint = Black, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, argb) }) {
                Text(stringResource(if (group == null) R.string.btn_add else R.string.btn_save), color = Amber, fontFamily = AppFont)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = White.copy(alpha = 0.6f), fontFamily = AppFont)
            }
        }
    )
}

/**
 * A link a finger was held on: open it in a new tab, in a new tab in a group (this tab's group,
 * or a new one with this tab), or copy it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LinkSheet(
    link: String,
    inGroup: Boolean,
    onOpenInNewTab: () -> Unit,
    onOpenInGroup: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DarkGray
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
            Text(
                displayAddress(link),
                color = White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Ltr),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)
            )
            SheetRow(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.browser_open_new_tab), onOpenInNewTab)
            SheetRow(
                Icons.Filled.Workspaces,
                stringResource(if (inGroup) R.string.browser_open_new_tab_this_group else R.string.browser_open_new_tab_group),
                onOpenInGroup
            )
            SheetRow(Icons.Filled.ContentCopy, stringResource(R.string.browser_copy_link), onCopy)
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = AccentText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Text(text, color = White, fontSize = 14.sp)
    }
}
