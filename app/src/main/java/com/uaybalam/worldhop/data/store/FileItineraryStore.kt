package com.uaybalam.worldhop.data.store

import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.core.itinerary.Itinerary
import com.uaybalam.worldhop.core.itinerary.ItineraryCodec
import java.io.File
import java.io.IOException

class FileItineraryStore(filesDir: () -> File) {
    private val dir by lazy { File(filesDir(), ItineraryConfig.ITINERARY_DIR) }

    fun load(tripId: String, nowEpochMs: Long): StoreRead<Itinerary> {
        val file = file(tripId) ?: return StoreRead.Absent
        return file.read(nowEpochMs, ItineraryCodec::decode)
    }

    fun save(itinerary: Itinerary) {
        val file = file(itinerary.tripId) ?: throw IOException("unsafe trip id")
        if (!dir.mkdirs() && !dir.isDirectory) throw IOException("mkdirs")
        file.write(ItineraryCodec.encode(itinerary))
    }

    fun delete(tripId: String) {
        ItineraryCodec.fileName(tripId)?.let { File(dir, it).delete() }
    }

    fun prune(keep: Set<String>): Int =
        dir.listFiles().orEmpty().count { file ->
            val id = ItineraryCodec.tripId(file.name)
            id != null && id !in keep && file.delete()
        }

    private fun file(tripId: String): JsonFile? = ItineraryCodec.fileName(tripId)?.let { JsonFile(File(dir, it)) }
}
