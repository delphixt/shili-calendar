/*
 * CountdownScreen.kt —— 倒计时首页（App 主界面）
 * 作用：显示"距某事件还有 N 天"，列出事件卡片，支持多种排序与长按操作菜单。
 *
 * 教学注释：
 *   - collectAsState 把 ViewModel 的 StateFlow 转成 Compose 状态，状态变化自动重组 UI。
 *   - FilterChip 行提供排序策略切换（需求1：多种排序）。
 *   - 每张卡片用 pointerInput + detectTapGestures 捕获长按，弹出 DropdownMenu（需求10：
 *     编辑/删除）；不再绑定任何"手势快捷键"（需求9）。
 *   - 卡片配色从事件色板取色，回退到主题主色，不再使用粉色/错误色系（需求12）。
 */
package com.shili.calendar.ui.countdown

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.data.repository.EventRepository
import com.shili.calendar.ui.editor.EventEditorScreen
import com.shili.calendar.util.CountdownVmFactory

/** 倒计时路由：持有 ViewModel、编辑弹窗与删除确认状态 */
@Composable
fun CountdownRoute(gateway: CalendarGateway, repo: EventRepository) {
    val vm: CountdownViewModel = viewModel(factory = CountdownVmFactory(repo, gateway))
    val state by vm.uiState.collectAsState()

    var showEditor by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<CountdownEvent?>(null) }
    var pendingDelete by remember { mutableStateOf<CountdownEvent?>(null) }

    Box(Modifier.fillMaxSize()) {
        CountdownContent(
            state = state,
            vm = vm,
            onAdd = { editorTarget = null; showEditor = true },
            onEdit = { editorTarget = it; showEditor = true },
            onDelete = { pendingDelete = it }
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

    if (showEditor) {
        EventEditorScreen(
            event = editorTarget,
            gateway = gateway,
            onDismiss = { showEditor = false },
            onSave = { event ->
                if (editorTarget == null) vm.add(event) else vm.update(event.copy(id = editorTarget!!.id))
                showEditor = false
            },
            onDelete = { event -> vm.remove(event); showEditor = false }
        )
    }
}

/** 倒计时内容区：排序栏 + 事件列表 + FAB */
@Composable
private fun CountdownContent(
    state: CountdownUiState,
    vm: CountdownViewModel,
    onAdd: () -> Unit,
    onEdit: (CountdownEvent) -> Unit,
    onDelete: (CountdownEvent) -> Unit
) {
    var menuTarget by remember { mutableStateOf<CountdownEvent?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp)
        ) {
            item {
                Text("今天", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(state.todayText, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
            }

            item {
                Text("排序", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    vm.sortOptions().forEach { opt ->
                        FilterChip(
                            selected = state.sort == opt,
                            onClick = { vm.setSort(opt) },
                            label = { Text(vm.sortLabel(opt)) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            if (state.events.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Text("还没有事件，点右下角 + 添加", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            items(state.events, key = { it.event.id }) { model ->
                EventCard(
                    model = model,
                    vm = vm,
                    onEdit = onEdit,
                    onLongPress = { menuTarget = it }
                )
            }
        }

        // 长按弹出菜单：编辑 / 删除（需求10）
        menuTarget?.let { target ->
            DropdownMenu(expanded = true, onDismissRequest = { menuTarget = null }) {
                DropdownMenuItem(
                    text = { Text("编辑") },
                    leadingIcon = { Icon(Icons.Filled.Edit, null) },
                    onClick = { onEdit(target); menuTarget = null }
                )
                DropdownMenuItem(
                    text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null) },
                    onClick = { onDelete(target); menuTarget = null }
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

/** 单个事件卡片：单击进入编辑，长按弹出操作菜单（不绑定快捷键） */
@Composable
private fun EventCard(
    model: EventUiModel,
    vm: CountdownViewModel,
    onEdit: (CountdownEvent) -> Unit,
    onLongPress: (CountdownEvent) -> Unit
) {
    val cardColor = runCatching { Color(android.graphics.Color.parseColor(model.event.colorHex)) }
        .getOrDefault(MaterialTheme.colorScheme.primary)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .pointerInput(model.event.id) {
                detectTapGestures(
                    onLongPress = { onLongPress(model.event) },
                    onTap = { onEdit(model.event) }
                )
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor.copy(alpha = 0.08f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(model.event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text("${model.resolvedDate} ${model.event.targetTime}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (model.event.note.isNotBlank()) {
                    Text(model.event.note, style = MaterialTheme.typography.bodySmall)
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
                    color = cardColor
                )
                Text(vm.formatDays(model.daysLeft), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
