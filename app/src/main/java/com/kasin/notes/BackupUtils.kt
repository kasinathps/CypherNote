package com.kasin.notes

import org.json.JSONArray
import org.json.JSONObject

object BackupUtils {

    private const val KEY_VERSION = "version"
    private const val KEY_NOTES = "notes"
    private const val KEY_TITLE = "title"
    private const val KEY_CONTENT = "content"
    private const val KEY_CREATED_AT = "createdAt"
    private const val KEY_UPDATED_AT = "updatedAt"
    private const val KEY_HAS_PASSWORD = "hasPassword"
    private const val KEY_IV = "iv"
    private const val KEY_SALT = "salt"

    fun toJson(notes: List<Note>): String {
        val root = JSONObject()
        root.put(KEY_VERSION, 1)
        val array = JSONArray()
        for (note in notes) {
            val obj = JSONObject()
            obj.put(KEY_TITLE, note.title)
            obj.put(KEY_CONTENT, note.content)
            obj.put(KEY_CREATED_AT, note.createdAt)
            obj.put(KEY_UPDATED_AT, note.updatedAt)
            obj.put(KEY_HAS_PASSWORD, note.hasPassword)
            if (note.iv != null) {
                obj.put(KEY_IV, note.iv)
            }
            if (note.salt != null) {
                obj.put(KEY_SALT, note.salt)
            }
            array.put(obj)
        }
        root.put(KEY_NOTES, array)
        return root.toString(2)
    }

    fun fromJson(json: String): List<Note> {
        val root = JSONObject(json)
        val array = root.getJSONArray(KEY_NOTES)
        val notes = mutableListOf<Note>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val iv = if (obj.has(KEY_IV) && !obj.isNull(KEY_IV)) obj.getString(KEY_IV) else null
            val salt = if (obj.has(KEY_SALT) && !obj.isNull(KEY_SALT)) obj.getString(KEY_SALT) else null
            notes.add(Note(
                id = 0,
                title = obj.getString(KEY_TITLE),
                content = obj.getString(KEY_CONTENT),
                createdAt = obj.getLong(KEY_CREATED_AT),
                updatedAt = obj.getLong(KEY_UPDATED_AT),
                hasPassword = obj.optBoolean(KEY_HAS_PASSWORD, false),
                iv = iv,
                salt = salt
            ))
        }
        return notes
    }
}