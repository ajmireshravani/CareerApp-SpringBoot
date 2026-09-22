package com.expensetracker.expensetracker.models;


import jakarta.persistence.*;

@Entity
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 2000)
    private String content;
    private boolean pinned;

    private String createdAt;

    public Note() {}

    public Note(String content) {
        this.content = content;
    }

    public Long getId() { return id; }
    public String getContent() { return content; }

    public void setId(Long id) { this.id = id; }
    public void setContent(String content) { this.content = content; }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}