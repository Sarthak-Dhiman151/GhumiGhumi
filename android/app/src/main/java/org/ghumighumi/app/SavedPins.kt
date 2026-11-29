package org.ghumighumi.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** User-added coordinates, not verified places. Never sent by this store to a server. */
internal data class SavedPin(val id: String, val name: String, val latitude: Double, val longitude: Double) {
    fun valid(): Boolean = id.isNotBlank() && id.length <= 80 && name.isNotBlank() && name.length <= 120 &&
        latitude.isFinite() && latitude in -90.0..90.0 && longitude.isFinite() && longitude in -180.0..180.0
}

internal class SavedPinsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("saved_map_pins", Context.MODE_PRIVATE)

    /** A corrupted store throws instead of silently overwriting the user's existing pins. */
    fun read(): List<SavedPin> {
        val json = JSONArray(prefs.getString("pins", "[]"))
        require(json.length() <= MAX_PINS)
        val pins = (0 until json.length()).map { index ->
            val item = json.getJSONObject(index)
            SavedPin(item.getString("id"), item.getString("name"), item.getDouble("latitude"), item.getDouble("longitude"))
        }
        require(pins.all(SavedPin::valid) && pins.map { it.id }.distinct().size == pins.size)
        return pins
    }

    fun add(name: String, latitude: Double, longitude: Double): List<SavedPin> {
        val items = read()
        require(items.size < MAX_PINS)
        val pin = SavedPin(UUID.randomUUID().toString(), name.trim(), latitude, longitude)
        require(pin.valid())
        return write(items + pin)
    }

    fun delete(id: String): List<SavedPin> = write(read().filterNot { it.id == id })

    private fun write(items: List<SavedPin>): List<SavedPin> {
        val json = JSONArray()
        items.forEach { pin -> json.put(JSONObject().put("id", pin.id).put("name", pin.name)
            .put("latitude", pin.latitude).put("longitude", pin.longitude)) }
        prefs.edit().putString("pins", json.toString()).apply()
        return items
    }

    companion object { const val MAX_PINS = 100 }
}
