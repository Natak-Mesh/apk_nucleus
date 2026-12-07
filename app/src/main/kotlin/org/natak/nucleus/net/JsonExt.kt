package org.natak.nucleus.net

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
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

/** Number as Int (truncated), null if not a number. */
val JsonElement?.int: Int?
  get() = num?.toInt()

/** JS truthiness (web: `if (x)`): null/false/0/""/missing are false. */
val JsonElement?.truthy: Boolean
  get() =
    when (this) {
      null, JsonNull -> false
      is JsonPrimitive ->
        if (isString) content.isNotEmpty() else (booleanOrNull ?: (doubleOrNull?.let { it != 0.0 } ?: true))
      else -> true
    }

/** True when absent or JSON null (web: `x == null`). */
val JsonElement?.isNull: Boolean
  get() = this == null || this is JsonNull

/**
 * Value as the web UI would print it with `${x}`: strings raw, numbers as their
 * JSON literal (4.75, 30), null/missing -> "null"/"undefined" are never shown
 * by the pages (they check first) so map to "".
 */
val JsonElement?.js: String
  get() =
    when (this) {
      null, JsonNull -> ""
      is JsonPrimitive -> if (isString) content else (doubleOrNull?.let { jsNum(it) } ?: content)
      else -> toString()
    }

/** A number printed like JavaScript's String(n): 12.0 -> "12", 4.75 -> "4.75". */
fun jsNum(d: Double): String =
  if (d == Math.floor(d) && !d.isInfinite() && Math.abs(d) < 1e15) d.toLong().toString() else d.toString()

/** Kotlin value -> JSON (for request bodies). */
fun jv(x: Any?): JsonElement =
  when (x) {
    null -> JsonNull
    is JsonElement -> x
    is String -> JsonPrimitive(x)
    is Number -> JsonPrimitive(x)
    is Boolean -> JsonPrimitive(x)
    is Map<*, *> -> JsonObject(x.entries.associate { (k, v) -> k.toString() to jv(v) })
    is Iterable<*> -> JsonArray(x.map { jv(it) })
    else -> JsonPrimitive(x.toString())
  }

/** web: { a: 1, b: "x" } */
fun jobj(vararg pairs: Pair<String, Any?>): JsonObject = JsonObject(pairs.associate { (k, v) -> k to jv(v) })

/** Copy of this object with [key] set (web: obj[key] = v). */
fun JsonElement?.with(key: String, v: Any?): JsonObject =
  JsonObject(((this as? JsonObject) ?: JsonObject(emptyMap())) + (key to jv(v)))

/** Copy of this object with section[key] set, creating the section (web: cfg[s] = cfg[s] || {}; cfg[s][k] = v). */
fun JsonElement?.withIn(section: String, key: String, v: Any?): JsonObject =
  this.with(section, this[section].with(key, v))

/** Copy of this object without [key] (web: delete obj[key]). */
fun JsonElement?.without(key: String): JsonObject =
  JsonObject(((this as? JsonObject) ?: JsonObject(emptyMap())) - key)

/** web: JSON.stringify(x) for messages ("undefined" when missing). */
fun JsonElement?.stringify(): String = this?.toString() ?: "undefined"

/** web: `d.detail || "error"` (a string detail, or the fallback). */
fun JsonElement?.detail(fallback: String = "error"): String {
  val d = this["detail"]
  return if (d.truthy) (if (d is JsonPrimitive) d.content else d.toString()) else fallback
}
