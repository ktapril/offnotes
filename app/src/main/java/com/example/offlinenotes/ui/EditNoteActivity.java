package com.example.offlinenotes.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.database.SQLException;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.example.offlinenotes.R;
import com.example.offlinenotes.db.NotesRepository;
import com.example.offlinenotes.model.Note;

/**
 * Экран создания и редактирования заметки.
 *
 * Режимы:
 *  - без EXTRA_NOTE_ID (или id <= 0) — создание: пустая форма, insert()
 *    при сохранении; кнопка удаления скрыта;
 *  - с EXTRA_NOTE_ID — редактирование: заметка загружается через
 *    NotesRepository.getNoteById(id), update() при сохранении;
 *    доступна кнопка удаления с диалогом подтверждения.
 *
 * Удаление:
 *  - подтверждение «Удалить эту заметку?»; отмена ничего не меняет;
 *  - repository.delete(currentNote.getId()); ровно 1 удалённая строка —
 *    Toast «Заметка удалена» и finish(); иначе Toast об ошибке,
 *    экран остаётся открытым для повтора.
 *
 * Ошибки сохранения/загрузки — как на этапе 3. Валидация выполняется
 * ДО вызова репозитория, поэтому его IllegalArgumentException недостижим.
 * Метки времени и id проставляет репозиторий — экран их не изменяет.
 * Доступ к данным — только через NotesRepository, без SQL в UI.
 */
public class EditNoteActivity extends Activity {

    /** id редактируемой заметки; отсутствует, если создаётся новая. */
    public static final String EXTRA_NOTE_ID = "com.example.offlinenotes.extra.NOTE_ID";

    private NotesRepository repository;
    private EditText titleInput;
    private EditText bodyInput;
    private Button deleteButton;

    /** Загруженная заметка в режиме редактирования; null — режим создания. */
    private Note currentNote;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_note);

        repository = new NotesRepository(this);
        titleInput = findViewById(R.id.input_note_title);
        bodyInput = findViewById(R.id.input_note_body);

        TextView screenTitle = findViewById(R.id.text_edit_title);
        Button saveButton = findViewById(R.id.button_save_note);
        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveNote();
            }
        });

        deleteButton = findViewById(R.id.button_delete_note);
        deleteButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete();
            }
        });

        long noteId = getIntent().getLongExtra(EXTRA_NOTE_ID, -1L);
        if (noteId > 0L) {
            Note note = null;
            try {
                note = repository.getNoteById(noteId);
            } catch (SQLException e) {
                // Чтение, в отличие от методов записи репозитория, может
                // пробросить SQLException при ошибке открытия БД.
                Toast.makeText(this, "Не удалось открыть заметку. Попробуйте ещё раз.",
                        Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            if (note == null) {
                Toast.makeText(this, "Заметка не найдена.", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }

            currentNote = note;
            screenTitle.setText("Редактирование заметки");
            titleInput.setText(note.getTitle());
            bodyInput.setText(note.getBody());
            // Удаление доступно только для существующей заметки.
            deleteButton.setVisibility(View.VISIBLE);
        }
        // Режим создания: кнопка удаления остаётся скрытой (gone в XML).
    }

    /**
     * Проверяет заголовок и сохраняет заметку: insert() для новой,
     * update() для существующей. При успехе — Toast и finish();
     * MainActivity обновит список в onResume().
     */
    private void saveNote() {
        String title = titleInput.getText().toString().trim();
        String body = bodyInput.getText().toString();

        if (title.isEmpty()) {
            titleInput.setError("Введите заголовок заметки");
            titleInput.requestFocus();
            return;
        }
        titleInput.setError(null);

        if (currentNote == null) {
            // Режим создания: метки времени и id проставит репозиторий.
            Note note = new Note(title, body);
            long newId = repository.insert(note);
            if (newId == -1L) {
                Toast.makeText(this, "Не удалось сохранить заметку. Попробуйте ещё раз.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Toast.makeText(this, "Заметка создана", Toast.LENGTH_SHORT).show();
        } else {
            // Режим редактирования: created_at и id не трогаем,
            // updated_at обновит репозиторий.
            currentNote.setTitle(title);
            currentNote.setBody(body);
            int updatedRows = repository.update(currentNote);
            if (updatedRows == 0) {
                Toast.makeText(this, "Не удалось сохранить заметку. Попробуйте ещё раз.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Toast.makeText(this, "Заметка сохранена", Toast.LENGTH_SHORT).show();
        }

        finish();
    }

    /**
     * Диалог подтверждения удаления. Отмена (кнопка «Отмена», назад,
     * касание вне диалога) просто закрывает диалог — данные не меняются.
     */
    private void confirmDelete() {
        if (currentNote == null) {
            return; // защита: удаление доступно только для сохранённой заметки
        }

        new AlertDialog.Builder(this)
                .setTitle("Удаление заметки")
                .setMessage("Удалить эту заметку?")
                .setPositiveButton("Удалить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        deleteCurrentNote();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    /**
     * Удаляет заметку через репозиторий. Ровно одна удалённая строка —
     * успех: Toast и finish(); иначе сообщение об ошибке, экран открыт.
     */
    private void deleteCurrentNote() {
        if (currentNote == null) {
            return;
        }

        int deletedRows = repository.delete(currentNote.getId());
        if (deletedRows == 1) {
            Toast.makeText(this, "Заметка удалена", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            // 0 строк: ошибка БД или запись уже отсутствует.
            Toast.makeText(this, "Не удалось удалить заметку. Попробуйте ещё раз.",
                    Toast.LENGTH_SHORT).show();
        }
    }
}