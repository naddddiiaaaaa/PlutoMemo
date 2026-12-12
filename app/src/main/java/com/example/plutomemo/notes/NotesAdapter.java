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
    private static String group(Note n) {
        if (n.isPinned()) return "Pinned";
        Date d = n.getUpdatedAt() != null ? n.getUpdatedAt() : new Date(0);
        if (android.text.format.DateUtils.isToday(d.getTime())) return "Today";
        long days = (System.currentTimeMillis() - d.getTime()) / 86400000L;
        return days < 7 ? "Previous 7 Days" : days < 30 ? "Previous 30 Days" : "Older";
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
        TextView header = h.itemView.findViewById(R.id.tvNoteHeader);
        String group = group(n);
        header.setText(group);
        header.setVisibility(ListExtras.sortMode == 0
                && (position == 0 || !group.equals(group(getItem(position - 1)))) ? View.VISIBLE : View.GONE);
        h.title.setText(n.getTitle());
        h.content.setText(n.getContent());
        h.content.setVisibility(n.getContent() == null || n.getContent().isEmpty() ? View.GONE : View.VISIBLE);
        h.category.setText(Note.CAT_STUDY.equals(n.getCategory()) ? "📚 Study" : Note.CAT_PERSONAL.equals(n.getCategory()) ? "🌿 Personal" : n.getCategory());
        h.pin.setVisibility(n.isPinned() ? View.VISIBLE : View.GONE);
        Date d = n.getUpdatedAt() != null ? n.getUpdatedAt() : n.getCreatedAt();
        h.date.setText(d == null ? "" : fmt.format(d));
        h.itemView.setOnClickListener(v -> listener.onClick(n));
        h.itemView.setOnLongClickListener(v -> { listener.onLongClick(n); return true; });
        h.card.setCardBackgroundColor(android.graphics.Color.parseColor(n.getColor()));
        for (TextView t : new TextView[]{h.title, h.content, h.date, h.category})
            t.setTextColor(0xFF2D2A3A);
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