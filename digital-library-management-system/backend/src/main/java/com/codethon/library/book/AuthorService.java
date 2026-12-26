package com.codethon.library.book;

import com.codethon.library.book.dto.CatalogueDtos.*;
import com.codethon.library.common.PageResponse;
import com.codethon.library.entity.Author;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.repository.AuthorRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthorService {

    private final AuthorRepository authorRepository;

    public AuthorService(AuthorRepository authorRepository) {
        this.authorRepository = authorRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuthorDto> search(String q, Pageable pageable) {
        return PageResponse.from(authorRepository.search(q == null ? null : q.trim(), pageable),
                a -> new AuthorDto(a.getId(), a.getName(), a.getBiography(), authorRepository.countBooksByAuthorId(a.getId())));
    }

    @Transactional
    public AuthorDto create(AuthorRequest req) {
        String name = req.name().trim();
        if (authorRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Author already exists: " + name);
        }
        Author a = new Author();
        a.setName(name);
        a.setBiography(req.biography());
        Author saved = authorRepository.save(a);
        return new AuthorDto(saved.getId(), saved.getName(), saved.getBiography(), 0);
    }

    @Transactional
    public AuthorDto update(Long id, AuthorRequest req) {
        Author a = authorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Author not found: " + id));
        String name = req.name().trim();
        if (!a.getName().equalsIgnoreCase(name) && authorRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Author already exists: " + name);
        }
        a.setName(name);
        a.setBiography(req.biography());
        Author saved = authorRepository.save(a);
        return new AuthorDto(saved.getId(), saved.getName(), saved.getBiography(), authorRepository.countBooksByAuthorId(saved.getId()));
    }

    @Transactional
    public void delete(Long id) {
        Author a = authorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Author not found: " + id));
        if (authorRepository.countBooksByAuthorId(id) > 0) {
            throw new BusinessRuleException("Cannot delete author while associated with existing book titles.");
        }
        authorRepository.delete(a);
    }
}
