package org.example.repo;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.example.domain.MediaType;

public class MediaTypeRepository {
    private final EntityManager em;

    public MediaTypeRepository(EntityManager em) {
        this.em = em;
    }

    public MediaType findByName(String name) {
        if (name == null) return null;
        TypedQuery<MediaType> q = em.createQuery(
                "SELECT m FROM MediaType m WHERE UPPER(m.name) = :name", MediaType.class);
        q.setParameter("name", name.trim().toUpperCase());
        try {
            return q.getSingleResult();
        } catch (Exception e) {
            return null;
        }
    }

    public MediaType getOrCreate(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        MediaType existing = findByName(name);
        if (existing != null) return existing;
        MediaType mediaType = new MediaType();
        mediaType.setName(name.trim());
        em.persist(mediaType);
        return mediaType;
    }
}

