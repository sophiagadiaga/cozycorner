package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.BookEntity
import com.example.data.model.MusicItemEntity
import com.example.data.model.ThoughtNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    suspend fun getAllBooksOnce(): List<BookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: BookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBooks(books: List<BookEntity>)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteBook(id: String)

    @Query("SELECT COUNT(*) FROM books")
    suspend fun countBooks(): Int
}

@Dao
interface MusicDao {
    @Query("SELECT * FROM music_items ORDER BY updatedAt DESC")
    fun observeAllMusic(): Flow<List<MusicItemEntity>>

    @Query("SELECT * FROM music_items ORDER BY updatedAt DESC")
    suspend fun getAllMusicOnce(): List<MusicItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMusic(item: MusicItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMusicList(items: List<MusicItemEntity>)

    @Query("DELETE FROM music_items WHERE id = :id")
    suspend fun deleteMusic(id: String)

    @Query("SELECT COUNT(*) FROM music_items")
    suspend fun countMusic(): Int
}

@Dao
interface ThoughtDao {
    @Query("SELECT * FROM thought_notes ORDER BY createdAt DESC")
    fun observeAllThoughts(): Flow<List<ThoughtNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThought(note: ThoughtNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThoughts(notes: List<ThoughtNoteEntity>)

    @Query("UPDATE thought_notes SET likes = likes + 1 WHERE id = :id")
    suspend fun likeThought(id: String)

    @Query("SELECT COUNT(*) FROM thought_notes")
    suspend fun countThoughts(): Int
}

@Database(
    entities = [BookEntity::class, MusicItemEntity::class, ThoughtNoteEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class CozyDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun musicDao(): MusicDao
    abstract fun thoughtDao(): ThoughtDao

    companion object {
        @Volatile
        private var INSTANCE: CozyDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN spineTextColorArgb INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE books ADD COLUMN hasCustomSpineStyle INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): CozyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CozyDatabase::class.java,
                    "cozy_corner_db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
