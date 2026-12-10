package com.canopyio.support

import com.canopyio.PageInfo
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The API's answer for one record: `{ "data": … }`. */
internal class DataEnvelope<T>(val data: T) {
    companion object {
        /** Reads `{ "data": … }`, the record read by `read`. Throws `JSONException`. */
        fun <T> fromJson(json: JSONObject, read: (JSONObject) -> T): DataEnvelope<T> {
            val data = json.opt("data") as? JSONObject ?: throw JSONException("data is missing")

            return DataEnvelope(read(data))
        }
    }
}

/** The API's answer for an unpaginated list: `{ "items": [ … ] }`. */
internal class ItemsEnvelope<T>(val items: List<T>) {
    companion object {
        /** Reads `{ "items": [ … ] }`, each item an object read by `read`. */
        fun <T> fromJson(json: JSONObject, read: (JSONObject) -> T): ItemsEnvelope<T> =
            ItemsEnvelope(objects(json, read))

        /** Reads `{ "items": [ … ] }` whose items are strings. */
        fun strings(json: JSONObject): ItemsEnvelope<String> =
            ItemsEnvelope(
                array(json).let { array ->
                    List(array.length()) {
                        array.get(it) as? String ?: throw JSONException("items[] is not a string")
                    }
                }
            )
    }
}

/** The API's answer for one page of a list: `{ "items": [ … ], "pagination": { … } }`. */
internal class PageEnvelope<T>(val items: List<T>, val pagination: PageInfo) {
    companion object {
        /** Reads one page, each item an object read by `read`. */
        fun <T> fromJson(json: JSONObject, read: (JSONObject) -> T): PageEnvelope<T> {
            val pagination =
                json.opt("pagination") as? JSONObject
                    ?: throw JSONException("pagination is missing")

            return PageEnvelope(objects(json, read), PageInfo.fromJson(pagination))
        }
    }
}

private fun array(json: JSONObject): JSONArray =
    json.opt("items") as? JSONArray ?: throw JSONException("items is not a list")

private fun <T> objects(json: JSONObject, read: (JSONObject) -> T): List<T> {
    val array = array(json)

    return List(array.length()) {
        read(array.get(it) as? JSONObject ?: throw JSONException("items[] is not an object"))
    }
}
