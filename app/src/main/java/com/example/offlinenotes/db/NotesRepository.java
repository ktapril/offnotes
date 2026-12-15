package com.example.offlinenotes.db;

import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;

import com.example.offlinenotes.model.Note;

import java.util.ArrayList;
import java.util.List;

/**
 * Репозиторий заметок поверх SQLite. Полностью офлайн.
 *
 * Все значения передаются только через bind-параметры (?, bindArgs,
 * selectionArgs) — SQL-инъекции исключены. Cursor и SQLiteStatement
 * закрываются try-with-resources после каждой операции.
 *
 * Обработка ошибок записи: SQLException (включая ошибку открытия БД
 * в getWritableDatabase()) преобразуется в сигнальное значение:
 * insert() -> -1, update()/delete() -> 0. IllegalArgumentException
 * от валидации заметки НЕ перехватывается и пробрасывается вызывающему коду.
 *
 * Методы синхронные: вызывать вне main-потока (Executor, Thread и т.п.).
 * Сам SQLiteOpenHelper — singleton на всё приложение, поэтому закрывать
 * его после каждой операции не нужно; закрываются только ресурсы операций.
 */
public class NotesRepository {

    private static final String[] PROJECTION = {
            NotesDbHelper.COLUMN_ID,
            NotesDbHelper.COLUMN_TITLE,
            NotesDbHelper.COLUMN_BODY,
            NotesDbHelper.COLUMN_CREATED_AT,
            NotesDbHelper.COLUMN_UPDATED_AT,
            NotesDbHelper.COLUMN_PINNED
    };

    private static final String SQL_INSERT =
            "INSERT INTO " + NotesDbHelper.TABLE_NOTES + " ("
                    + NotesDbHelper.COLUMN_TITLE + ", "
                    + NotesDbHelper.COLUMN_BODY + ", "
                    + NotesDbHelper.COLUMN_CREATED_AT + ", "
                    + NotesDbHelper.COLUMN_UPDATED_AT + ", "
                    + NotesDbHelper.COLUMN_PINNED
                    + ") VALUES (?, ?, ?, ?, ?)";

    private static final String SQL_UPDATE =
            "UPDATE " + NotesDbHelper.TABLE_NOTES + " SET "
                    + NotesDbHelper.COLUMN_TITLE + " = ?, "
                    + NotesDbHelper.COLUMN_BODY + " = ?, "
                    + NotesDbHelper.COLUMN_UPDATED_AT + " = ? "
                    + "WHERE " + NotesDbHelper.COLUMN_ID + " = ?";

    private static final String SELECTION_BY_ID = NotesDbHelper.COLUMN_ID + " = ?";

    /** Закрепленные заметки сверху, затем сортировка по дате изменения. */
    private static final String ORDER_BY_UPDATED_AT_DESC =
            NotesDbHelper.COLUMN_PINNED + " DESC, "
                    + NotesDbHelper.COLUMN_UPDATED_AT + " DESC, "
                    + NotesDbHelper.COLUMN_ID + " DESC";

    private final NotesDbHelper dbHelper;

    public NotesRepository(Context context) {
        this.dbHelper = NotesDbHelper.getInstance(context);
    }

    /**
     * Вставляет заметку. Проставляет метки времени, после успеха
     * записывает присвоенный id в переданный объект.
     *
     * @return id новой строки; -1 при неудаче вставки или ошибке БД (SQLException).
     * @throws IllegalArgumentException если note == null или заголовок пуст.
     */
    public long insert(Note note) {
        validateNote(note);

        long now = System.currentTimeMillis();
        if (note.getCreatedAt() <= 0L) {
            note.setCreatedAt(now);
        }
        note.setUpdatedAt(now);

        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            try (SQLiteStatement statement = db.compileStatement(SQL_INSERT)) {
                statement.bindString(1, note.getTitle());
                statement.bindString(2, note.getBody());
                statement.bindLong(3, note.getCreatedAt());
                statement.bindLong(4, note.getUpdatedAt());
                statement.bindLong(5, note.isPinned() ? 1 : 0);

                long rowId = statement.executeInsert();
                if (rowId != -1L) {
                    note.setId(rowId);
                }
                return rowId;
            }
        } catch (SQLException e) {
            // Ошибка открытия БД или SQL-операции: по контракту возвращаем -1.
            return -1L;
        }
    }

    /**
     * Обновляет title/body и метку updated_at. created_at не изменяется.
     *
     * @return число обновлённых строк; 0, если id не найден или произошла ошибка БД (SQLException).
     * @throws IllegalArgumentException если note == null, заголовок пуст
     *                                  или заметка ещё не сохранена (id <= 0).
     */
    public int update(Note note) {
        validateNote(note);
        if (note.getId() <= 0L) {
            throw new IllegalArgumentException(
                    "Cannot update a note without a valid id; insert it first.");
        }

        note.setUpdatedAt(System.currentTimeMillis());

        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            try (SQLiteStatement statement = db.compileStatement(SQL_UPDATE)) {
                statement.bindString(1, note.getTitle());
                statement.bindString(2, note.getBody());
                statement.bindLong(3, note.getUpdatedAt());
                statement.bindLong(4, note.getId());

                return statement.executeUpdateDelete();
            }
        } catch (SQLException e) {
            // Ошибка открытия БД или SQL-операции: по контракту возвращаем 0.
            return 0;
        }
    }


    /**
     * Изменяет признак закрепления заметки.
     *
     * @return число обновленных строк; 0 при отсутствии заметки или ошибке БД.
     */
    public int setPinned(long id, boolean pinned) {
        if (id <= 0L) {
            return 0;
        }
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(NotesDbHelper.COLUMN_PINNED, pinned ? 1 : 0);
            return db.update(
                    NotesDbHelper.TABLE_NOTES,
                    values,
                    SELECTION_BY_ID,
                    new String[]{String.valueOf(id)});
        } catch (SQLException e) {
            return 0;
        }
    }
    /**
     * Удаляет заметку по id (параметризованный WHERE).
     *
     * @return число удалённых строк; 0 при некорректном id или ошибке БД (SQLException).
     */
    public int delete(long id) {
        if (id <= 0L) {
            return 0;
        }
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            return db.delete(
                    NotesDbHelper.TABLE_NOTES,
                    SELECTION_BY_ID,
                    new String[]{String.valueOf(id)});
        } catch (SQLException e) {
            // Ошибка открытия БД или SQL-операции: по контракту возвращаем 0.
            return 0;
        }
    }

    /**
     * Возвращает заметку по id или null, если она не найдена.
     */
    public Note getNoteById(long id) {
        if (id <= 0L) {
            return null;
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor cursor = db.query(
                NotesDbHelper.TABLE_NOTES,
                PROJECTION,
                SELECTION_BY_ID,
                new String[]{String.valueOf(id)},
                null,
                null,
                null,
                "1")) {
            if (cursor.moveToFirst()) {
                return mapRow(cursor);
            }
            return null;
        }
    }

    /**
     * Все заметки, отсортированные по updated_at DESC
     * (свежеизменённые сверху). Пустой список, если заметок нет; никогда null.
     */
    public List<Note> getAllNotes() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        List<Note> notes = new ArrayList<>();
        try (Cursor cursor = db.query(
                NotesDbHelper.TABLE_NOTES,
                PROJECTION,
                null,
                null,
                null,
                null,
                ORDER_BY_UPDATED_AT_DESC)) {
            while (cursor.moveToNext()) {
                notes.add(mapRow(cursor));
            }
        }
        return notes;
    }

    /** Маппинг текущей строки Cursor в модель Note. */
    private static Note mapRow(Cursor cursor) {
        long id = cursor.getLong(
                cursor.getColumnIndexOrThrow(NotesDbHelper.COLUMN_ID));
        String title = cursor.getString(
                cursor.getColumnIndexOrThrow(NotesDbHelper.COLUMN_TITLE));
        String body = cursor.getString(
                cursor.getColumnIndexOrThrow(NotesDbHelper.COLUMN_BODY));
        long createdAt = cursor.getLong(
                cursor.getColumnIndexOrThrow(NotesDbHelper.COLUMN_CREATED_AT));
        long updatedAt = cursor.getLong(
                cursor.getColumnIndexOrThrow(NotesDbHelper.COLUMN_UPDATED_AT));
        boolean pinned = cursor.getInt(
                cursor.getColumnIndexOrThrow(NotesDbHelper.COLUMN_PINNED)) == 1;
        return new Note(id, title, body, createdAt, updatedAt, pinned);
    }

    /** Единая защита от null-заметки и null/пустого заголовка перед записью. */
    private static void validateNote(Note note) {
        if (note == null) {
            throw new IllegalArgumentException("Note must not be null.");
        }
        if (!note.hasValidTitle()) {
            throw new IllegalArgumentException("Note title must not be null or empty.");
        }
    }
}