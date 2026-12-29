/*
 * CountdownScreen.kt —— 倒计时首页（App 主界面）
 * 作用：显示"距某事件还有 N 天"，列出事件卡片，支持四组排序与长按操作菜单。
 *
 * V1.2 修复（需求1/2/3/4/5/10）：
 *   - 排序按钮从 6 个重复标签收敛为 4 个"组按钮"，点击切换升/降；排序行可横向滚动。
 *   - 长按菜单锚定在卡片自身（Box 内），不再飘到屏幕顶部。
 *   - 菜单增加"复制"，把标题、日期、剩余天数写入剪贴板。
 */
package com.shili.calendar.ui.countdown

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.data.repository.EventRepository
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.ui.editor.EventEditorScreen
import com.shili.calendar.ui.theme.ShiLiTheme
import com.shili.calendar.util.CountdownVmFactory
import com.shili.calendar.util.rememberCopyText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

/** 倒计时路由：持有 ViewModel、编辑弹窗与删除确认状态 */
@Composable
fun CountdownRoute(
    gateway: CalendarGateway,
    repo: EventRepository,
    settingsFlow: Flow<AppSettings>,
    /**
     * V2.3 需求5/6：桌面小部件点击带来的事件 ID（>0 表示点击了某条，否则为空表示点击空白处）。
     * 决策：统一打开「倒计时界面」，有 ID 时滚动并高亮对应卡片，不直接弹编辑框——
     * 避免误触改动数据，也让"点空白/点条目"的语义保持一致；再点一次高亮卡片即可编辑。
     */
    openEventId: Long? = null,
    onDeepLinkHandled: () -> Unit = {}
) {
    val vm: CountdownViewModel = viewModel(factory = CountdownVmFactory(repo, gateway, settingsFlow))
    val state by vm.uiState.collectAsState()
    val listState = rememberLazyListState()

    var showEditor by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<CountdownEvent?>(null) }
    var pendingDelete by remember { mutableStateOf<CountdownEvent?>(null) }
    var pendingFocusEventId by remember { mutableLongStateOf(-1L) }
    var highlightEventId by remember { mutableLongStateOf(-1L) }
    val copy = rememberCopyText()

    // ① 接收 Intent 后立刻消费掉，避免重组时重复处理
    LaunchedEffect(openEventId) {
        if (openEventId != null) {
            pendingFocusEventId = openEventId
            onDeepLinkHandled()
        }
    }
    // ② 等 Room 数据加载完成后滚动到目标卡片并短暂高亮（2.6 秒后自动恢复）
    LaunchedEffect(pendingFocusEventId, state.events) {
        val id = pendingFocusEventId
        if (id > 0) {
            val index = state.events.indexOfFirst { it.event.id == id }
            if (index >= 0) {
                listState.animateScrollToItem(index)
                highlightEventId = id
                delay(2600L)
                if (highlightEventId == id) highlightEventId = -1L
                pendingFocusEventId = -1L
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        CountdownContent(
            state = state,
            vm = vm,
            gateway = gateway,
            listState = listState,
            highlightEventId = highlightEventId,
            onAdd = { editorTarget = null; showEditor = true },
            onEdit = { editorTarget = it; showEditor = true },
            onDelete = { pendingDelete = it },
            onCopy = { model ->
                copy(
                    "倒计时：${model.event.title}",
                    "${model.event.title}｜${model.resolvedDate}｜${vm.formatDays(model.daysLeft)}"
                )
            }
        )
    }

    if (showEditor) {
        EventEditorScreen(
            event = editorTarget,
            gateway = gateway,
            onDismiss = { showEditor = false },
            onSave = { saved ->
                if (editorTarget == null) vm.add(saved) else vm.update(saved.copy(id = editorTarget!!.id))
                showEditor = false
            },
            onDelete = { vm.remove(it); showEditor = false }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除倒计时") },
            text = { Text("确定删除「${target.title}」吗？此操作不可撤销。") },
            confirmButton = { TextButton(onClick = { vm.remove(target); pendingDelete = null }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } }
        )
    }
}

/** 倒计时内容区：排序栏 + 事件列表 + FAB */
@Composable
private fun CountdownContent(
    state: CountdownUiState,
    vm: CountdownViewModel,
    gateway: CalendarGateway,
    listState: LazyListState,
    highlightEventId: Long,
    onAdd: () -> Unit,
    onEdit: (CountdownEvent) -> Unit,
    onDelete: (CountdownEvent) -> Unit,
    onCopy: (EventUiModel) -> Unit
) {
    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp)
    ) {
        item {
            // V3.2 需求2：删掉冗余的「今天」小字；日期星期与农历分两行显示
            Text(state.todayDateText, style = MaterialTheme.typography.titleLarge)
            Text(
                state.todayLunarText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.height(10.dp))
        }

        item {
            Text("排序（点击切换升 / 降序）", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SortGroup.entries.forEach { group ->
                    val active = sortGroupOf(state.sort) == group
                    val arrow = if (active) (if (isAscending(state.sort)) " ↑" else " ↓") else ""
                    FilterChip(
                        selected = active,
                        onClick = { vm.setSort(toggleSort(state.sort, group)) },
                        label = { Text("${vm.sortGroupLabel(group)}$arrow") }
                    )
                }
            }
            if (!state.showExpired) {
                Text("已隐藏已过期事件（可在设置中开启）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(12.dp))
        }

        if (state.events.isEmpty()) {
            item {
                Text("暂无倒计时，点右下角 + 添加。",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 24.dp))
            }
        }

        items(state.events, key = { it.event.id }) { model ->
            EventCard(
                model = model,
                vm = vm,
                gateway = gateway,
                highlighted = model.event.id == highlightEventId,
                onEdit = { onEdit(model.event) },
                onDelete = { onDelete(model.event) },
                onCopy = { onCopy(model) }
            )
        }
    }

        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "添加日期")
        }
    }
}

/** 单个事件卡片：单击进入编辑，长按弹出锚定在本卡片的菜单 */
@Composable
private fun EventCard(
    model: EventUiModel,
    vm: CountdownViewModel,
    gateway: CalendarGateway,
    highlighted: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val baseColor = runCatching { Color(android.graphics.Color.parseColor(model.event.colorHex)) }
        .getOrDefault(MaterialTheme.colorScheme.primary)

    // V1.3 需求1：已过期事件整体使用浅色/低对比度，和未过期事件明显区分。
    val expired = model.daysLeft < 0
    val accent = if (expired) baseColor.copy(alpha = 0.30f) else baseColor
    val container = if (expired) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    } else {
        baseColor.copy(alpha = 0.08f)
    }
    val primaryText = if (expired) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryText = if (expired) {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val brief = remember(model.resolvedDate) { gateway.briefOf(model.resolvedDate) }

    Box(Modifier.fillMaxWidth().wrapContentSize(Alignment.TopStart)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .pointerInput(model.event.id) {
                    detectTapGestures(
                        onLongPress = { menuExpanded = true },
                        onTap = { onEdit() }
                    )
                },
            shape = RoundedCornerShape(16.dp),
            // V2.3 需求6：小部件点条目跳转后，用强调色描边短暂高亮，指明"就是这一条"
            border = if (highlighted) androidx.compose.foundation.BorderStroke(2.dp, baseColor) else null,
            colors = CardDefaults.cardColors(containerColor = container)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            model.event.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = primaryText
                        )
                        if (expired) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "已过期",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryText
                            )
                        }
                    }
                    // V2.3 需求9：倒计时以天为单位，不再显示时分秒
                    Text(model.resolvedDate.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryText)
                    // V1.3 需求4：卡片直接显示星期/农历/节气/星座，便于快速判断
                    Text(brief, style = MaterialTheme.typography.bodySmall, color = secondaryText)
                    if (model.event.note.isNotBlank()) {
                        Text(model.event.note, style = MaterialTheme.typography.bodySmall,
                            color = secondaryText)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        when {
                            model.daysLeft > 0 -> "${model.daysLeft}"
                            model.daysLeft == 0L -> "今天"
                            else -> "${-model.daysLeft}"
                        },
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(vm.formatDays(model.daysLeft), style = MaterialTheme.typography.labelSmall,
                        color = secondaryText)
                }
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("复制") },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                onClick = { menuExpanded = false; onCopy() }
            )
            DropdownMenuItem(
                text = { Text("编辑") },
                leadingIcon = { Icon(Icons.Filled.Edit, null) },
                onClick = { menuExpanded = false; onEdit() }
            )
            DropdownMenuItem(
                text = { Text("删除") },
                leadingIcon = { Icon(Icons.Filled.Delete, null) },
                onClick = { menuExpanded = false; onDelete() }
            )
        }
    }
}

/**
 * 设计期预览：倒计时卡片外观（纯 UI 复现，不依赖 ViewModel）。
 * 演示未过期（主题色、高对比）与已过期（浅色、低对比 + "已过期"标记）两种状态。
 * 修改卡片尺寸/颜色/圆角，请改本文件 EventCard 的 padding / CardDefaults.cardColors / RoundedCornerShape。
 */
@Preview(name = "倒计时卡片（未过期/已过期）", showBackground = true)
@Composable
private fun EventCardPreview() {
    val gateway = CalendarGateway()
    ShiLiTheme {
        Column(Modifier.padding(16.dp)) {
            PreviewCard("高考", 128, "#D32F2F", gateway, expired = false)
            PreviewCard("春节", 15, "#00897B", gateway, expired = false, highlighted = true)
            PreviewCard("已过去的演唱会", 36, "#6A1B9A", gateway, expired = true)
        }
    }
}

@Composable
private fun PreviewCard(
    title: String,
    days: Int,
    color: String,
    gateway: CalendarGateway,
    expired: Boolean,
    highlighted: Boolean = false
) {
    val base = runCatching { Color(android.graphics.Color.parseColor(color)) }
        .getOrDefault(MaterialTheme.colorScheme.primary)
    val accent = if (expired) base.copy(alpha = 0.30f) else base
    val container = if (expired) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    else base.copy(alpha = 0.08f)
    val primary = if (expired) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                  else MaterialTheme.colorScheme.onSurface
    val secondary = if (expired) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
                    else MaterialTheme.colorScheme.onSurfaceVariant
    val date = gateway.today().plusDays(days.toLong())
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        border = if (highlighted) androidx.compose.foundation.BorderStroke(2.dp, base) else null,
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium, color = primary)
                    if (expired) {
                        Spacer(Modifier.width(6.dp))
                        Text("已过期", style = MaterialTheme.typography.labelSmall, color = secondary)
                    }
                }
                Text("$date", style = MaterialTheme.typography.bodySmall, color = secondary)
                Text(gateway.briefOf(date), style = MaterialTheme.typography.bodySmall, color = secondary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(if (expired) "${-days}" else "$days",
                    style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = accent)
                Text(if (expired) "天前" else "天后", style = MaterialTheme.typography.labelSmall, color = secondary)
            }
        }
    }
}
