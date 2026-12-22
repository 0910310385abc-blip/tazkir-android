package com.tazkir.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tazkir.app.model.TaskCategory
import com.tazkir.app.model.TaskFilter
import com.tazkir.app.model.TaskStats
import com.tazkir.app.ui.components.AddEditTaskSheet
import com.tazkir.app.ui.components.TaskCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "تذكير",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "مهامك محفوظة محلياً بدون تسجيل دخول",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (uiState.stats.completedCount > 0) {
                        IconButton(onClick = { viewModel.clearCompletedTasks() }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = "مسح المهام المكتملة"
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.openAddSheet() },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null
                    )
                },
                text = { Text("مهمة جديدة") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!hasNotificationPermission) {
                NotificationPermissionBanner(
                    onEnableClick = onRequestNotificationPermission,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            StatsSummaryCard(
                stats = uiState.stats,
                onFilterClick = { viewModel.selectFilter(it) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("ابحث في مهامك...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "مسح البحث"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TaskFilter.entries) { filter ->
                    val countSuffix = when (filter) {
                        TaskFilter.ALL -> if (uiState.stats.activeCount > 0) " (${uiState.stats.activeCount})" else ""
                        TaskFilter.TODAY -> if (uiState.stats.todayCount > 0) " (${uiState.stats.todayCount})" else ""
                        TaskFilter.OVERDUE -> if (uiState.stats.overdueCount > 0) " (${uiState.stats.overdueCount})" else ""
                        TaskFilter.COMPLETED -> if (uiState.stats.completedCount > 0) " (${uiState.stats.completedCount})" else ""
                        TaskFilter.UPCOMING -> ""
                    }
                    FilterChip(
                        selected = uiState.selectedFilter == filter,
                        onClick = { viewModel.selectFilter(filter) },
                        label = { Text("${filter.labelAr}$countSuffix") }
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TaskCategory.entries) { category ->
                    FilterChip(
                        selected = uiState.selectedCategory == category,
                        onClick = { viewModel.selectCategory(category) },
                        label = { Text(category.labelAr) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (uiState.visibleTasks.isEmpty()) {
                EmptyTasksState(
                    filter = uiState.selectedFilter,
                    hasQuery = uiState.searchQuery.isNotBlank() || uiState.selectedCategory != null,
                    onResetFilters = {
                        viewModel.updateSearchQuery("")
                        viewModel.selectCategory(null)
                        viewModel.selectFilter(TaskFilter.ALL)
                    },
                    onAddTask = { viewModel.openAddSheet() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = uiState.visibleTasks,
                        key = { it.id }
                    ) { task ->
                        TaskCard(
                            task = task,
                            onToggleComplete = { viewModel.toggleTaskCompletion(task) },
                            onClick = { viewModel.openEditSheet(task) },
                            onSnooze15Min = { viewModel.snooze15Minutes(task) },
                            onDelete = { viewModel.deleteTask(task) }
                        )
                    }
                }
            }
        }
    }

    if (uiState.isSheetOpen) {
        AddEditTaskSheet(
            editingTask = uiState.editingTask,
            onDismiss = { viewModel.closeSheet() },
            onSave = { title, notes, reminderMillis, priority, category, repeat ->
                viewModel.saveTask(
                    title = title,
                    notes = notes,
                    reminderTimeMillis = reminderMillis,
                    priority = priority,
                    category = category,
                    repeatInterval = repeat
                )
            }
        )
    }
}

@Composable
private fun NotificationPermissionBanner(
    onEnableClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "فعّل إذن الإشعارات لتصلك تنبيهات المهام في وقتها.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(onClick = onEnableClick) {
                Text("تفعيل")
            }
        }
    }
}

@Composable
private fun StatsSummaryCard(
    stats: TaskStats,
    onFilterClick: (TaskFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatCell(
                label = "اليوم",
                value = stats.todayCount.toString(),
                onClick = { onFilterClick(TaskFilter.TODAY) }
            )
            StatCell(
                label = "النشطة",
                value = stats.activeCount.toString(),
                onClick = { onFilterClick(TaskFilter.ALL) }
            )
            StatCell(
                label = "المتأخرة",
                value = stats.overdueCount.toString(),
                highlightError = stats.overdueCount > 0,
                onClick = { onFilterClick(TaskFilter.OVERDUE) }
            )
            StatCell(
                label = "المكتملة",
                value = stats.completedCount.toString(),
                onClick = { onFilterClick(TaskFilter.COMPLETED) }
            )
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    onClick: () -> Unit,
    highlightError: Boolean = false
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (highlightError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyTasksState(
    filter: TaskFilter,
    hasQuery: Boolean,
    onResetFilters: () -> Unit,
    onAddTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (filter == TaskFilter.COMPLETED) {
                    Icons.Outlined.CheckCircleOutline
                } else {
                    Icons.Outlined.TaskAlt
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = when {
                    hasQuery -> "لا توجد مهام مطابقة للبحث أو التصنيف"
                    filter == TaskFilter.TODAY -> "لا توجد مهام مجدولة لليوم"
                    filter == TaskFilter.OVERDUE -> "ممتاز! لا توجد مهام متأخرة"
                    filter == TaskFilter.COMPLETED -> "لم تكتمل أي مهمة بعد"
                    else -> "قائمتك فارغة حالياً"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasQuery) {
                    "جرّب تغيير كلمة البحث أو مسح الفلاتر."
                } else {
                    "أضف مهمة جديدة وحدد موعد التذكير وسننبهك في الوقت المناسب."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (hasQuery) {
                TextButton(onClick = onResetFilters) {
                    Text("عرض كل المهام")
                }
            } else {
                Button(onClick = onAddTask) {
                    Text("إضافة أول مهمة")
                }
            }
        }
    }
}
