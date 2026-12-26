/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.PRESET_SERVERS
import io.github.efimov_r.ultraping.data.Server
import io.github.efimov_r.ultraping.data.WidgetTheme
import io.github.efimov_r.ultraping.ui.compose.UltraFilledTonalButton
import io.github.efimov_r.ultraping.ui.compose.UltraTopBar
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ICON_BUTTON_INSET
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ICON_TEXT_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ROW_MIN_HEIGHT
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ROW_VERTICAL_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SCREEN_BOTTOM_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SECTION_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SIDE_PADDING
import io.github.efimov_r.ultraping.ui.theme.UltraPingTheme

private val ICON_BUTTON_SIZE = 48.dp // кнопка-значок M3: ручка занимает столько же
private val ZONE_DIVIDER_HEIGHT = 32.dp // черта между текстом строки сервера и переключателем

private val THEME_GAP = 8.dp
private val THEME_SWATCH_HEIGHT = 64.dp
private val THEME_RING_WIDTH = 2.dp // рамка выбранной темы
private val THEME_RING_GAP = 4.dp // между рамкой и образцом
private val THEME_SWATCH_BORDER = 1.dp
private val THEME_BUTTON_SIZE = 28.dp
private val THEME_ICON_SIZE = 16.dp

private const val DRAGGED_Z_INDEX = 1f

private const val THEMES_KEY = 0 // числа: с id сервера из загруженной копии (строка) не совпадут
private const val CHECKS_KEY = 1
private const val BACKUP_KEY = 2
private const val DIVIDER_KEY = 3

// Настройки: сверху темы виджетов, под чертой — «Уведомления» и «Резервная копия», ниже — серверы. Порядок серверов меняется перетаскиванием за ручку слева,
// нажатие на сервер открывает его окно: адрес, название, удаление
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onToggle: (id: String, isEnabled: Boolean) -> Unit,
    onDelete: (id: String) -> Unit,
    onMove: (ids: List<String>) -> Unit,
    onSave: (id: String?, name: String, host: String) -> Int?,
    onWidgetTheme: (WidgetTheme) -> Unit,
    onOpenChecks: () -> Unit,
    onOpenBackup: () -> Unit,
) {
    var isAddOpen by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) } // сервер в открытом окне

    // Перетаскивание: пока палец на ручке, порядок — локальный; отпустил — сохраняется. Локальный порядок держится,
    // пока сохранённый не придёт из UltraStore, иначе строки на миг вернутся на старые места
    val listState = rememberLazyListState()
    var localOrder by remember { mutableStateOf<List<Server>?>(null) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val currentServers by rememberUpdatedState(state.servers)
    val currentOnMove by rememberUpdatedState(onMove)

    LaunchedEffect(state.servers) { if (draggedId == null) localOrder = null }

    val servers = localOrder ?: state.servers

    fun startDrag(id: String) {
        localOrder = currentServers
        draggedId = id
        dragOffset = 0f
    }

    // Строка ушла за середину соседней — меняются местами, смещение пересчитывается от нового места
    fun drag(dy: Float) {
        val order = localOrder ?: return
        val i = order.indexOfFirst { it.id == draggedId }
        if (i < 0) return
        dragOffset += dy

        val heights = listState.layoutInfo.visibleItemsInfo.associate { it.key to it.size }
        val j = if (dragOffset > 0) i + 1 else i - 1
        val neighbor = order.getOrNull(j) ?: return
        val height = heights[neighbor.id] ?: return
        if (kotlin.math.abs(dragOffset) > height / 2f) {
            localOrder = order.toMutableList().apply { add(j, removeAt(i)) }
            dragOffset += if (j > i) -height.toFloat() else height.toFloat()
        }
    }

    fun endDrag() {
        val order = localOrder
        draggedId = null
        dragOffset = 0f
        if (order != null && order.map { it.id } != currentServers.map { it.id }) {
            currentOnMove(order.map { it.id })
        } else {
            localOrder = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        UltraTopBar(title = stringResource(R.string.settings), onBack = onBack)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            item(key = THEMES_KEY) {
                ThemePicker(selected = state.widgetTheme, onSelect = onWidgetTheme)
            }
            item(key = CHECKS_KEY) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                EntryRow(
                    title = stringResource(R.string.checks_title),
                    hint = stringResource(R.string.checks_entry_hint),
                    onClick = onOpenChecks,
                )
            }
            item(key = BACKUP_KEY) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                EntryRow(
                    title = stringResource(R.string.backup_title),
                    hint = stringResource(R.string.backup_entry_hint),
                    onClick = onOpenBackup,
                )
            }
            item(key = DIVIDER_KEY) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            items(servers, key = { it.id }) { s ->
                val isDragged = s.id == draggedId
                ServerRow(
                    server = s,
                    onToggle = { v -> onToggle(s.id, v) },
                    onEdit = { editId = s.id },
                    handleModifier = Modifier.pointerInput(s.id) {
                        detectVerticalDragGestures(
                            onDragStart = { startDrag(s.id) },
                            onDragEnd = { endDrag() },
                            onDragCancel = { endDrag() },
                        ) { change, dy ->
                            change.consume()
                            drag(dy)
                        }
                    },
                    modifier = if (isDragged) {
                        Modifier
                            .zIndex(DRAGGED_Z_INDEX)
                            .graphicsLayer { translationY = dragOffset }
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    } else {
                        Modifier.animateItem()
                    },
                )
            }
        }

        UltraFilledTonalButton(
            onClick = { isAddOpen = true },
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(start = ULTRA_SIDE_PADDING, end = ULTRA_SIDE_PADDING, top = ULTRA_SECTION_GAP, bottom = ULTRA_SCREEN_BOTTOM_PADDING)
                .height(ULTRA_ROW_MIN_HEIGHT),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.add_server))
        }
    }

    if (isAddOpen) {
        ServerDialog(
            server = null,
            onSave = { name, host -> onSave(null, name, host) },
            onDelete = {},
            onDismiss = { isAddOpen = false },
        )
    }

    state.servers.firstOrNull { it.id == editId }?.let { server ->
        ServerDialog(
            server = server,
            onSave = { name, host -> onSave(server.id, name, host) },
            onDelete = { onDelete(server.id) },
            onDismiss = { editId = null },
        )
    }
}

// Вход на экран проверок или в окно резервной копии
@Composable
private fun EntryRow(title: String, hint: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ULTRA_ROW_MIN_HEIGHT)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ULTRA_SIDE_PADDING, vertical = ULTRA_ROW_VERTICAL_PADDING),
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// Темы виджетов — образцы в ряд, выбранная в рамке цвета primary
@Composable
private fun ThemePicker(selected: WidgetTheme, onSelect: (WidgetTheme) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ULTRA_SIDE_PADDING, vertical = ULTRA_SECTION_GAP),
        horizontalArrangement = Arrangement.spacedBy(THEME_GAP),
    ) {
        WidgetTheme.entries.forEach { theme ->
            ThemeSwatch(
                theme = theme,
                isSelected = theme == selected,
                onClick = { onSelect(theme) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// Маленький виджет: фон темы и кнопка «обновить» её цветами
@Composable
private fun ThemeSwatch(
    theme: WidgetTheme,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerShape = MaterialTheme.shapes.large
    val innerShape = MaterialTheme.shapes.medium
    val top = colorResource(theme.background)
    val bottom = theme.backgroundEnd?.let { colorResource(it) } ?: top
    val title = stringResource(theme.title)

    Box(
        modifier = modifier
            .height(THEME_SWATCH_HEIGHT)
            .clip(outerShape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = title }
            .border(THEME_RING_WIDTH, if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent, outerShape)
            .padding(THEME_RING_GAP)
            .clip(innerShape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .border(THEME_SWATCH_BORDER, MaterialTheme.colorScheme.outlineVariant, innerShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(THEME_BUTTON_SIZE)
                .clip(CircleShape)
                .background(colorResource(theme.button)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_refresh),
                contentDescription = null,
                modifier = Modifier.size(THEME_ICON_SIZE),
                tint = colorResource(theme.accent),
            )
        }
    }
}

// Ручка | название и адрес — открывают окно сервера | черта | переключатель. Две зоны, как у пунктов системных
// настроек Android («Wi-Fi», «Bluetooth»): черта показывает, что у строки две разные кнопки
@Composable
private fun ServerRow(
    server: Server,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    handleModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ULTRA_ROW_MIN_HEIGHT)
            .padding(start = ULTRA_SIDE_PADDING - ULTRA_ICON_BUTTON_INSET, end = ULTRA_SIDE_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(ICON_BUTTON_SIZE)
                .then(handleModifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_drag_handle),
                contentDescription = stringResource(R.string.reorder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = ULTRA_ROW_MIN_HEIGHT)
                .clickable(onClickLabel = stringResource(R.string.edit), role = Role.Button, onClick = onEdit)
                .padding(
                    start = ULTRA_ICON_TEXT_GAP - ULTRA_ICON_BUTTON_INSET,
                    end = ULTRA_ICON_TEXT_GAP,
                    top = ULTRA_ROW_VERTICAL_PADDING,
                    bottom = ULTRA_ROW_VERTICAL_PADDING,
                ),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = server.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = server.host,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        VerticalDivider(modifier = Modifier.height(ZONE_DIVIDER_HEIGHT), color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.width(ULTRA_ICON_TEXT_GAP))
        Switch(checked = server.isEnabled, onCheckedChange = onToggle)
    }
}

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    val servers = PRESET_SERVERS.mapIndexed { i, s -> if (i == 1) s.copy(isEnabled = false) else s } +
        Server("custom_1", "Router", "192.168.1.1")

    UltraPingTheme {
        SettingsScreen(
            state = SettingsUiState(servers = servers, widgetTheme = WidgetTheme.SKY, isLoaded = true),
            onBack = {},
            onToggle = { _, _ -> },
            onDelete = {},
            onMove = {},
            onSave = { _, _, _ -> null },
            onWidgetTheme = {},
            onOpenChecks = {},
            onOpenBackup = {},
        )
    }
}
