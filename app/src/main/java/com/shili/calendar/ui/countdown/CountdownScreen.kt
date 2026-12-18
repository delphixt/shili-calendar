/*
 * CountdownScreen.kt —— 倒计时首页（App 主界面）
 * 作用：显示"距某事件还有 N 天"，列出所有事件卡片，支持手势快捷键与编辑弹窗。
 * 教学注释：
 *   - collectAsState 把 ViewModel 的 StateFlow 转成 Compose 状态，状态变化自动重组 UI。
 *   - pointerInput + detectTapGestures 实现双击/长按手势（对应配置里的"快捷键"）。
 *   - Dialog 承载新增/编辑事件，避免多开一个 Activity。
 */
package com.shili.calendar.ui.countdown

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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

/**
 * 倒计时路由：持有 ViewModel 与"编辑弹窗"状态，处理页面级导航。
 * @param onOpenMarquee 跳转到字幕页（手势长按的绑定动作之一）
 */
@Composable
fun CountdownRoute(
    gateway: CalendarGateway,
    repo: EventRepository,
    onOpenMarquee: () -> Unit
) {
    val vm: CountdownViewModel = viewModel(factory = CountdownVmFactory(repo, gateway))
    val state by vm.uiState.collectAsState()

    // 编辑弹窗状态：editorTarget == null 且 showEditor=true 表示新建
    var showEditor by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<CountdownEvent?>(null) }

    Box(Modifier.fillMaxSize()) {
        CountdownContent(
            state = state,
            vm = vm,
            onAdd = { editorTarget = null; showEditor = true },
            onEdit = { editorTarget = it; showEditor = true },
            onOpenMarquee = onOpenMarquee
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

/** 倒计时内容区：大数字 + 事件卡片列表 + FAB */
@Composable
private fun CountdownContent(
    state: CountdownUiState,
    vm: CountdownViewModel,
    onAdd: () -> Unit,
    onEdit: (CountdownEvent) -> Unit,
    onOpenMarquee: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp)
        ) {
            item {
                Text("今天", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(state.todayText, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
            }
            if (state.events.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        Text("还没有事件，点右下角 + 添加", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(state.events, key = { it.event.id }) { model ->
                EventCard(
                    model = model,
                    showLunar = false, // V1 简化；V2 可从配置读取
                    vm = vm,
                    onEdit = onEdit,
                    onOpenMarquee = onOpenMarquee
                )
            }
        }
        // 悬浮添加按钮（FAB）
        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "添加日期")
        }
    }
}

/** 单个事件卡片：点击编辑、双击打开字幕、长按也可打开字幕（演示手势快捷键） */
@Composable
private fun EventCard(
    model: EventUiModel,
    showLunar: Boolean,
    vm: CountdownViewModel,
    onEdit: (CountdownEvent) -> Unit,
    onOpenMarquee: () -> Unit
) {
    val cardColor = runCatching { Color(android.graphics.Color.parseColor(model.event.colorHex)) }
        .getOrDefault(MaterialTheme.colorScheme.error)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onOpenMarquee() },   // 双击 -> 字幕（演示自定义手势）
                    onLongPress = { onOpenMarquee() },   // 长按 -> 字幕
                    onTap = { onEdit(model.event) }      // 单击 -> 编辑
                )
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor.copy(alpha = 0.10f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(model.event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text("${model.resolvedDate} ${model.event.targetTime}", style = MaterialTheme.typography.bodySmall,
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
                Text(
                    vm.formatDays(model.daysLeft),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
