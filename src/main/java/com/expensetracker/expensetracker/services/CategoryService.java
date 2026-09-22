package com.expensetracker.expensetracker.services;

import com.expensetracker.expensetracker.models.Category;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoryService {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    // ✅ Save category
    public void save(Category category) {
        categoryRepository.save(category);
    }

    // ✅ Get category by id
    public Category getCategoryById(Long id) {
        return categoryRepository.findById(id).orElse(null);
    }

    // ✅ Get all categories
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    // ✅ Pagination + optional filter (if you already use this)
    public Page<Category> getCategories(String name, Pageable pageable) {
        if (name != null && !name.isBlank()) {
            return categoryRepository.findByNameContainingIgnoreCase(name, pageable);
        }
        return categoryRepository.findAll(pageable);
    }

    // ✅ SAFE DELETE (prevents FK crash)
    public void deleteById(Long id) {
        long count = transactionRepository.countByCategory_Id(id);

        if (count > 0) {
            throw new RuntimeException(
                    "Cannot delete category. It is used in " + count + " transaction(s)."
            );
        }

        categoryRepository.deleteById(id);
    }
}

