package com.cleangoal.app.data.remote.dto

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

internal fun JsonElement?.asStringOrNull(): String? = when (this) {
    null, is JsonNull -> null
    is JsonPrimitive -> contentOrNull
    else -> null
}

internal fun JsonElement?.asStringOrEmpty(): String = asStringOrNull().orEmpty()

internal fun JsonElement?.asIntOrNull(): Int? = when (this) {
    null, is JsonNull -> null
    is JsonPrimitive -> intOrNull ?: contentOrNull?.trim()?.toIntOrNull()
    else -> null
}

internal fun JsonElement?.asIntOrZero(): Int = asIntOrNull() ?: 0

internal fun JsonElement?.asLongOrNull(): Long? = when (this) {
    null, is JsonNull -> null
    is JsonPrimitive -> longOrNull ?: contentOrNull?.trim()?.toLongOrNull()
    else -> null
}

internal fun JsonElement?.asLongOrZero(): Long = asLongOrNull() ?: 0L

internal fun JsonElement?.asBooleanOrFalse(): Boolean = when (this) {
    null, is JsonNull -> false
    is JsonPrimitive -> booleanOrNull
        ?: (intOrNull?.let { it != 0 })
        ?: contentOrNull?.trim()?.let { it.equals("true", ignoreCase = true) || it == "1" }
        ?: false
    is JsonObject -> isNotEmpty()
    is JsonArray -> isNotEmpty()
}

internal fun JsonObject.stringField(key: String): String? = this[key].asStringOrNull()?.takeIf { it.isNotBlank() }

internal fun JsonObject.intField(key: String): Int? = this[key].asIntOrNull()
