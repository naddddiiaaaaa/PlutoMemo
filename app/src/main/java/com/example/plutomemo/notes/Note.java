
package com.example.plutomemo.notes;

import com.google.firebase.firestore.DocumentId;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class Note implements Serializable {

    public static final String[] PALETTE = {
            "#FDE2F3",
            "#FFE8D6",
            "#FFF6C9",
            "#DDF5E4",
            "#DCEBFF",
            "#E9E0FF"
    };

    public static final String CAT_STUDY = "Study";
    public static final String CAT_PERSONAL = "Personal";

    @DocumentId
    private String id;

    private String title;
    private String content;

    private String category = CAT_STUDY;
    private String color = PALETTE[0];

    private boolean pinned;

    private Date createdAt;
    private Date updatedAt;

    private List<String> formats = new ArrayList<>();

    // Inline image, drawing and PDF attachment information
    private List<NoteAttachment> attachments = new ArrayList<>();

    public Note() {
        // Required by Firestore
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt) {
        this.updatedAt = updatedAt;
    }

    public List<String> getFormats() {
        return formats;
    }

    public void setFormats(List<String> formats) {
        this.formats = formats == null
                ? new ArrayList<>()
                : formats;
    }

    public List<NoteAttachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<NoteAttachment> attachments) {
        this.attachments = attachments == null
                ? new ArrayList<>()
                : attachments;
    }
}
