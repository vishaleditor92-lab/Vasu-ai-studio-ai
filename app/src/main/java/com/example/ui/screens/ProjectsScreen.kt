package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DataUiState
import com.example.data.model.SavedProject
import com.example.data.model.ToolType
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioSelectableChip
import com.example.ui.components.toolAccentColor
import com.example.ui.components.toolIcon
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProjectsScreen(
    projectsState: DataUiState<List<SavedProject>>,
    onOpenProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onCreateNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedToolFilter by remember { mutableStateOf<String>("all") }
    var pendingDeleteProject by remember { mutableStateOf<SavedProject?>(null) }

    val filterItems = remember {
        listOf("all" to "All") + ToolType.entries.map { it.id to it.shortTitle }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("projects_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Saved Projects",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Synced securely to your cloud studio library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search saved stories, scripts, prompts...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search saved projects"
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("projects_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterItems.forEach { (id, label) ->
                    StudioSelectableChip(
                        text = label,
                        selected = selectedToolFilter == id,
                        onClick = { selectedToolFilter = id },
                        modifier = Modifier.testTag("project_filter_$id")
                    )
                }
            }
        }

        when (projectsState) {
            is DataUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            is DataUiState.Error -> {
                item {
                    StudioEmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Unable to load projects",
                        subtitle = projectsState.message
                    )
                }
            }

            is DataUiState.Success -> {
                val filtered = projectsState.data.filter { project ->
                    val matchesType = selectedToolFilter == "all" || project.toolType == selectedToolFilter
                    val matchesQuery = searchQuery.isBlank() ||
                        project.title.contains(searchQuery, ignoreCase = true) ||
                        project.topic.contains(searchQuery, ignoreCase = true) ||
                        project.category.contains(searchQuery, ignoreCase = true) ||
                        project.summary.contains(searchQuery, ignoreCase = true)
                    matchesType && matchesQuery
                }

                if (projectsState.data.isEmpty()) {
                    item {
                        StudioEmptyState(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Your studio library is empty",
                            subtitle = "Generate content with any AI tool and tap Save to access your scripts, prompts, and video packs anytime.",
                            actionLabel = "Open AI Tools",
                            onAction = onCreateNew
                        )
                    }
                } else if (filtered.isEmpty()) {
                    item {
                        StudioEmptyState(
                            icon = Icons.Rounded.Search,
                            title = "No matching projects",
                            subtitle = "Try another keyword or switch back to All categories.",
                            actionLabel = "Show All",
                            onAction = {
                                searchQuery = ""
                                selectedToolFilter = "all"
                            }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { project ->
                        SavedProjectCard(
                            project = project,
                            onOpen = { onOpenProject(project.id) },
                            onDeleteClick = { pendingDeleteProject = project }
                        )
                    }
                }
            }
        }
    }

    pendingDeleteProject?.let { toDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProject = null },
            title = { Text("Delete Project?") },
            text = { Text("Remove \"${toDelete.title}\" permanently from your cloud library?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProject(toDelete.id)
                        pendingDeleteProject = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_project_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProject = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SavedProjectCard(
    project: SavedProject,
    onOpen: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val tool = ToolType.fromId(project.toolType)
    val accent = toolAccentColor(tool)
    val formattedDate = project.createdAt?.toDate()?.let {
        SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()).format(it)
    } ?: "Just now"

    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_project_card_${project.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = toolIcon(tool),
                        contentDescription = tool.title,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_project_button_${project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete project",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (project.summary.isNotBlank()) {
                Text(
                    text = project.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioBadge(text = tool.shortTitle, accentColor = accent)
                StudioBadge(text = project.language, accentColor = MaterialTheme.colorScheme.tertiary)
                StudioBadge(
                    text = "${project.sections.size} cards",
                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
