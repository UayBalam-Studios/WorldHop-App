package com.uaybalam.worldhop.data.store

import android.content.Context
import android.content.SharedPreferences
import com.uaybalam.worldhop.core.tour.TourRecord

class PrefsTourStore(private val context: Context) {
    private val prefs: SharedPreferences by lazy { context.getSharedPreferences(PrefsSettingsStore.NAME, Context.MODE_PRIVATE) }

    fun load(): TourRecord? =
        try {
            TourRecord.of(prefs.getString(KEY, null))
        } catch (e: ClassCastException) {
            null
        }

    fun save(record: TourRecord?) {
        val editor = prefs.edit()
        if (record == null) editor.remove(KEY) else editor.putString(KEY, record.code)
        editor.commit()
    }

    private companion object {
        const val KEY = "tour"
    }
}
