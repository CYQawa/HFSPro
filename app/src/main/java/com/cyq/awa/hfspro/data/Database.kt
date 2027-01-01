package com.cyq.awa.hfspro.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.lang.reflect.Type

/** 数据库名、版本、表结构与列名均与原项目一致，已有用户的本地 token 和记录可直接沿用。 */
class DatabaseHelper(context: Context) : SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(CREATE_TABLE_USER)
        db.execSQL(CREATE_TABLE_EXAM)
        db.execSQL(CREATE_TABLE_RANK)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL(CREATE_TABLE_EXAM)
        if (oldVersion < 3) db.execSQL(CREATE_TABLE_RANK)
    }

    companion object {
        const val DATABASE_NAME = "HFSPro.db"
        const val DATABASE_VERSION = 3

        const val TABLE_USER = "user"
        const val COLUMN_TOKEN = "token"

        const val TABLE_EXAM = "exam"
        const val COLUMN_EXAM_ID = "examId"
        const val COLUMN_EXAM_NAME = "name"
        const val COLUMN_EXAM_TIME = "time"

        const val TABLE_RANK = "last_exam_rank"
        const val COLUMN_RANK_EXAM_ID = "examId"
        const val COLUMN_RANK_NAME = "examName"
        const val COLUMN_RANK_TIME = "examTime"
        const val COLUMN_RANK_SCORE = "score"
        const val COLUMN_RANK_MANFEN = "manfen"
        const val COLUMN_RANK_CLASS_RANK = "classRank"
        const val COLUMN_RANK_CLASS_NUM = "classStuNum"
        const val COLUMN_RANK_GRADE_RANK = "gradeRank"
        const val COLUMN_RANK_GRADE_NUM = "gradeStuNum"
        const val COLUMN_RANK_CLASS_RATIO = "classDefeatRatio"
        const val COLUMN_RANK_GRADE_RATIO = "gradeDefeatRatio"
        const val COLUMN_RANK_SCORE_RAISE = "scoreRaise"
        const val COLUMN_RANK_RANK_RAISE = "rankRaise"
        const val COLUMN_RANK_SIMPLE_LOST = "simpleLost"
        const val COLUMN_RANK_MIDDLE_LOST = "middleLost"
        const val COLUMN_RANK_HARD_LOST = "hardLost"
        const val COLUMN_RANK_WORST = "worstSubject"
        const val COLUMN_RANK_PAPERS = "papersJson"
        const val COLUMN_RANK_SAVED_AT = "savedAt"

        private const val CREATE_TABLE_USER =
            "CREATE TABLE user (token TEXT PRIMARY KEY);"

        private const val CREATE_TABLE_EXAM =
            "CREATE TABLE exam (examId INTEGER PRIMARY KEY, name TEXT, time INTEGER);"

        private const val CREATE_TABLE_RANK =
            "CREATE TABLE IF NOT EXISTS last_exam_rank (" +
                "examId INTEGER PRIMARY KEY, " +
                "examName TEXT, " +
                "examTime INTEGER, " +
                "score REAL, " +
                "manfen REAL, " +
                "classRank INTEGER, " +
                "classStuNum INTEGER, " +
                "gradeRank INTEGER, " +
                "gradeStuNum INTEGER, " +
                "classDefeatRatio REAL, " +
                "gradeDefeatRatio REAL, " +
                "scoreRaise REAL, " +
                "rankRaise INTEGER, " +
                "simpleLost REAL, " +
                "middleLost REAL, " +
                "hardLost REAL, " +
                "worstSubject TEXT, " +
                "papersJson TEXT, " +
                "savedAt INTEGER);"
    }
}

/** 本地 SQLite 数据访问。方法为阻塞调用，界面层放在 IO 调度器执行。 */
object DatabaseManager {
    private var helper: DatabaseHelper? = null
    private val paperListType: Type = object : TypeToken<List<PaperOverview>>() {}.type

    fun init(context: Context) {
        if (helper == null) {
            synchronized(this) {
                if (helper == null) helper = DatabaseHelper(context.applicationContext)
            }
        }
    }

    private fun db(): DatabaseHelper = helper ?: error("DatabaseManager 尚未初始化")

    // ---------- Token ----------
    @Synchronized
    fun saveToken(token: String) {
        val database = db().writableDatabase
        database.delete(DatabaseHelper.TABLE_USER, null, null)
        val values = ContentValues().apply { put(DatabaseHelper.COLUMN_TOKEN, token) }
        database.insert(DatabaseHelper.TABLE_USER, null, values)
    }

    @Synchronized
    fun getToken(): String? {
        val database = db().readableDatabase
        database.query(
            DatabaseHelper.TABLE_USER,
            arrayOf(DatabaseHelper.COLUMN_TOKEN),
            null, null, null, null, null,
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    @Synchronized
    fun hasToken(): Boolean = !getToken().isNullOrEmpty()

    @Synchronized
    fun clearToken() {
        db().writableDatabase.delete(DatabaseHelper.TABLE_USER, null, null)
    }

    // ---------- 考试 ----------
    @Synchronized
    fun getAllExamIds(): List<Long> {
        val ids = ArrayList<Long>()
        db().readableDatabase.query(
            DatabaseHelper.TABLE_EXAM,
            arrayOf(DatabaseHelper.COLUMN_EXAM_ID),
            null, null, null, null, null,
        ).use { cursor ->
            while (cursor.moveToNext()) ids.add(cursor.getLong(0))
        }
        return ids
    }

    @Synchronized
    fun getAllExams(): List<ExamItem> {
        val exams = ArrayList<ExamItem>()
        db().readableDatabase.query(
            DatabaseHelper.TABLE_EXAM,
            arrayOf(
                DatabaseHelper.COLUMN_EXAM_ID,
                DatabaseHelper.COLUMN_EXAM_NAME,
                DatabaseHelper.COLUMN_EXAM_TIME,
            ),
            null, null, null, null, null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                exams.add(
                    ExamItem(
                        examId = cursor.getLong(0),
                        name = cursor.getString(1),
                        time = cursor.getLong(2),
                        isNetwork = false,
                    ),
                )
            }
        }
        return exams
    }

    @Synchronized
    fun insertOrUpdateExam(exam: ExamItem) {
        val values = ContentValues().apply {
            put(DatabaseHelper.COLUMN_EXAM_ID, exam.examId)
            put(DatabaseHelper.COLUMN_EXAM_NAME, exam.name)
            put(DatabaseHelper.COLUMN_EXAM_TIME, exam.time)
        }
        db().writableDatabase.replace(DatabaseHelper.TABLE_EXAM, null, values)
    }

    @Synchronized
    fun insertOrUpdateExams(exams: List<ExamItem>) {
        if (exams.isEmpty()) return
        val database = db().writableDatabase
        database.beginTransaction()
        try {
            for (exam in exams) {
                val values = ContentValues().apply {
                    put(DatabaseHelper.COLUMN_EXAM_ID, exam.examId)
                    put(DatabaseHelper.COLUMN_EXAM_NAME, exam.name)
                    put(DatabaseHelper.COLUMN_EXAM_TIME, exam.time)
                }
                database.replace(DatabaseHelper.TABLE_EXAM, null, values)
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    @Synchronized
    fun deleteExamById(examId: Long) {
        db().writableDatabase.delete(
            DatabaseHelper.TABLE_EXAM,
            DatabaseHelper.COLUMN_EXAM_ID + " = ?",
            arrayOf(examId.toString()),
        )
    }

    @Synchronized
    fun clearAllExams() {
        db().writableDatabase.delete(DatabaseHelper.TABLE_EXAM, null, null)
    }

    // ---------- 排名快照 ----------
    @Synchronized
    fun saveRankSnapshot(snapshot: RankSnapshot) {
        val values = ContentValues().apply {
            put(DatabaseHelper.COLUMN_RANK_EXAM_ID, snapshot.examId)
            put(DatabaseHelper.COLUMN_RANK_NAME, snapshot.examName)
            put(DatabaseHelper.COLUMN_RANK_TIME, snapshot.examTime)
            put(DatabaseHelper.COLUMN_RANK_SCORE, snapshot.score)
            put(DatabaseHelper.COLUMN_RANK_MANFEN, snapshot.manfen)
            put(DatabaseHelper.COLUMN_RANK_CLASS_RANK, snapshot.classRank)
            put(DatabaseHelper.COLUMN_RANK_CLASS_NUM, snapshot.classStuNum)
            put(DatabaseHelper.COLUMN_RANK_GRADE_RANK, snapshot.gradeRank)
            put(DatabaseHelper.COLUMN_RANK_GRADE_NUM, snapshot.gradeStuNum)
            put(DatabaseHelper.COLUMN_RANK_CLASS_RATIO, snapshot.classDefeatRatio)
            put(DatabaseHelper.COLUMN_RANK_GRADE_RATIO, snapshot.gradeDefeatRatio)
            put(DatabaseHelper.COLUMN_RANK_SCORE_RAISE, snapshot.scoreRaise)
            put(DatabaseHelper.COLUMN_RANK_RANK_RAISE, snapshot.rankRaise)
            put(DatabaseHelper.COLUMN_RANK_SIMPLE_LOST, snapshot.simpleLost)
            put(DatabaseHelper.COLUMN_RANK_MIDDLE_LOST, snapshot.middleLost)
            put(DatabaseHelper.COLUMN_RANK_HARD_LOST, snapshot.hardLost)
            put(DatabaseHelper.COLUMN_RANK_WORST, snapshot.worstSubject)
            put(
                DatabaseHelper.COLUMN_RANK_PAPERS,
                if (snapshot.papers.isEmpty()) null else Gson().toJson(snapshot.papers),
            )
            put(DatabaseHelper.COLUMN_RANK_SAVED_AT, snapshot.savedAt)
        }
        db().writableDatabase.replace(DatabaseHelper.TABLE_RANK, null, values)
    }

    @Synchronized
    fun getAllRankSnapshots(): List<RankSnapshot> {
        val result = ArrayList<RankSnapshot>()
        db().readableDatabase.query(
            DatabaseHelper.TABLE_RANK,
            null, null, null, null, null,
            DatabaseHelper.COLUMN_RANK_TIME + " DESC, " + DatabaseHelper.COLUMN_RANK_SAVED_AT + " DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(readSnapshot(cursor))
        }
        return result
    }

    @Synchronized
    fun getRankSnapshot(examId: Long): RankSnapshot? {
        db().readableDatabase.query(
            DatabaseHelper.TABLE_RANK,
            null,
            DatabaseHelper.COLUMN_RANK_EXAM_ID + " = ?",
            arrayOf(examId.toString()),
            null, null, null,
        ).use { cursor ->
            return if (cursor.moveToFirst()) readSnapshot(cursor) else null
        }
    }

    @Synchronized
    fun deleteRankSnapshot(examId: Long) {
        db().writableDatabase.delete(
            DatabaseHelper.TABLE_RANK,
            DatabaseHelper.COLUMN_RANK_EXAM_ID + " = ?",
            arrayOf(examId.toString()),
        )
    }

    @Synchronized
    fun clearRankSnapshots() {
        db().writableDatabase.delete(DatabaseHelper.TABLE_RANK, null, null)
    }

    private fun readSnapshot(cursor: android.database.Cursor): RankSnapshot {
        fun int(column: String) = cursor.getInt(cursor.getColumnIndexOrThrow(column))
        fun long(column: String) = cursor.getLong(cursor.getColumnIndexOrThrow(column))
        fun double(column: String) = cursor.getDouble(cursor.getColumnIndexOrThrow(column))
        fun string(column: String) = cursor.getString(cursor.getColumnIndexOrThrow(column))

        return RankSnapshot(
            examId = long(DatabaseHelper.COLUMN_RANK_EXAM_ID),
            examName = string(DatabaseHelper.COLUMN_RANK_NAME),
            examTime = long(DatabaseHelper.COLUMN_RANK_TIME),
            score = double(DatabaseHelper.COLUMN_RANK_SCORE),
            manfen = double(DatabaseHelper.COLUMN_RANK_MANFEN),
            classRank = int(DatabaseHelper.COLUMN_RANK_CLASS_RANK),
            classStuNum = int(DatabaseHelper.COLUMN_RANK_CLASS_NUM),
            gradeRank = int(DatabaseHelper.COLUMN_RANK_GRADE_RANK),
            gradeStuNum = int(DatabaseHelper.COLUMN_RANK_GRADE_NUM),
            classDefeatRatio = double(DatabaseHelper.COLUMN_RANK_CLASS_RATIO),
            gradeDefeatRatio = double(DatabaseHelper.COLUMN_RANK_GRADE_RATIO),
            scoreRaise = double(DatabaseHelper.COLUMN_RANK_SCORE_RAISE),
            rankRaise = int(DatabaseHelper.COLUMN_RANK_RANK_RAISE),
            simpleLost = double(DatabaseHelper.COLUMN_RANK_SIMPLE_LOST),
            middleLost = double(DatabaseHelper.COLUMN_RANK_MIDDLE_LOST),
            hardLost = double(DatabaseHelper.COLUMN_RANK_HARD_LOST),
            worstSubject = string(DatabaseHelper.COLUMN_RANK_WORST),
            papers = parsePapers(string(DatabaseHelper.COLUMN_RANK_PAPERS)),
            savedAt = long(DatabaseHelper.COLUMN_RANK_SAVED_AT),
        )
    }

    private fun parsePapers(json: String?): List<PaperOverview> {
        if (json.isNullOrEmpty()) return emptyList()
        return try {
            LenientGson.get().fromJson<List<PaperOverview>>(json, paperListType) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
