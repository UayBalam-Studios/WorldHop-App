package com.uaybalam.worldhop.data.store

import com.uaybalam.worldhop.core.trip.RecentSearch
import com.uaybalam.worldhop.core.trip.RecentsCodec
import java.io.File

class FileRecentsStore(filesDir: () -> File) {
    private val json by lazy { JsonFile(File(filesDir(), NAME)) }

    fun load(nowEpochMs: Long): StoreRead<List<RecentSearch>> = json.read(nowEpochMs, RecentsCodec::decode)

    fun save(items: List<RecentSearch>) = json.write(RecentsCodec.encode(items))

    companion object {
        const val NAME = "recents.json"
    }
}
