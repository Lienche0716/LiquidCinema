package com.liquidcinema.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

data class MediaTrackOption(
    val id: String,
    val label: String,
    val language: String?,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean
)

/**
 * Helper for inspecting and switching multi-audio and embedded/external subtitle tracks in Media3.
 */
object TrackSelectorHelper {

    fun extractTracks(tracks: Tracks, trackType: @C.TrackType Int): List<MediaTrackOption> {
        val result = mutableListOf<MediaTrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type != trackType) return@forEachIndexed
            for (trackIdx in 0 until group.length) {
                if (!group.isTrackSupported(trackIdx)) continue
                val format = group.getTrackFormat(trackIdx)
                val lang = format.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
                val label = format.label?.takeIf { it.isNotBlank() }
                    ?: lang?.uppercase()
                    ?: if (trackType == C.TRACK_TYPE_AUDIO) "音轨 ${result.size + 1}" else "字幕 ${result.size + 1}"
                result += MediaTrackOption(
                    id = "${groupIdx}_$trackIdx",
                    label = label,
                    language = lang,
                    groupIndex = groupIdx,
                    trackIndex = trackIdx,
                    selected = group.isTrackSelected(trackIdx)
                )
            }
        }
        return result
    }

    @OptIn(UnstableApi::class)
    fun selectTrack(player: ExoPlayer, trackType: @C.TrackType Int, option: MediaTrackOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(trackType)
        if (option == null) {
            builder.setTrackTypeDisabled(trackType, true)
        } else {
            builder.setTrackTypeDisabled(trackType, false)
            val group = player.currentTracks.groups.getOrNull(option.groupIndex)
            if (group != null) {
                builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            }
        }
        player.trackSelectionParameters = builder.build()
    }

    /**
     * Builds a Media3 [MediaItem.SubtitleConfiguration] from a local SAF URI or remote subtitle URL.
     */
    fun buildExternalSubtitleConfig(uri: Uri, label: String = "外挂字幕"): MediaItem.SubtitleConfiguration {
        val lower = uri.toString().lowercase()
        val mimeType = when {
            lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            lower.endsWith(".ttml") || lower.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP // .srt default
        }
        return MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mimeType)
            .setLabel(label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
    }
}
