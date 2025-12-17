package org.example.repo;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.example.domain.Customer;

public class CustomerRepository {
    private final EntityManager em;

    public CustomerRepository(EntityManager em) {
        this.em = em;
    }

    public Customer findByEmail(String email) {
        if (email == null) return null;
        TypedQuery<Customer> q = em.createQuery(
                "SELECT c FROM Customer c WHERE UPPER(c.email) = :email", Customer.class);
        q.setParameter("email", email.trim().toUpperCase());
        try {
            return q.getSingleResult();
        } catch (Exception e) {
            return null;
        }
    }

    public Customer getOrCreate(String firstName, String lastName, String email) {
        if (email == null || email.trim().isEmpty()) return null;
        Customer existing = findByEmail(email);
        if (existing != null) return existing;
        Customer customer = new Customer();
        customer.setFirstName(firstName.trim());
        customer.setLastName(lastName.trim());
        customer.setEmail(email.trim());
        em.persist(customer);
        return customer;
    }
}

