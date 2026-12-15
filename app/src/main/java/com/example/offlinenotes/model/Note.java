package com.example.offlinenotes.model;

/**
 * Модель заметки приложения OfflineNotes.
 *
 * Хранится в SQLite (таблица notes). Метки времени — epoch millis (UTC),
 * как их возвращает System.currentTimeMillis().
 *
 * Защита от null встроена в модель: title и body никогда не равны null,
 * title дополнительно обрезается по краям (trim). Пустой заголовок модель
 * допускает как состояние редактирования, но слой репозитория отклоняет
 * такие заметки при сохранении (см. NotesRepository.validateNote()).
 */
public class Note {

    /** Признак ещё не сохранённой заметки: SQLite выдаёт id начиная с 1. */
    public static final long NO_ID = 0L;

    private long id;
    private String title;
    private String body;
    private long createdAt;
    private long updatedAt;
    private boolean pinned;

    /** Пустая заметка (например, для черновика в UI). */
    public Note() {
        this(NO_ID, "", "", 0L, 0L);
    }

    /** Новая заметка: id ещё не присвоен, обе метки времени — текущий момент. */
    public Note(String title, String body) {
        this(NO_ID, title, body, 0L, 0L);
        long now = System.currentTimeMillis();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Полный конструктор: используется при чтении строки из БД. */
    public Note(long id, String title, String body, long createdAt, long updatedAt) {
        this(id, title, body, createdAt, updatedAt, false);
    }

    /** Полный конструктор с признаком закрепления. */
    public Note(long id, String title, String body, long createdAt, long updatedAt, boolean pinned) {
        this.id = id;
        setTitle(title);
        setBody(body);
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.pinned = pinned;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    /** null нормализуется в пустую строку, пробелы по краям убираются. */
    public void setTitle(String title) {
        this.title = (title == null) ? "" : title.trim();
    }

    public String getBody() {
        return body;
    }

    /** null нормализуется в пустую строку; содержимое не трогается (форматирование важно). */
    public void setBody(String body) {
        this.body = (body == null) ? "" : body;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    /** true, если заметка ещё не сохранена в БД. */
    public boolean isNew() {
        return id == NO_ID;
    }

    /**
     * true, если заголовок непустой. После нормализации в сеттере
     * проверка на isEmpty() достаточна: null и "   " уже превращены в "".
     * Используется репозиторием перед INSERT/UPDATE.
     */
    public boolean hasValidTitle() {
        return !title.isEmpty();
    }

    @Override
    public String toString() {
        return "Note{id=" + id
                + ", title='" + title + '\''
                + ", createdAt=" + createdAt
                + ", updatedAt=" + updatedAt
                + '}';
    }
}