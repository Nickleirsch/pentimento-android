package com.nickleirsch.pentimento.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import org.json.JSONArray
import java.util.UUID

/**
 * The working draft. [text] is always the newest state of the poem; versions are the
 * trail behind it, never the source of truth for what the poet is currently looking at.
 */
@Entity(tableName = "poems")
data class Poem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val text: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * A snapshot. Most are taken silently as the poet types ([name] == null); a few are
 * save-points they deliberately marked ("the one I read at the open mic").
 */
@Entity(
    tableName = "versions",
    indices = [Index("poemId"), Index("poemId", "createdAt")],
)
data class Version(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val poemId: String,
    val title: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Non-null makes this a named save-point, pinned in the timeline and never coalesced. */
    val name: String? = null,
    /** Why the poet changed something: the draft journal, kept next to the draft. */
    val note: String? = null,
) {
    val isSavePoint: Boolean get() = name != null
}

/** A line that was deleted. It goes here instead of nowhere. */
@Entity(tableName = "cut_lines", indices = [Index("poemId")])
data class CutLine(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val poemId: String,
    val text: String,
    val cutAt: Long = System.currentTimeMillis(),
    /** The version the line was last alive in, so we can point back at it. */
    val fromVersionId: String? = null,
)

/**
 * Two or three candidate readings of the same fragment ("hollow shell" / "husk of me"),
 * held side by side until the ear decides. [lineIndex] is a hint, re-anchored on load;
 * -1 means the line it belonged to has since been rewritten past recognition.
 */
@Entity(tableName = "alternates", indices = [Index("poemId")])
data class Alternate(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val poemId: String,
    val lineIndex: Int,
    val options: List<String>,
    val activeIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val active: String get() = options.getOrElse(activeIndex) { options.firstOrNull().orEmpty() }
    val isOrphaned: Boolean get() = lineIndex < 0
}

class Converters {
    @TypeConverter
    fun stringListToJson(value: List<String>): String {
        val array = JSONArray()
        value.forEach { array.put(it) }
        return array.toString()
    }

    @TypeConverter
    fun jsonToStringList(value: String): List<String> {
        val array = JSONArray(value)
        return List(array.length()) { array.getString(it) }
    }
}
