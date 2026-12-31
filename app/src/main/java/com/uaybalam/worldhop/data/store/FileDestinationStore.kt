package com.uaybalam.worldhop.data.store

import com.uaybalam.worldhop.core.config.DestinationConfig
import com.uaybalam.worldhop.core.destination.Destination
import com.uaybalam.worldhop.core.destination.DestinationCodec
import java.io.File
import java.io.IOException

class FileDestinationStore(filesDir: () -> File) {
    private val dir by lazy { File(filesDir(), DestinationConfig.DESTINATION_DIR) }

    fun load(iata: String, language: String, nowEpochMs: Long): StoreRead<Destination> =
        file(iata, language).read(nowEpochMs, DestinationCodec::decode)

    fun save(destination: Destination) {
        if (!dir.mkdirs() && !dir.isDirectory) throw IOException("mkdirs")
        file(destination.iata, destination.language).write(DestinationCodec.encode(destination))
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun file(iata: String, language: String) = JsonFile(File(dir, DestinationCodec.fileName(iata, language)))
}
