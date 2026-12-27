package com.shailesh.aryaai.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.provider.MediaStore
import android.view.KeyEvent
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LocalSong(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri
)

class MediaControlAdapter(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun openYouTubeSearch(query: String): AryaResult<String> = runCatching {
        val intent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(web)
        }
        AryaResult.Success("YouTube search opened for '$query'.")
    }.getOrElse { AryaResult.Failure(AryaError.Execution("YouTube launch failed: ${it.message}", it)) }

    fun togglePlayPause(): AryaResult<String> = sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play/Pause toggled.")
    fun nextTrack(): AryaResult<String> = sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Skipped to next track.")
    fun previousTrack(): AryaResult<String> = sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Returned to previous track.")

    private fun sendMediaKey(keyCode: Int, successMsg: String): AryaResult<String> = runCatching {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        AryaResult.Success(successMsg)
    }.getOrElse { AryaResult.Failure(AryaError.Execution("Media key failed: ${it.message}", it)) }
}

class LocalMusicRepository(private val context: Context) {
    private val _favorites = MutableStateFlow<Set<Long>>(emptySet())
    val favorites: StateFlow<Set<Long>> = _favorites.asStateFlow()

    private val _recentlyPlayed = MutableStateFlow<List<LocalSong>>(emptyList())
    val recentlyPlayed: StateFlow<List<LocalSong>> = _recentlyPlayed.asStateFlow()

    private val _queue = MutableStateFlow<List<LocalSong>>(emptyList())
    val queue: StateFlow<List<LocalSong>> = _queue.asStateFlow()

    fun querySongs(query: String = "", limit: Int = 100): List<LocalSong> {
        val list = mutableListOf<LocalSong>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        )
        val selection = if (query.isNotBlank()) {
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND (${MediaStore.Audio.Media.TITLE} LIKE ? OR ${MediaStore.Audio.Media.ARTIST} LIKE ? OR ${MediaStore.Audio.Media.ALBUM} LIKE ?)"
        } else "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val args = if (query.isNotBlank()) arrayOf("%$query%", "%$query%", "%$query%") else null

        runCatching {
            context.contentResolver.query(uri, projection, selection, args, "${MediaStore.Audio.Media.TITLE} ASC")?.use { c ->
                while (c.moveToNext() && list.size < limit) {
                    val id = c.getLong(0)
                    list.add(
                        LocalSong(
                            id = id,
                            title = c.getString(1).orEmpty(),
                            artist = c.getString(2).orEmpty(),
                            album = c.getString(3).orEmpty(),
                            durationMs = c.getLong(4),
                            contentUri = Uri.withAppendedPath(uri, id.toString())
                        )
                    )
                }
            }
        }
        return list
    }

    fun toggleFavorite(songId: Long) {
        _favorites.value = if (songId in _favorites.value) _favorites.value - songId else _favorites.value + songId
    }

    fun addToQueue(song: LocalSong) {
        _queue.value = _queue.value + song
    }

    fun markPlayed(song: LocalSong) {
        _recentlyPlayed.value = (listOf(song) + _recentlyPlayed.value.filterNot { it.id == song.id }).take(30)
    }

    fun resizeBitmap(source: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val ratio = minOf(maxWidth.toFloat() / source.width, maxHeight.toFloat() / source.height)
        val w = (source.width * ratio).toInt().coerceAtLeast(1)
        val h = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }
}
