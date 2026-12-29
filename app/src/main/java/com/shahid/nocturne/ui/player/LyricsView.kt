package com.shahid.nocturne.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahid.nocturne.data.model.LyricsData
import com.shahid.nocturne.data.remote.LrcParser
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.MotionTokens
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.aquamorphicGlass
import kotlin.math.abs

/**
 * Full-bleed Apple Music–style word/line-synced lyrics view.
 * Tapping any synced line seeks directly; tapping empty space returns to album art.
 */
@Composable
fun LyricsView(
    lyrics: LyricsData?,
    isLoading: Boolean,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onToggleBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visuals = LocalNocturneVisuals.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleBack,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(color = visuals.accentColor, strokeWidth = 2.dp)
            }

            lyrics == null || !lyrics.hasAny -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = "No lyrics found",
                        style = MaterialTheme.typography.titleLarge,
                        color = NocturneColors.TextSecondary,
                    )
                    Text(
                        text = "Tap anywhere to return to album art",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NocturneColors.TextTertiary,
                    )
                }
            }

            lyrics.hasSynced -> {
                val activeIndex = LrcParser.findActiveLineIndex(lyrics.syncedLines, positionMs)
                val listState = rememberLazyListState()

                LaunchedEffect(activeIndex) {
                    if (activeIndex >= 0) {
                        val scrollTarget = (activeIndex - 2).coerceAtLeast(0)
                        listState.animateScrollToItem(scrollTarget)
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Subtle source badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 10.dp)
                            .aquamorphicGlass(
                                shape = NocturneShapes.Pill,
                                surfaceAlpha = 0.06f,
                                powerSaveMode = visuals.powerSaveMode,
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = buildString {
                                append(lyrics.source)
                                append(if (lyrics.isWordSynced) " · Word Sync" else " · Synced")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = NocturneColors.TextSecondary,
                        )
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 40.dp, bottom = 120.dp, start = 4.dp, end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        itemsIndexed(
                            items = lyrics.syncedLines,
                            key = { idx, line -> "${idx}_${line.timeMs}" },
                        ) { index, line ->
                            val isActive = index == activeIndex
                            val distance = if (activeIndex >= 0) abs(index - activeIndex) else 1
                            val targetAlpha = when {
                                isActive -> 1f
                                distance == 1 -> 0.48f
                                distance == 2 -> 0.30f
                                else -> 0.18f
                            }
                            val alpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = MotionTokens.artLyricsFadeSpec(280),
                                label = "lyricAlpha",
                            )
                            val scale by animateFloatAsState(
                                targetValue = if (isActive) 1.035f else 0.96f,
                                animationSpec = MotionTokens.LyricsScrollSpring,
                                label = "lyricScale",
                            )

                            val textContent = if (isActive && line.words.isNotEmpty()) {
                                val activeWordIdx = LrcParser.findActiveWordIndex(line, positionMs)
                                buildAnnotatedString {
                                    line.words.forEachIndexed { wIdx, word ->
                                        val wordColor = when {
                                            wIdx < activeWordIdx -> NocturneColors.TextPrimary
                                            wIdx == activeWordIdx -> visuals.accentColor
                                            else -> NocturneColors.TextPrimary.copy(alpha = 0.42f)
                                        }
                                        withStyle(SpanStyle(color = wordColor)) {
                                            append(word.text)
                                        }
                                        if (wIdx != line.words.lastIndex) append(" ")
                                    }
                                }
                            } else {
                                buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            color = if (isActive) NocturneColors.TextPrimary else Color.White,
                                        ),
                                    ) {
                                        append(line.text)
                                    }
                                }
                            }

                            Text(
                                text = textContent,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = if (isActive) 24.sp else 21.sp,
                                    lineHeight = if (isActive) 32.sp else 28.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                ),
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        this.alpha = alpha
                                        scaleX = scale
                                        scaleY = scale
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    }
                                    .clip(NocturneShapes.SmallCard)
                                    .clickable { onSeek(line.timeMs) }
                                    .padding(vertical = 4.dp, horizontal = 8.dp),
                            )
                        }
                    }
                }
            }

            else -> {
                val plainLines = remember(lyrics.plainLyrics) {
                    lyrics.plainLyrics.lines().filter { it.isNotBlank() }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 24.dp, horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            text = "${lyrics.source} · Unsynced",
                            style = MaterialTheme.typography.labelSmall,
                            color = NocturneColors.TextTertiary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    itemsIndexed(plainLines) { _, line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                lineHeight = 28.sp,
                                color = NocturneColors.TextPrimary.copy(alpha = 0.85f),
                            ),
                        )
                    }
                }
            }
        }
    }
}
