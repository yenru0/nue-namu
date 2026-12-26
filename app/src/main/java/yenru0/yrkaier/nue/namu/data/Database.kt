package yenru0.yrkaier.nue.namu.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal class Database(context: Context) : SQLiteOpenHelper(context, "articles.db", null, 5) {
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE revision(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, url TEXT NOT NULL, " +
                "file TEXT NOT NULL, modified TEXT NOT NULL, label TEXT NOT NULL, body TEXT NOT NULL, " +
                "saved_at INTEGER NOT NULL, auto INTEGER NOT NULL DEFAULT 0, UNIQUE(title, modified))",
        )
        db.execSQL(
            "CREATE TABLE revision_resource(revision_id INTEGER NOT NULL REFERENCES revision(id) ON DELETE CASCADE, " +
                "name TEXT NOT NULL, PRIMARY KEY(revision_id, name))",
        )
        db.execSQL("CREATE INDEX resource_name ON revision_resource(name)")
        db.execSQL(
            "CREATE TABLE summary(title TEXT NOT NULL, modified TEXT NOT NULL, text TEXT NOT NULL, model TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, PRIMARY KEY(title, modified))",
        )
        db.execSQL("CREATE TABLE history(title TEXT PRIMARY KEY, url TEXT NOT NULL, visited_at INTEGER NOT NULL, count INTEGER NOT NULL DEFAULT 1)")
        createSource(db)
        createLink(db)
    }

    // 문서마다 자기 자신을 가리키는 행을 하나 넣어, 링크가 없는 문서와 아직 뽑지 않은 문서를 구분한다.
    private fun createLink(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE link(title TEXT NOT NULL, target TEXT NOT NULL, PRIMARY KEY(title, target))")
        db.execSQL("CREATE TABLE alias(name TEXT PRIMARY KEY, title TEXT NOT NULL)")
    }

    private fun createSource(db: SQLiteDatabase) = db.execSQL(
        "CREATE TABLE source(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, file TEXT NOT NULL, " +
            "hash TEXT NOT NULL, label TEXT NOT NULL, saved_at INTEGER NOT NULL, UNIQUE(title, hash))",
    )

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old >= 2) {
            if (old == 2) createSource(db)
            if (old <= 3) {
                db.execSQL("ALTER TABLE revision ADD COLUMN auto INTEGER NOT NULL DEFAULT 0")
                createLink(db)
            }
            db.execSQL("ALTER TABLE history ADD COLUMN count INTEGER NOT NULL DEFAULT 1")
            return
        }
        db.execSQL("ALTER TABLE summary RENAME TO summary_v1")
        onCreate(db)
        db.execSQL(
            "INSERT INTO revision(title, url, file, modified, label, body, saved_at) " +
                "SELECT title, url, file, '', '', body, saved_at FROM article",
        )
        db.execSQL("INSERT INTO summary SELECT title, '', text, model, created_at FROM summary_v1")
        db.execSQL("DROP TABLE article")
        db.execSQL("DROP TABLE summary_v1")
    }
}
