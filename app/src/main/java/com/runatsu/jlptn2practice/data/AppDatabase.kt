package com.runatsu.jlptn2practice.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

// MARK: - 答题记录（与 iOS AnswerRecord 同一字段）

@Entity(tableName = "answers")
data class AnswerEntity(
    @PrimaryKey val questionId: String,
    val selectedIndex: Int,
    val isCorrect: Boolean,
    /** 作答时间，epoch 毫秒。 */
    val answeredAt: Long,
    val setDate: String,
)

// MARK: - 标记（与 iOS MarkRecord 同一字段）

@Entity(
    tableName = "marks",
    indices = [Index(value = ["questionId", "field"])],
)
data class MarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val questionId: String,
    /** "stem" 或 "passage" */
    val field: String,
    /** UTF-16 偏移 */
    val start: Int,
    /** UTF-16 偏移（不含） */
    val end: Int,
    /** "highlight" 或 "underline" */
    val kind: String,
    /** 标记时选中的原文片段（可选），用于题文改动后的重新定位。 */
    val selectedText: String?,
)

@Dao
interface PracticeDao {
    @Query("SELECT * FROM answers")
    fun observeAnswers(): Flow<List<AnswerEntity>>

    @Query("SELECT * FROM answers")
    suspend fun getAnswersOnce(): List<AnswerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnswer(answer: AnswerEntity)

    @Query("SELECT * FROM marks")
    fun observeMarks(): Flow<List<MarkEntity>>

    @Query("SELECT * FROM marks")
    suspend fun getMarksOnce(): List<MarkEntity>

    @Query("DELETE FROM marks WHERE questionId = :questionId AND field = :field")
    suspend fun deleteMarks(questionId: String, field: String)

    @Insert
    suspend fun insertMarks(marks: List<MarkEntity>)
}

@Database(entities = [AnswerEntity::class, MarkEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun practiceDao(): PracticeDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "jlpt-n2-practice.db")
                .build()
    }
}
