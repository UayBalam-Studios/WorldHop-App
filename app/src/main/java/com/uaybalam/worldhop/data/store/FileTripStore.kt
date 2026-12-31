package com.uaybalam.worldhop.data.store

import com.uaybalam.worldhop.core.trip.TripCodec
import com.uaybalam.worldhop.core.trip.TripDraft
import java.io.File

class FileTripStore(filesDir: () -> File) {
    private val json by lazy { JsonFile(File(filesDir(), NAME)) }

    fun load(nowEpochMs: Long): StoreRead<TripDraft> = json.read(nowEpochMs, TripCodec::decode)

    fun save(draft: TripDraft) = json.write(TripCodec.encode(draft))

    companion object {
        const val NAME = "trip.json"
    }
}
