package com.shahid.nocturne.data.remote

import com.shahid.nocturne.data.model.SponsorSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure Kotlin decision helper for SimpMusic-style SponsorBlock skipping.
 */
object SponsorBlockLogic {
    fun findSkipTarget(
        segments: List<SponsorSegment>,
        positionMs: Long,
        durationMs: Long,
        alreadySkippedUuids: Set<String> = emptySet(),
    ): SponsorSegment? {
        if (segments.isEmpty() || positionMs < 0L) return null
        return segments.firstOrNull { seg ->
            seg.uuid !in alreadySkippedUuids &&
                seg.endMs > seg.startMs + 500L &&
                positionMs >= seg.startMs &&
                positionMs < seg.endMs - 400L &&
                (durationMs <= 0L || seg.startMs < durationMs)
        }
    }

    fun readableCategory(category: String): String = when (category) {
        "music_offtopic" -> "non-music section"
        "intro" -> "intro"
        "outro" -> "outro"
        "selfpromo" -> "self-promo"
        "interaction" -> "reminder"
        "sponsor" -> "sponsor"
        else -> "segment"
    }
}

@Serializable
private data class SponsorBlockDto(
    val UUID: String = "",
    val segment: List<Double> = emptyList(),
    val category: String = "",
)

@Singleton
class SponsorBlockClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    private val categoriesQuery =
        "%5B%22music_offtopic%22,%22intro%22,%22outro%22,%22selfpromo%22,%22interaction%22,%22sponsor%22%5D"

    suspend fun fetchSegments(videoId: String): List<SponsorSegment> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext emptyList()
        runCatching {
            val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId&categories=$categoriesQuery"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Nocturne/1.0.0 (Android)")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val dtos = json.decodeFromString<List<SponsorBlockDto>>(body)
                dtos.mapNotNull { dto ->
                    if (dto.segment.size < 2) return@mapNotNull null
                    val startMs = (dto.segment[0] * 1000.0).toLong().coerceAtLeast(0L)
                    val endMs = (dto.segment[1] * 1000.0).toLong()
                    if (endMs <= startMs) return@mapNotNull null
                    SponsorSegment(
                        uuid = dto.UUID.ifBlank { "${dto.category}_$startMs" },
                        startMs = startMs,
                        endMs = endMs,
                        category = dto.category,
                    )
                }.sortedBy { it.startMs }
            }
        }.getOrDefault(emptyList())
    }
}
