package dev.mtg.assistant.discovery

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal fun nativeAt(action: ActionEvidence?,path: String): JsonElement? {
    if(action==null) return null
    val relative=if(action.path in setOf("script","script.spell","script.unsupported")) path.removePrefix("script.") else path.removePrefix(action.path).removePrefix(".")
    var current: JsonElement=action.native
    if(relative.isEmpty()) return current
    for(part in relative.split('.')) {
        val field=part.substringBefore('[')
        if(field.isNotEmpty()) current=(current as? JsonObject)?.get(field) ?: return null
        Regex("\\[(\\d+)\\]").findAll(part).forEach { m -> current=(current as? JsonArray)?.getOrNull(m.groupValues[1].toInt()) ?: return null }
    }
    return current
}
