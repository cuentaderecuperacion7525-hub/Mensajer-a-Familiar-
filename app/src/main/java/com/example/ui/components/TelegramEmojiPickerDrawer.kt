package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.EmojiCatalog
import com.example.util.EmojiCategory
import kotlinx.coroutines.launch

@Composable
fun TelegramEmojiPickerDrawer(
    recentEmojis: List<String>,
    onSelectEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    onSwitchToKeyboard: () -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val recentSet = remember(recentEmojis) { recentEmojis.toSet() }
    val searchResults = remember(searchQuery) {
        if (searchQuery.isBlank()) emptyList() else EmojiCatalog.search(searchQuery)
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank()) {
            gridState.scrollToItem(0)
        }
    }

    // Compute exact grid item indices of each category header for instant tab jumping and active-tab sync.
    val sectionStartIndices = remember(recentEmojis) {
        val map = LinkedHashMap<EmojiCategory, Int>()
        var cursor = 0
        if (recentEmojis.isNotEmpty()) {
            map[EmojiCategory.RECENTS] = cursor
            cursor += 1 + recentEmojis.size
        } else {
            map[EmojiCategory.RECENTS] = 0
        }
        EmojiCatalog.sections.forEach { section ->
            map[section.category] = cursor
            cursor += 1 + section.items.size
        }
        map
    }

    val activeCategory by remember(sectionStartIndices, searchQuery) {
        derivedStateOf {
            if (searchQuery.isNotBlank()) return@derivedStateOf null
            val firstIdx = gridState.firstVisibleItemIndex
            var current = EmojiCategory.RECENTS
            for ((cat, startIdx) in sectionStartIndices) {
                if (firstIdx >= startIdx) {
                    current = cat
                } else {
                    break
                }
            }
            current
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(316.dp)
            .testTag("chat_emoji_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
        ) {
            // Top Category Icon Strip (Telegram style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmojiCategory.entries.forEach { category ->
                    val isSelected = activeCategory == category
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .padding(horizontal = 1.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                            )
                            .clickable {
                                focusManager.clearFocus()
                                onSearchFocusChanged(false)
                                searchQuery = ""
                                val targetIndex = sectionStartIndices[category] ?: 0
                                scope.launch {
                                    gridState.scrollToItem(targetIndex)
                                }
                            }
                            .semantics { contentDescription = category.title }
                            .testTag("emoji_category_tab_${category.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon(category),
                            contentDescription = category.title,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Search Bar ("Buscar")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Buscar",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focusState ->
                                    onSearchFocusChanged(focusState.isFocused)
                                }
                                .testTag("emoji_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("emoji_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Limpiar búsqueda",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Full Categorized Emoji Grid
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (searchQuery.isNotBlank() && searchResults.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "No se encontraron emojis para \"$searchQuery\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 44.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("emoji_picker_grid")
                    ) {
                        if (searchQuery.isNotBlank()) {
                            item(
                                key = "search_header",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                EmojiSectionHeader(title = "Resultados (${searchResults.size})")
                            }
                            items(
                                items = searchResults,
                                key = { "search_${it.emoji}" }
                            ) { entry ->
                                EmojiGridCell(
                                    emoji = entry.emoji,
                                    tag = "emoji_picker_item_${entry.emoji}",
                                    onClick = { onSelectEmoji(entry.emoji) }
                                )
                            }
                        } else {
                            if (recentEmojis.isNotEmpty()) {
                                item(
                                    key = "header_${EmojiCategory.RECENTS.id}",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    EmojiSectionHeader(title = EmojiCategory.RECENTS.title)
                                }
                                items(
                                    items = recentEmojis,
                                    key = { "recent_$it" }
                                ) { emoji ->
                                    EmojiGridCell(
                                        emoji = emoji,
                                        tag = "emoji_picker_item_$emoji",
                                        onClick = { onSelectEmoji(emoji) }
                                    )
                                }
                            }

                            EmojiCatalog.sections.forEach { section ->
                                item(
                                    key = "header_${section.category.id}",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    EmojiSectionHeader(title = section.category.title)
                                }
                                items(
                                    items = section.items,
                                    key = { "${section.category.id}_${it.emoji}" }
                                ) { entry ->
                                    val cellTag = if (entry.emoji in recentSet) {
                                        "emoji_picker_cat_item_${entry.emoji}"
                                    } else {
                                        "emoji_picker_item_${entry.emoji}"
                                    }
                                    EmojiGridCell(
                                        emoji = entry.emoji,
                                        tag = cellTag,
                                        onClick = { onSelectEmoji(entry.emoji) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Bottom Action Bar: [ Keyboard | Emojis pill | Backspace ]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        focusManager.clearFocus()
                        onSearchFocusChanged(false)
                        onSwitchToKeyboard()
                    },
                    modifier = Modifier.testTag("emoji_drawer_keyboard_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Keyboard,
                        contentDescription = "Volver al teclado",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = "Emojis",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = onBackspace,
                    modifier = Modifier.testTag("emoji_drawer_backspace_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Backspace,
                        contentDescription = "Borrar emoji o carácter",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmojiSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp)
    )
}

@Composable
private fun EmojiGridCell(
    emoji: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = emoji }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emoji,
            fontSize = 25.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun categoryIcon(category: EmojiCategory): ImageVector = when (category) {
    EmojiCategory.RECENTS -> Icons.Outlined.Schedule
    EmojiCategory.SMILEYS_AND_PEOPLE -> Icons.Outlined.SentimentSatisfied
    EmojiCategory.ANIMALS_AND_NATURE -> Icons.Outlined.Pets
    EmojiCategory.FOOD_AND_DRINK -> Icons.Outlined.Restaurant
    EmojiCategory.ACTIVITIES -> Icons.Outlined.SportsSoccer
    EmojiCategory.TRAVEL_AND_PLACES -> Icons.Outlined.DirectionsCar
    EmojiCategory.OBJECTS -> Icons.Outlined.Lightbulb
    EmojiCategory.SYMBOLS -> Icons.Outlined.FavoriteBorder
    EmojiCategory.FLAGS -> Icons.Outlined.Flag
}
