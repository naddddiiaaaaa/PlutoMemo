
package com.example.plutomemo.notes;

import java.io.Serializable;

public class NoteAttachment implements Serializable {

    private String name;
    private String uri;
    private String type;
    private int position;

    public NoteAttachment() {
        // Required by Firestore
    }

    public NoteAttachment(
            String name,
            String uri,
            String type,
            int position
    ) {
        this.name = name;
        this.uri = uri;
        this.type = type;
        this.position = position;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }
}
