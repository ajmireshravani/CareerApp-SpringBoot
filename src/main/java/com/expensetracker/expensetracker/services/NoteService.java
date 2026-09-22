package com.expensetracker.expensetracker.services;

import com.expensetracker.expensetracker.models.Note;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NoteService {

    @Autowired
    private NoteRepository repo;

    public void saveNote(String content) {
        Note note = new Note();
        note.setContent(content);
        note.setPinned(false);
        note.setCreatedAt(LocalDateTime.now().toString());
        repo.save(note);
    }

    public List<Note> getAllNotes() {
        List<Note> notes = repo.findAll();
        notes.sort((a, b) -> Boolean.compare(b.isPinned(), a.isPinned()));
        return notes;
    }

    public void deleteNote(Long id) {
        repo.deleteById(id);
    }

    public void updateNote(Long id, String content) {
        Note note = repo.findById(id).orElse(null);
        if (note != null) {
            note.setContent(content);
            repo.save(note);
        }
    }

    public void togglePin(Long id) {
        Note note = repo.findById(id).orElse(null);
        if (note != null) {
            note.setPinned(!note.isPinned());
            repo.save(note);
        }
    }

}