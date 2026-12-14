package com.example.offlinenotes.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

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
 * к SQLite из Activity нет. Сортировка (updated_at DESC, id DESC)
 * уже реализована в NotesRepository#getAllNotes и здесь не дублируется.
 *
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

        adapter = new NoteAdapter(new NoteAdapter.OnNoteClickListener() {
            @Override
            public void onNoteClick(Note note) {
                openEditNote(note);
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