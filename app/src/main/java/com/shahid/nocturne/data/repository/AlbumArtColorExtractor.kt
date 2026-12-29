package com.shahid.nocturne.data.repository

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.shahid.nocturne.theme.NocturneColors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedPalette(
    val ambient: Color,
    val accent: Color,
)

@Singleton
class AlbumArtColorExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val imageLoader: ImageLoader,
) {
    private val cache = ConcurrentHashMap<String, ExtractedPalette>()

    suspend fun extractColors(artworkUrl: String?): ExtractedPalette {
        if (artworkUrl.isNullOrBlank()) {
            return ExtractedPalette(
                ambient = NocturneColors.DefaultAmbient,
                accent = NocturneColors.DefaultAccent,
            )
        }
        cache[artworkUrl]?.let { return it }

        return withContext(Dispatchers.IO) {
            val result = runCatching {
                val request = ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .size(128)
                    .allowHardware(false)
                    .build()
                val imageResult = imageLoader.execute(request) as? SuccessResult
                    ?: return@runCatching null
                val bitmap = imageResult.image.toBitmap()
                withContext(Dispatchers.Default) {
                    val palette = Palette.from(bitmap).maximumColorCount(12).generate()
                    val dominantArgb = palette.vibrantSwatch?.rgb
                        ?: palette.darkVibrantSwatch?.rgb
                        ?: palette.mutedSwatch?.rgb
                        ?: palette.dominantSwatch?.rgb
                        ?: return@withContext null
                    val raw = Color(dominantArgb)
                    ExtractedPalette(ambient = raw, accent = raw)
                }
            }.getOrNull()

            val finalPalette = result ?: ExtractedPalette(
                ambient = NocturneColors.DefaultAmbient,
                accent = NocturneColors.DefaultAccent,
            )
            cache[artworkUrl] = finalPalette
            finalPalette
        }
    }
}
