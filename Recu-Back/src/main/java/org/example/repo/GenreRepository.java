package org.example.repo;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.example.domain.Genre;

public class GenreRepository {
    private final EntityManager em;

    public GenreRepository(EntityManager em) {
        this.em = em;
    }

    public Genre findByName(String name) {
        if (name == null) return null;
        TypedQuery<Genre> q = em.createQuery(
                "SELECT g FROM Genre g WHERE UPPER(g.name) = :name", Genre.class);
        q.setParameter("name", name.trim().toUpperCase());
        try {
            return q.getSingleResult();
        } catch (Exception e) {
            return null;
        }
    }

    public Genre getOrCreate(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        Genre existing = findByName(name);
        if (existing != null) return existing;
        Genre genre = new Genre();
        genre.setName(name.trim());
        em.persist(genre);
        return genre;
    }
}

