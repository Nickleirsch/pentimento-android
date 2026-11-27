package com.nickleirsch.pentimento.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PoemDao {
    @Query("SELECT * FROM poems ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<Poem>>

    @Query("SELECT * FROM poems WHERE id = :id")
    fun observe(id: String): Flow<Poem?>

    @Query("SELECT * FROM poems WHERE id = :id")
    suspend fun get(id: String): Poem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(poem: Poem)

    @Query("UPDATE poems SET title = :title, text = :text, updatedAt = :now WHERE id = :id")
    suspend fun updateDraft(id: String, title: String, text: String, now: Long)

    @Delete
    suspend fun delete(poem: Poem)

    @Query("SELECT * FROM poems WHERE text LIKE '%' || :needle || '%' OR title LIKE '%' || :needle || '%'")
    suspend fun search(needle: String): List<Poem>
}

@Dao
interface VersionDao {
    @Query("SELECT * FROM versions WHERE poemId = :poemId ORDER BY createdAt ASC")
    fun observeForPoem(poemId: String): Flow<List<Version>>

    @Query("SELECT * FROM versions WHERE poemId = :poemId ORDER BY createdAt DESC LIMIT 1")
    suspend fun latest(poemId: String): Version?

    @Query("SELECT * FROM versions WHERE id = :id")
    suspend fun get(id: String): Version?

    @Query("SELECT COUNT(*) FROM versions WHERE poemId = :poemId")
    suspend fun count(poemId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(version: Version)

    @Update
    suspend fun update(version: Version)

    @Query("DELETE FROM versions WHERE poemId = :poemId")
    suspend fun deleteForPoem(poemId: String)
}

@Dao
interface CutLineDao {
    @Query("SELECT * FROM cut_lines WHERE poemId = :poemId ORDER BY cutAt DESC")
    fun observeForPoem(poemId: String): Flow<List<CutLine>>

    @Query("SELECT text FROM cut_lines WHERE poemId = :poemId")
    suspend fun textsFor(poemId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(lines: List<CutLine>)

    @Query("DELETE FROM cut_lines WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM cut_lines WHERE poemId = :poemId")
    suspend fun deleteForPoem(poemId: String)
}

@Dao
interface AlternateDao {
    @Query("SELECT * FROM alternates WHERE poemId = :poemId ORDER BY lineIndex ASC, createdAt ASC")
    fun observeForPoem(poemId: String): Flow<List<Alternate>>

    @Query("SELECT * FROM alternates WHERE poemId = :poemId")
    suspend fun forPoem(poemId: String): List<Alternate>

    @Query("SELECT * FROM alternates WHERE id = :id")
    suspend fun get(id: String): Alternate?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(alternate: Alternate)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(alternates: List<Alternate>)

    @Query("DELETE FROM alternates WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM alternates WHERE poemId = :poemId")
    suspend fun deleteForPoem(poemId: String)
}
