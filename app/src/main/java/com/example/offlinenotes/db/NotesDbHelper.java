package com.example.offlinenotes.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * SQLiteOpenHelper для офлайн-хранилища заметок.
 *
 * Версия 2: таблица notes (id, title, body, created_at, updated_at)
 * плюс индекс по updated_at для быстрой сортировки списка.
 *
 * Миграция 1 -> 2 — только аддитивная (ADD COLUMN, backfill, CREATE INDEX),
 * без DROP TABLE и DELETE, поэтому пользовательские данные сохраняются.
 * SQLiteOpenHelper вызывает onCreate/onUpgrade внутри транзакции,
 * так что миграция атомарна: при сбое версия БД не повышается.
 *
 * Singleton на application context — исключает утечки Activity
 * и повторное открытие БД из разных мест приложения.
 */
public final class NotesDbHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "offline_notes.db";
    public static final int DATABASE_VERSION = 3;

    public static final String TABLE_NOTES = "notes";
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_TITLE = "title";
    public static final String COLUMN_BODY = "body";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";
    public static final String COLUMN_PINNED = "pinned";

    public static final String INDEX_NOTES_UPDATED_AT = "idx_notes_updated_at";

    private static final String SQL_CREATE_TABLE_NOTES =
            "CREATE TABLE IF NOT EXISTS " + TABLE_NOTES + " ("
                    + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COLUMN_TITLE + " TEXT NOT NULL, "
                    + COLUMN_BODY + " TEXT NOT NULL DEFAULT '', "
                    + COLUMN_CREATED_AT + " INTEGER NOT NULL, "
                    + COLUMN_UPDATED_AT + " INTEGER NOT NULL, "
                    + COLUMN_PINNED + " INTEGER NOT NULL DEFAULT 0"
                    + ")";

    private static final String SQL_CREATE_INDEX_UPDATED_AT =
            "CREATE INDEX IF NOT EXISTS " + INDEX_NOTES_UPDATED_AT
                    + " ON " + TABLE_NOTES + " (" + COLUMN_UPDATED_AT + " DESC)";

    private static volatile NotesDbHelper instance;

    /** Единый экземпляр на всё приложение (double-checked locking). */
    public static NotesDbHelper getInstance(Context context) {
        NotesDbHelper local = instance;
        if (local == null) {
            synchronized (NotesDbHelper.class) {
                local = instance;
                if (local == null) {
                    local = new NotesDbHelper(context.getApplicationContext());
                    instance = local;
                }
            }
        }
        return local;
    }

    private NotesDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    /** Чистая установка: создаём таблицу и индекс сразу в актуальной схеме. */
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_TABLE_NOTES);
        db.execSQL(SQL_CREATE_INDEX_UPDATED_AT);
    }

    /**
     * Аддитивные миграции без потери данных.
     * Будущие версии добавляются цепочкой: if (oldVersion < 3) { ... } и т.д.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            migrateToVersion2(db);
        }
        if (oldVersion < 3) {
            migrateToVersion3(db);
        }
    }

    /**
     * Миграция 1 -> 2.
     *
     * Схема v1 могла не содержать created_at/updated_at, поэтому наличие
     * колонок проверяется через PRAGMA table_info, а не предполагается.
     * Шаги:
     *  1) гарантируем существование таблицы (IF NOT EXISTS — безопасно);
     *  2) добавляем недостающие колонки времени (NOT NULL DEFAULT 0);
     *  3) backfill: невалидный created_at -> текущий момент,
     *     невалидный updated_at -> created_at (данные не теряются);
     *  4) создаём индекс по updated_at.
     * Если в v1 колонки уже были — шаги 2-3 ничего не меняют,
     * добавляется только индекс.
     */
    private void migrateToVersion2(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_TABLE_NOTES);

        if (!hasColumn(db, TABLE_NOTES, COLUMN_CREATED_AT)) {
            db.execSQL("ALTER TABLE " + TABLE_NOTES
                    + " ADD COLUMN " + COLUMN_CREATED_AT + " INTEGER NOT NULL DEFAULT 0");
        }
        if (!hasColumn(db, TABLE_NOTES, COLUMN_UPDATED_AT)) {
            db.execSQL("ALTER TABLE " + TABLE_NOTES
                    + " ADD COLUMN " + COLUMN_UPDATED_AT + " INTEGER NOT NULL DEFAULT 0");
        }

        long now = System.currentTimeMillis();
        db.execSQL("UPDATE " + TABLE_NOTES
                        + " SET " + COLUMN_CREATED_AT + " = ?"
                        + " WHERE " + COLUMN_CREATED_AT + " IS NULL OR " + COLUMN_CREATED_AT + " <= 0",
                new Object[]{now});
        db.execSQL("UPDATE " + TABLE_NOTES
                + " SET " + COLUMN_UPDATED_AT + " = " + COLUMN_CREATED_AT
                + " WHERE " + COLUMN_UPDATED_AT + " IS NULL OR " + COLUMN_UPDATED_AT + " <= 0");

        db.execSQL(SQL_CREATE_INDEX_UPDATED_AT);
    }

    /**
     * Миграция 2 -> 3: добавление признака закрепления.
     */
    private void migrateToVersion3(SQLiteDatabase db) {
        if (!hasColumn(db, TABLE_NOTES, COLUMN_PINNED)) {
            db.execSQL("ALTER TABLE " + TABLE_NOTES
                    + " ADD COLUMN " + COLUMN_PINNED + " INTEGER NOT NULL DEFAULT 0");
        }
    }
    /** Проверка наличия колонки. Cursor закрывается try-with-resources. */
    private static boolean hasColumn(SQLiteDatabase db, String tableName, String columnName) {
        try (Cursor cursor = db.rawQuery("PRAGMA table_info(" + tableName + ")", null)) {
            int nameIndex = cursor.getColumnIndexOrThrow("name");
            while (cursor.moveToNext()) {
                if (columnName.equalsIgnoreCase(cursor.getString(nameIndex))) {
                    return true;
                }
            }
            return false;
        }
    }
}