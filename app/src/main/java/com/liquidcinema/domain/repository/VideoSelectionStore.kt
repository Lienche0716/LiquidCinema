package com.liquidcinema.domain.repository

import com.liquidcinema.domain.model.Video
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight in-memory handoff cache storing selected aggregated [Video] objects (with their
 * merged multi-source references and routes) across Navigation-Compose route transitions.
 */
@Singleton
class VideoSelectionStore @Inject constructor() {

    private val store = ConcurrentHashMap<String, Video>()

    fun put(videoKey: String, video: Video) {
        if (store.size > 120) {
            store.clear()
        }
        store[videoKey] = video
    }

    fun get(videoKey: String): Video? = store[videoKey]
}
