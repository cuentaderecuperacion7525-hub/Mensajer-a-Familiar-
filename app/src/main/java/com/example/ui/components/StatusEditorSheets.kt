package com.example.ui.components

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.FamilyMemberEntity
import com.example.ui.theme.InterFontFamily
import com.example.util.StatusMusicTrack
import com.example.util.StatusStickerCatalog
import com.example.util.StatusStickerKind
import com.example.util.TimeFormatters
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val StudioSheetDark = Color(0xFF0E1219)
private val StudioSheetCard = Color(0xFF151B21)
private val StudioBlue = Color(0xFF2F7FE0)
private val StudioGreen = Color(0xFF25D366)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusStickerPickerSheet(
    onPickSticker: (kind: StatusStickerKind, value: String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Emojis, 1 = Útiles
    var searchQuery by remember { mutableStateOf("") }

    BackHandler(enabled = true) { onDismiss() }

    val filteredCategories = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            StatusStickerCatalog.categories
        } else {
            StatusStickerCatalog.categories.mapNotNull { cat ->
                val hits = cat.emojis.filter { (emoji, keywords) ->
                    emoji.contains(q) || keywords.contains(q) || cat.title.lowercase().contains(q)
                }
                if (hits.isEmpty()) null else cat.copy(emojis = hits)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(55f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = StudioSheetDark,
            contentColor = Color.White,
            shadowElevation = 18.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .pointerInput(Unit) { detectTapGestures { } }
                .testTag("status_sticker_picker_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Header with handle & close
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Stickers",
                        fontFamily = InterFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("sticker_sheet_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cerrar stickers",
                            tint = Color.White
                        )
                    }
                }

                // Tabs: Emojis / Útiles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val tabs = listOf("Emojis" to "sticker_tab_emojis", "Útiles" to "sticker_tab_useful")
                    tabs.forEachIndexed { idx, (label, tag) ->
                        val selected = activeTab == idx
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) StudioBlue.copy(alpha = 0.22f) else StudioSheetCard,
                            border = BorderStroke(
                                1.dp,
                                if (selected) StudioBlue else Color.White.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { activeTab = idx }
                                .testTag(tag)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontFamily = InterFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) Color(0xFF93C5FD) else Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                if (activeTab == 0) {
                    // Search bar for Emojis
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = StudioSheetCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .heightIn(min = 46.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Buscar emoji",
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Buscar emoji…",
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.5.sp,
                                        color = Color.White.copy(alpha = 0.50f)
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        autoCorrectEnabled = true
                                    ),
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.5.sp,
                                        color = Color.White
                                    ),
                                    cursorBrush = SolidColor(StudioBlue),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sticker_emoji_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Limpiar búsqueda",
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (filteredCategories.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No encontramos emojis para \"$searchQuery\".",
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(6),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            filteredCategories.forEach { cat ->
                                item(key = "hdr_${cat.id}", span = { GridItemSpan(6) }) {
                                    Text(
                                        text = cat.title,
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.65f),
                                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                    )
                                }
                                items(cat.emojis, key = { "${cat.id}_${it.first}" }) { (emoji, _) ->
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(StudioSheetCard)
                                            .clickable { onPickSticker(StatusStickerKind.EMOJI, emoji) }
                                            .semantics { contentDescription = "Sticker $emoji" }
                                            .testTag("sticker_emoji_$emoji"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = emoji, fontSize = 28.sp)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Tab 1: Útiles (Hora actual, Fecha de hoy, "Familia")
                    val currentTime = remember { StatusStickerCatalog.currentTimeBadgeText() }
                    val currentDate = remember { StatusStickerCatalog.currentDateBadgeText() }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Stickers dinámicos",
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.68f)
                        )

                        UsefulStickerOptionCard(
                            icon = Icons.Filled.AccessTime,
                            title = "Hora actual",
                            badgePreview = "🕒 $currentTime",
                            accentColor = StudioSheetCard,
                            testTag = "sticker_useful_time",
                            onClick = { onPickSticker(StatusStickerKind.TIME_BADGE, currentTime) }
                        )

                        UsefulStickerOptionCard(
                            icon = Icons.Filled.CalendarToday,
                            title = "Fecha de hoy",
                            badgePreview = "📅 $currentDate",
                            accentColor = StudioSheetCard,
                            testTag = "sticker_useful_date",
                            onClick = { onPickSticker(StatusStickerKind.DATE_BADGE, currentDate) }
                        )

                        UsefulStickerOptionCard(
                            icon = Icons.Filled.FamilyRestroom,
                            title = "Etiqueta Familia",
                            badgePreview = "👨‍👩‍👧‍👦 Familia",
                            accentColor = StudioBlue,
                            testTag = "sticker_useful_family",
                            onClick = { onPickSticker(StatusStickerKind.FAMILY_BADGE, "Familia") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsefulStickerOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    badgePreview: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSheetCard,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = accentColor,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
            ) {
                Text(
                    text = badgePreview,
                    fontFamily = InterFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

internal fun computeTrimmerWindowRange(
    totalWidthPx: Float,
    strokePadPx: Float,
    trimStartSec: Float,
    trimDurationSec: Int,
    totalDurationSec: Int
): Pair<Float, Float> {
    val safeTotalSec = totalDurationSec.coerceAtLeast(1)
    val safeTrimSec = trimDurationSec.coerceIn(1, safeTotalSec)
    val usableW = (totalWidthPx - strokePadPx * 2f).coerceAtLeast(12f)
    val boxRatio = (safeTrimSec.toFloat() / safeTotalSec.toFloat()).coerceIn(0.24f, 1f)
    val winW = (usableW * boxRatio).coerceAtLeast(24f).coerceAtMost(usableW)
    val travelW = (usableW - winW).coerceAtLeast(0f)
    val maxStart = (safeTotalSec - safeTrimSec).coerceAtLeast(0)
    val startFrac = if (maxStart > 0) (trimStartSec / maxStart.toFloat()).coerceIn(0f, 1f) else 0f
    val winLeft = strokePadPx + travelW * startFrac
    return winLeft to (winLeft + winW)
}

@Composable
fun StatusMusicTrimmerSheet(
    track: StatusMusicTrack,
    onConfirm: (StatusMusicTrack) -> Unit,
    onDismiss: () -> Unit
) {
    var effectiveTotalSec by remember(track.trackId, track.previewUrl) {
        mutableIntStateOf(track.durationSec.coerceIn(10, 90))
    }
    val maxWindowSec = effectiveTotalSec.coerceAtMost(30)
    val initialTrimLen = remember(track.trackId) {
        val rawTotal = track.durationSec.coerceIn(10, 90)
        val rawMax = rawTotal.coerceAtMost(30)
        if (track.trimStartSec == 0 && track.trimDurationSec == 30 && rawTotal > 15) {
            15
        } else {
            track.trimDurationSec.coerceIn(5, rawMax)
        }
    }
    var trimStartSec by remember(track.trackId) {
        mutableIntStateOf(track.trimStartSec.coerceIn(0, (effectiveTotalSec - 5).coerceAtLeast(0)))
    }
    var trimLenSec by remember(track.trackId) {
        mutableIntStateOf(initialTrimLen.coerceIn(5, maxWindowSec))
    }
    var dragStartSec by remember(track.trackId) { mutableStateOf<Float?>(null) }

    // Clamp window inside total duration
    LaunchedEffect(effectiveTotalSec, trimStartSec, trimLenSec) {
        if (trimLenSec > maxWindowSec) {
            trimLenSec = maxWindowSec
        }
        val maxStart = (effectiveTotalSec - trimLenSec).coerceAtLeast(0)
        if (trimStartSec > maxStart) {
            trimStartSec = maxStart
        }
    }

    var mediaPlayer by remember(track.previewUrl) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(track.previewUrl) { mutableStateOf(false) }
    var currentPosSec by remember(track.trackId) { mutableFloatStateOf(trimStartSec.toFloat()) }
    var waveWidthPx by remember { mutableFloatStateOf(1f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isAppInBackground by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    isAppInBackground = true
                    runCatching { mediaPlayer?.takeIf { it.isPlaying }?.pause() }
                }
                Lifecycle.Event.ON_RESUME -> {
                    isAppInBackground = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val barHeights = remember(track.trackId) {
        val seed = abs(track.trackId.hashCode()) % 97
        List(46) { idx ->
            if (idx % 2 == 1) {
                0.20f
            } else {
                val v = sin((idx + seed) * 0.45) * 0.28 + sin((idx * 1.3 + seed) * 0.22) * 0.22
                (0.56f + v.toFloat()).coerceIn(0.32f, 0.96f)
            }
        }
    }

    DisposableEffect(track.previewUrl) {
        val mp = MediaPlayer()
        mediaPlayer = mp
        runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(track.previewUrl)
            mp.isLooping = false
            mp.setOnPreparedListener { ready ->
                if (mediaPlayer === ready) {
                    if (ready.duration > 0) {
                        val realDurSec = ((ready.duration + 400) / 1000).coerceIn(10, 90)
                        effectiveTotalSec = realDurSec
                    }
                    isPrepared = true
                    runCatching {
                        ready.seekTo(trimStartSec * 1000)
                        if (!isAppInBackground) ready.start()
                    }
                }
            }
            mp.setOnErrorListener { _, _, _ -> true }
            mp.prepareAsync()
        }.onFailure {
            runCatching { mp.release() }
            mediaPlayer = null
        }
        onDispose {
            val current = mediaPlayer
            mediaPlayer = null
            if (current != null) {
                runCatching { if (current.isPlaying) current.stop() }
                runCatching { current.reset() }
                runCatching { current.release() }
            }
        }
    }

    // Auto-play preview in a seamless loop inside [trimStartSec, trimStartSec + trimLenSec]
    LaunchedEffect(isPrepared, effectiveTotalSec, trimStartSec, trimLenSec, isAppInBackground) {
        val mp = mediaPlayer ?: return@LaunchedEffect
        if (isAppInBackground) {
            runCatching { if (mp.isPlaying) mp.pause() }
            return@LaunchedEffect
        }
        if (!isPrepared) return@LaunchedEffect
        val startMs = trimStartSec * 1000
        val endMs = (trimStartSec + trimLenSec).coerceAtMost(effectiveTotalSec) * 1000
        runCatching {
            if (mp.currentPosition < startMs || mp.currentPosition >= endMs) {
                mp.seekTo(startMs)
            }
            if (!mp.isPlaying) mp.start()
        }
        while (true) {
            runCatching {
                val posMs = mp.currentPosition
                if (posMs >= endMs) {
                    mp.seekTo(startMs)
                    currentPosSec = trimStartSec.toFloat()
                } else {
                    currentPosSec = posMs / 1000f
                }
            }
            delay(60L)
        }
    }

    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(58f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Color(0xFF0A0E14).copy(alpha = 0.96f),
            contentColor = Color.White,
            shadowElevation = 20.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .pointerInput(Unit) { detectTapGestures { } }
                .testTag("status_music_trimmer_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val durationOptions = remember(maxWindowSec) {
                    buildList {
                        if (maxWindowSec >= 10) add(10)
                        if (maxWindowSec >= 15) add(15)
                        if (maxWindowSec > 15) add(maxWindowSec) else if (isEmpty()) add(maxWindowSec)
                    }.distinct()
                }
                if (durationOptions.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = StudioSheetCard,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val currentIdx = durationOptions.indexOf(trimLenSec)
                                val nextLen = durationOptions[(currentIdx + 1) % durationOptions.size]
                                dragStartSec = null
                                trimLenSec = nextLen
                                val maxStart = (effectiveTotalSec - nextLen).coerceAtLeast(0)
                                if (trimStartSec > maxStart) trimStartSec = maxStart
                                currentPosSec = trimStartSec.toFloat()
                            }
                            .testTag("music_trimmer_duration_toggle")
                    ) {
                        Text(
                            text = "$trimLenSec s",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Movable capsule along the entire waveform line (tap or drag anywhere to select song fragment)
                val activeStartSec = dragStartSec ?: trimStartSec.toFloat()
                val windowProgress = if (dragStartSec != null) {
                    0f
                } else {
                    ((currentPosSec - trimStartSec.toFloat()) / trimLenSec.coerceAtLeast(1).toFloat())
                        .coerceIn(0f, 1f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .onSizeChanged { waveWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                        .pointerInput(effectiveTotalSec, trimLenSec) {
                            detectTapGestures { tapOffset ->
                                val maxStart = (effectiveTotalSec - trimLenSec).coerceAtLeast(0)
                                if (maxStart > 0 && waveWidthPx > 0f) {
                                    val strokePadPx = 1.5.dp.toPx()
                                    val (winLeftPx, winRightPx) = computeTrimmerWindowRange(
                                        totalWidthPx = waveWidthPx,
                                        strokePadPx = strokePadPx,
                                        trimStartSec = dragStartSec ?: trimStartSec.toFloat(),
                                        trimDurationSec = trimLenSec,
                                        totalDurationSec = effectiveTotalSec
                                    )
                                    val winW = winRightPx - winLeftPx
                                    val usableW = (waveWidthPx - strokePadPx * 2f).coerceAtLeast(12f)
                                    val travelW = (usableW - winW).coerceAtLeast(1f)
                                    val desiredLeft = (tapOffset.x - winW / 2f).coerceIn(strokePadPx, strokePadPx + travelW)
                                    val frac = ((desiredLeft - strokePadPx) / travelW).coerceIn(0f, 1f)
                                    val nextStart = (frac * maxStart.toFloat()).roundToInt().coerceIn(0, maxStart)
                                    dragStartSec = null
                                    trimStartSec = nextStart
                                    currentPosSec = nextStart.toFloat()
                                    if (isPrepared) {
                                        runCatching { mediaPlayer?.seekTo(nextStart * 1000) }
                                    }
                                }
                            }
                        }
                        .pointerInput(effectiveTotalSec, trimLenSec) {
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    val maxStart = (effectiveTotalSec - trimLenSec).coerceAtLeast(0)
                                    if (maxStart > 0 && waveWidthPx > 0f) {
                                        val strokePadPx = 1.5.dp.toPx()
                                        val (winLeftPx, winRightPx) = computeTrimmerWindowRange(
                                            totalWidthPx = waveWidthPx,
                                            strokePadPx = strokePadPx,
                                            trimStartSec = trimStartSec.toFloat(),
                                            trimDurationSec = trimLenSec,
                                            totalDurationSec = effectiveTotalSec
                                        )
                                        val winW = winRightPx - winLeftPx
                                        val usableW = (waveWidthPx - strokePadPx * 2f).coerceAtLeast(12f)
                                        val travelW = (usableW - winW).coerceAtLeast(1f)
                                        val slop = 14.dp.toPx()
                                        dragStartSec = if (startOffset.x in (winLeftPx - slop)..(winRightPx + slop)) {
                                            trimStartSec.toFloat()
                                        } else {
                                            val desiredLeft = (startOffset.x - winW / 2f).coerceIn(strokePadPx, strokePadPx + travelW)
                                            val frac = ((desiredLeft - strokePadPx) / travelW).coerceIn(0f, 1f)
                                            (frac * maxStart.toFloat()).coerceIn(0f, maxStart.toFloat())
                                        }
                                    }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val maxStart = (effectiveTotalSec - trimLenSec).coerceAtLeast(0)
                                    if (maxStart > 0 && waveWidthPx > 0f) {
                                        val strokePadPx = 1.5.dp.toPx()
                                        val (winLeftPx, winRightPx) = computeTrimmerWindowRange(
                                            totalWidthPx = waveWidthPx,
                                            strokePadPx = strokePadPx,
                                            trimStartSec = dragStartSec ?: trimStartSec.toFloat(),
                                            trimDurationSec = trimLenSec,
                                            totalDurationSec = effectiveTotalSec
                                        )
                                        val winW = winRightPx - winLeftPx
                                        val usableW = (waveWidthPx - strokePadPx * 2f).coerceAtLeast(12f)
                                        val travelW = (usableW - winW).coerceAtLeast(1f)
                                        val base = dragStartSec ?: trimStartSec.toFloat()
                                        val deltaSec = (dragAmount / travelW) * maxStart.toFloat()
                                        val nextFloat = (base + deltaSec).coerceIn(0f, maxStart.toFloat())
                                        dragStartSec = nextFloat
                                        val rounded = nextFloat.roundToInt().coerceIn(0, maxStart)
                                        if (rounded != trimStartSec) {
                                            trimStartSec = rounded
                                            currentPosSec = rounded.toFloat()
                                            if (isPrepared) {
                                                runCatching { mediaPlayer?.seekTo(rounded * 1000) }
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val maxStart = (effectiveTotalSec - trimLenSec).coerceAtLeast(0)
                                    val finalSec = (dragStartSec ?: trimStartSec.toFloat()).roundToInt().coerceIn(0, maxStart)
                                    dragStartSec = null
                                    trimStartSec = finalSec
                                    currentPosSec = finalSec.toFloat()
                                    if (isPrepared) {
                                        runCatching { mediaPlayer?.seekTo(finalSec * 1000) }
                                    }
                                },
                                onDragCancel = {
                                    dragStartSec = null
                                }
                            )
                        }
                        .testTag("music_trimmer_waveform")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val strokePadPx = 1.5.dp.toPx()
                        val (winLeft, winRight) = computeTrimmerWindowRange(
                            totalWidthPx = w,
                            strokePadPx = strokePadPx,
                            trimStartSec = activeStartSec,
                            trimDurationSec = trimLenSec,
                            totalDurationSec = effectiveTotalSec
                        )
                        val winW = (winRight - winLeft).coerceAtLeast(12f)
                        val innerH = (h - strokePadPx * 2f).coerceAtLeast(8f)
                        val winRadius = 11.dp.toPx()

                        // Dark capsule base behind selected fragment
                        drawRoundRect(
                            color = Color(0xFF06090D),
                            topLeft = Offset(winLeft, strokePadPx),
                            size = Size(winW, innerH),
                            cornerRadius = CornerRadius(winRadius, winRadius)
                        )

                        // Progressive green sweep inside movable capsule
                        val windowPath = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    rect = Rect(winLeft, strokePadPx, winRight, strokePadPx + innerH),
                                    cornerRadius = CornerRadius(winRadius, winRadius)
                                )
                            )
                        }
                        clipPath(windowPath) {
                            drawRect(
                                color = StudioGreen,
                                topLeft = Offset(winLeft, strokePadPx),
                                size = Size(winW * windowProgress, innerH)
                            )
                        }

                        // Alternating vertical bars and dots across full width
                        val count = barHeights.size
                        val slotW = w / count.toFloat()
                        val barW = (slotW * 0.42f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                        barHeights.forEachIndexed { idx, amp ->
                            val cx = (idx + 0.5f) * slotW
                            val inWindow = cx in winLeft..winRight
                            val bh = (innerH * 0.72f * amp).coerceAtLeast(4.dp.toPx())
                            val topY = strokePadPx + (innerH - bh) / 2f
                            drawRoundRect(
                                color = if (inWindow) Color.White else Color.White.copy(alpha = 0.28f),
                                topLeft = Offset(cx - barW / 2f, topY),
                                size = Size(barW, bh),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }

                        // Crisp white capsule border around movable window
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(winLeft, strokePadPx),
                            size = Size(winW, innerH),
                            cornerRadius = CornerRadius(winRadius, winRadius),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        val maxStart = (effectiveTotalSec - trimLenSec).coerceAtLeast(0)
                        val finalStart = trimStartSec.coerceIn(0, maxStart)
                        onConfirm(
                            track.copy(
                                durationSec = effectiveTotalSec,
                                trimStartSec = finalStart,
                                trimDurationSec = trimLenSec
                            )
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioBlue,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 108.dp, minHeight = 44.dp)
                        .testTag("music_trimmer_confirm")
                ) {
                    Text(
                        text = "OK",
                        fontFamily = InterFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun StatusAudiencePickerSheet(
    allMembers: List<FamilyMemberEntity>,
    activeMemberId: String,
    selectedAudienceIds: List<String>?,
    onApplyAudience: (List<String>?) -> Unit,
    onDismiss: () -> Unit
) {
    val otherMembers = remember(allMembers, activeMemberId) {
        allMembers.filter { it.id != activeMemberId }
    }
    var useSpecificPeople by remember(selectedAudienceIds) {
        mutableStateOf(selectedAudienceIds != null)
    }
    var checkedIds by remember(selectedAudienceIds, otherMembers) {
        mutableStateOf(
            selectedAudienceIds?.toSet() ?: otherMembers.map { it.id }.toSet()
        )
    }

    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(56f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.60f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )

        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = StudioSheetDark,
            contentColor = Color.White,
            shadowElevation = 20.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.68f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .pointerInput(Unit) { detectTapGestures { } }
                .testTag("status_audience_picker_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "¿Quién puede ver este momento?",
                        fontFamily = InterFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cerrar audiencia",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Option 1: Toda la familia
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (!useSpecificPeople) StudioBlue.copy(alpha = 0.16f) else StudioSheetCard,
                    border = BorderStroke(
                        1.dp,
                        if (!useSpecificPeople) StudioBlue else Color.White.copy(alpha = 0.10f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { useSpecificPeople = false }
                        .testTag("audience_option_all_family")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = !useSpecificPeople,
                            onClick = { useSpecificPeople = false },
                            colors = RadioButtonDefaults.colors(selectedColor = StudioBlue)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.Group,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Toda la familia",
                                fontFamily = InterFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                            Text(
                                text = "Todos los integrantes de tu familia podrán verlo",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Option 2: Personas concretas
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (useSpecificPeople) StudioBlue.copy(alpha = 0.16f) else StudioSheetCard,
                    border = BorderStroke(
                        1.dp,
                        if (useSpecificPeople) StudioBlue else Color.White.copy(alpha = 0.10f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { useSpecificPeople = true }
                        .testTag("audience_option_specific")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = useSpecificPeople,
                            onClick = { useSpecificPeople = true },
                            colors = RadioButtonDefaults.colors(selectedColor = StudioBlue)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Personas concretas",
                                fontFamily = InterFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                            Text(
                                text = "Elige exactamente quién verá este momento",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (otherMembers.isEmpty()) {
                        item {
                            Text(
                                text = "Aún no hay otros familiares registrados en tu grupo.",
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.60f),
                                modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
                            )
                        }
                    } else if (useSpecificPeople) {
                        items(otherMembers, key = { it.id }) { member ->
                            val checked = checkedIds.contains(member.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StudioSheetCard)
                                    .clickable {
                                        checkedIds = if (checked) checkedIds - member.id else checkedIds + member.id
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("audience_member_row_${member.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MemberAvatar(
                                    emoji = member.avatarEmoji,
                                    colorHex = member.avatarColorHex,
                                    photoData = member.avatarPhotoData,
                                    nameForInitials = member.name,
                                    size = 36.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.name,
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White
                                    )
                                    if (member.roleLabel.isNotBlank()) {
                                        Text(
                                            text = member.roleLabel,
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.62f)
                                        )
                                    }
                                }
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        checkedIds = if (isChecked) checkedIds + member.id else checkedIds - member.id
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = StudioBlue,
                                        uncheckedColor = Color.White.copy(alpha = 0.55f),
                                        checkmarkColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val canConfirm = !useSpecificPeople || checkedIds.isNotEmpty() || otherMembers.isEmpty()
                Button(
                    onClick = {
                        if (!useSpecificPeople) {
                            onApplyAudience(null)
                        } else {
                            onApplyAudience(checkedIds.toList())
                        }
                    },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("audience_apply_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (useSpecificPeople) {
                            "Aplicar (${checkedIds.size} selec.)"
                        } else {
                            "Listo · Toda la familia"
                        },
                        fontFamily = InterFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
