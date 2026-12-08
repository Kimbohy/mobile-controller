package io.github.kimbohy.tirety.data

import io.github.kimbohy.tirety.model.LEGACY_PROFILE_ID
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

object SettingsMigration {

    /** Transforme un settings.json ancien en version courante, avant décodage. */
    fun migrate(root: JsonObject): JsonObject {
        val version = root["version"]?.jsonPrimitive?.intOrNull ?: 1
        if (version >= Settings.CURRENT_VERSION) return root

        val migrated = root.toMutableMap()
        if (version < 2) migrated["mappingProfileId"] = JsonPrimitive(LEGACY_PROFILE_ID)
        // Older builds wrote their defaults to disk. A nondefault duration records a custom setting.
        val duration = root["transitionMillis"]?.jsonPrimitive?.intOrNull ?: Settings.DEFAULT_TRANSITION_MS
        if (duration == Settings.DEFAULT_TRANSITION_MS && root["smoothTransition"] == JsonPrimitive(false)) {
            migrated["smoothTransition"] = JsonPrimitive(true)
        }
        migrated["version"] = JsonPrimitive(Settings.CURRENT_VERSION)
        return JsonObject(migrated)
    }
}
