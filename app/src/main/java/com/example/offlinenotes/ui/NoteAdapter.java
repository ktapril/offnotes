package com.example.offlinenotes.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.example.offlinenotes.R;
import com.example.offlinenotes.model.Note;

import java.util.ArrayList;
import java.util.List;

/**
 * Адаптер списка заметок для RecyclerView.
 *
 * Данные получает готовым списком от MainActivity (который берёт их из
 * NotesRepository) — адаптер не работает с SQLite напрямую.
 * Каждый элемент показывает заголовок и фрагмент текста заметки.
 */
public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteHolder> {

    /** Интерфейс клика по элементу списка. */
    public interface OnNoteClickListener {
        void onNoteClick(Note note);
    }

    private static final int SNIPPET_MAX_LENGTH = 140;
    private static final String EMPTY_BODY_PLACEHOLDER = "Пустая заметка";

    private final List<Note> notes = new ArrayList<>();
    private final OnNoteClickListener listener;

    public NoteAdapter(OnNoteClickListener listener) {
        this.listener = listener;
    }

    /** Полностью заменяет содержимое списка (вызывается из onResume главного экрана). */
    public void setNotes(List<Note> newNotes) {
        notes.clear();
        if (newNotes != null) {
            notes.addAll(newNotes);
        }
        notifyDataSetChanged();
    }

    @Override
    public NoteHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_note, parent, false);
        return new NoteHolder(view, listener);
    }

    @Override
    public void onBindViewHolder(NoteHolder holder, int position) {
        holder.bind(notes.get(position));
    }

    @Override
    public int getItemCount() {
        return notes.size();
    }

    /** ViewHolder одной заметки: заголовок + фрагмент текста. */
    static class NoteHolder extends RecyclerView.ViewHolder {

        private final TextView titleView;
        private final TextView snippetView;
        private final OnNoteClickListener listener;
        private Note note;

        NoteHolder(View itemView, final OnNoteClickListener listener) {
            super(itemView);
            this.titleView = itemView.findViewById(R.id.text_note_title);
            this.snippetView = itemView.findViewById(R.id.text_note_snippet);
            this.listener = listener;

            itemView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    int position = getBindingAdapterPosition();
                    if (position == RecyclerView.NO_POSITION || listener == null || note == null) {
                        return;
                    }
                    listener.onNoteClick(note);
                }
            });
        }

        void bind(Note note) {
            this.note = note;
            titleView.setText(note.getTitle());

            String snippet = makeSnippet(note.getBody());
            snippetView.setText(snippet.isEmpty() ? EMPTY_BODY_PLACEHOLDER : snippet);
        }
    }

    /**
     * Сворачивает переносы строк в пробелы и обрезает текст до
     * SNIPPET_MAX_LENGTH символов. Не меняет данные модели — только отображение.
     */
    private static String makeSnippet(String body) {
        if (body == null) {
            return "";
        }
        String cleaned = body.replaceAll("\\s+", " ").trim();
        if (cleaned.length() <= SNIPPET_MAX_LENGTH) {
            return cleaned;
        }
        return cleaned.substring(0, SNIPPET_MAX_LENGTH).trim() + "…";
    }
}