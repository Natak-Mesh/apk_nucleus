package org.natak.nucleus.net

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

// Null-safe JSON access, like the web UI's (a && a.b) chains:
//   st["radios"]["mesh"]["on"].bool

operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)

val JsonElement?.str: String?
  get() = (this as? JsonPrimitive)?.contentOrNull

val JsonElement?.bool: Boolean?
  get() = (this as? JsonPrimitive)?.booleanOrNull

val JsonElement?.num: Double?
  get() = (this as? JsonPrimitive)?.doubleOrNull

val JsonElement?.arr: List<JsonElement>
  get() = (this as? JsonArray) ?: emptyList()

val JsonElement?.obj: Map<String, JsonElement>
  get() = (this as? JsonObject) ?: emptyMap()
