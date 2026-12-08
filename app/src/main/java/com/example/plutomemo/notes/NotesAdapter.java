package com.example.plutomemo.notes;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.plutomemo.R;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;

public class NotesAdapter extends ListAdapter<Note, NotesAdapter.VH> {

    public interface Listener {
        void onClick(Note note);
        void onLongClick(Note note);
    }

    private final Listener listener;
    private final SimpleDateFormat fmt = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());

    public NotesAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    private static final DiffUtil.ItemCallback<Note> DIFF = new DiffUtil.ItemCallback<Note>() {
        @Override
        public boolean areItemsTheSame(@NonNull Note a, @NonNull Note b) {
            return Objects.equals(a.getId(), b.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Note a, @NonNull Note b) {
            return Objects.equals(a.getTitle(), b.getTitle())
                    && Objects.equals(a.getContent(), b.getContent())
                    && Objects.equals(a.getCategory(), b.getCategory())
                    && Objects.equals(a.getColor(), b.getColor())
                    && a.isPinned() == b.isPinned()
                    && Objects.equals(a.getUpdatedAt(), b.getUpdatedAt());
        }
    };

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_note, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Note n = getItem(position);
        try {
            h.card.setCardBackgroundColor(Color.parseColor(n.getColor()));
        } catch (Exception e) {
            h.card.setCardBackgroundColor(Color.parseColor(Note.PALETTE[0]));
        }
        h.title.setText(n.getTitle());
        h.content.setText(n.getContent());
        h.content.setVisibility(n.getContent() == null || n.getContent().isEmpty() ? View.GONE : View.VISIBLE);
        h.category.setText(Note.CAT_STUDY.equals(n.getCategory()) ? "📚 Study" : Note.CAT_PERSONAL.equals(n.getCategory()) ? "🌿 Personal" : n.getCategory());
        h.pin.setVisibility(n.isPinned() ? View.VISIBLE : View.GONE);
        Date d = n.getUpdatedAt() != null ? n.getUpdatedAt() : n.getCreatedAt();
        h.date.setText(d == null ? "" : fmt.format(d));
        h.itemView.setOnClickListener(v -> listener.onClick(n));
        h.itemView.setOnLongClickListener(v -> { listener.onLongClick(n); return true; });
    }

    static class VH extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView title, content, category, pin, date;

        VH(@NonNull View v) {
            super(v);
            card = v.findViewById(R.id.noteCard);
            title = v.findViewById(R.id.tvNoteTitle);
            content = v.findViewById(R.id.tvNoteContent);
            category = v.findViewById(R.id.tvNoteCategory);
            pin = v.findViewById(R.id.tvNotePin);
            date = v.findViewById(R.id.tvNoteDate);
        }
    }
}