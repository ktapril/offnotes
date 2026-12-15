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
 * Каждый элемент показывает заголовок, фрагмент текста и (у закреплённых
 * заметок) компактный значок 📌 рядом с заголовком.
 * Короткое нажатие открывает редактирование, долгое — контекстное меню действий.
 */
public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteHolder> {

    /** Интерфейс короткого клика по элементу списка (открыть редактирование). */
    public interface OnNoteClickListener {
        void onNoteClick(Note note);
    }

    /** Интерфейс долгого нажатия на элемент списка (открыть контекстное меню). */
    public interface OnNoteLongClickListener {
        void onNoteLongClick(Note note);
    }

    private static final int SNIPPET_MAX_LENGTH = 140;
    private static final String EMPTY_BODY_PLACEHOLDER = "Пустая заметка";

    private final List<Note> notes = new ArrayList<>();
    private final OnNoteClickListener listener;
    private final OnNoteLongClickListener longClickListener;

    public NoteAdapter(OnNoteClickListener listener, OnNoteLongClickListener longClickListener) {
        this.listener = listener;
        this.longClickListener = longClickListener;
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
        return new NoteHolder(view, listener, longClickListener);
    }

    @Override
    public void onBindViewHolder(NoteHolder holder, int position) {
        holder.bind(notes.get(position));
    }

    @Override
    public int getItemCount() {
        return notes.size();
    }

    /** ViewHolder одной заметки: заголовок со значком закрепления, фрагмент текста. */
    static class NoteHolder extends RecyclerView.ViewHolder {

        private final TextView titleView;
        private final TextView snippetView;
        private final TextView pinnedIcon;
        private final OnNoteClickListener listener;
        private final OnNoteLongClickListener longClickListener;
        private Note note;

        NoteHolder(View itemView,
                   final OnNoteClickListener listener,
                   final OnNoteLongClickListener longClickListener) {
            super(itemView);
            this.titleView = itemView.findViewById(R.id.text_note_title);
            this.snippetView = itemView.findViewById(R.id.text_note_snippet);
            this.pinnedIcon = itemView.findViewById(R.id.text_note_pinned_icon);
            this.listener = listener;
            this.longClickListener = longClickListener;

            // Короткое нажатие — открыть редактирование.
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

            // Долгое нажатие по всей карточке — открыть контекстное меню.
            // Возвращаем true, чтобы событие было потреблено и короткий клик не сработал.
            itemView.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    int position = getBindingAdapterPosition();
                    if (position == RecyclerView.NO_POSITION
                            || longClickListener == null || note == null) {
                        return false;
                    }
                    longClickListener.onNoteLongClick(note);
                    return true;
                }
            });
        }

        void bind(Note note) {
            this.note = note;
            titleView.setText(note.getTitle());

            String snippet = makeSnippet(note.getBody());
            snippetView.setText(snippet.isEmpty() ? EMPTY_BODY_PLACEHOLDER : snippet);

            // Значок 📌 показывается только у закреплённых заметок.
            pinnedIcon.setVisibility(note.isPinned() ? View.VISIBLE : View.GONE);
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