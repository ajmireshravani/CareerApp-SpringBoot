package com.expensetracker.expensetracker.services;


import com.expensetracker.expensetracker.models.Note;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NoteRepository extends JpaRepository<Note, Long> {
}