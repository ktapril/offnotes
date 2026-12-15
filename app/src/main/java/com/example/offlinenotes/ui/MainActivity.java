package com.example.offlinenotes.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.offlinenotes.R;
import com.example.offlinenotes.db.NotesRepository;
import com.example.offlinenotes.model.Note;

import java.util.List;

/**
 * Главный экран OfflineNotes: список заметок в RecyclerView.
 *
 * Доступ к данным — только через NotesRepository; прямого обращения
 * к SQLite из Activity нет. Сортировка (pinned DESC, updated_at DESC, id DESC)
 * уже реализована в NotesRepository#getAllNotes и здесь не дублируется.
 *
 * Короткое нажатие на заметку открывает редактирование,
 * долгое нажатие — нативное контекстное меню действий.
 * Список перечитывается в onResume(), поэтому изменения, сделанные
 * на экране редактирования, видны сразу после возврата сюда.
 */
public class MainActivity extends Activity {

    private NotesRepository repository;
    private NoteAdapter adapter;
    private TextView emptyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        repository = new NotesRepository(this);
        emptyView = findViewById(R.id.text_empty);

        adapter = new NoteAdapter(
                new NoteAdapter.OnNoteClickListener() {
                    @Override
                    public void onNoteClick(Note note) {
                        openEditNote(note);
                    }
                },
                new NoteAdapter.OnNoteLongClickListener() {
                    @Override
                    public void onNoteLongClick(Note note) {
                        showNoteContextMenu(note);
                    }
                });

        RecyclerView recyclerView = findViewById(R.id.recycler_notes);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.addItemDecoration(
                new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));
        recyclerView.setAdapter(adapter);

        Button addButton = findViewById(R.id.button_add_note);
        addButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Новая заметка: открываем редактирование без идентификатора.
                openEditNote(null);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshNotes();
    }

    /** Перечитывает заметки из репозитория и обновляет список/пустое состояние. */
    private void refreshNotes() {
        List<Note> notes = repository.getAllNotes();
        adapter.setNotes(notes);
        emptyView.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /**
     * Переключает закрепление заметки через репозиторий и сразу обновляет
     * список (закреплённые поднимаются наверх). При ошибке — сообщение,
     * список остаётся как был. Вызов синхронный, как и существующий refreshNotes().
     */
    private void togglePin(Note note) {
        if (note == null) {
            return;
        }
        int updatedRows = repository.setPinned(note.getId(), !note.isPinned());
        if (updatedRows == 1) {
            refreshNotes();
        } else {
            Toast.makeText(this, "Не удалось изменить закрепление. Попробуйте ещё раз.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Долгое нажатие на карточку: нативное контекстное меню из двух действий.
     * Первый пункт зависит от текущего состояния закрепления, второй — всегда «Удалить».
     * Закрытие меню без выбора (назад, касание вне) никаких действий не выполняет.
     */
    private void showNoteContextMenu(final Note note) {
        if (note == null) {
            return;
        }

        String pinAction = note.isPinned() ? "📌 Открепить" : "📌 Закрепить";
        String[] actions = new String[]{pinAction, "Удалить"};

        new AlertDialog.Builder(this)
                .setTitle("Действия с заметкой")
                .setItems(actions, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            togglePin(note);
                        } else if (which == 1) {
                            confirmDeleteFromList(note);
                        }
                    }
                })
                .show();
    }

    /**
     * Подтверждение удаления заметки из списка. Использует тот же механизм
     * (android.app.AlertDialog) и те же тексты, что и в EditNoteActivity.
     * Отмена, кнопка назад и закрытие диалога ничего не удаляют.
     */
    private void confirmDeleteFromList(final Note note) {
        if (note == null) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Удаление заметки")
                .setMessage("Удалить эту заметку?")
                .setPositiveButton("Удалить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        deleteNoteFromList(note);
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    /**
     * Удаляет заметку через репозиторий. При успехе — сообщение и обновление
     * списка; экран остаётся открытым (в отличие от EditNoteActivity, где он закрывается).
     */
    private void deleteNoteFromList(Note note) {
        if (note == null) {
            return;
        }

        int deletedRows = repository.delete(note.getId());
        if (deletedRows == 1) {
            Toast.makeText(this, "Заметка удалена", Toast.LENGTH_SHORT).show();
            refreshNotes();
        } else {
            Toast.makeText(this, "Не удалось удалить заметку. Попробуйте ещё раз.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Открывает экран редактирования. Если передана существующая заметка,
     * передаём её id; если null — экран должен создать новую (этап 3).
     */
    private void openEditNote(Note note) {
        Intent intent = new Intent(this, EditNoteActivity.class);
        if (note != null) {
            intent.putExtra(EditNoteActivity.EXTRA_NOTE_ID, note.getId());
        }
        startActivity(intent);
    }
}