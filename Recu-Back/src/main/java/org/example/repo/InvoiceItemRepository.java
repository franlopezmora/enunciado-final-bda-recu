package org.example.repo;

import jakarta.persistence.EntityManager;
import org.example.domain.Invoice;
import org.example.domain.InvoiceItem;
import org.example.domain.Track;

import java.math.BigDecimal;

public class InvoiceItemRepository {
    private final EntityManager em;

    public InvoiceItemRepository(EntityManager em) {
        this.em = em;
    }

    public InvoiceItem create(Invoice invoice, Track track, BigDecimal unitPrice, Integer quantity) {
        InvoiceItem item = new InvoiceItem();
        item.setInvoiceId(invoice);
        item.setTrackId(track);
        item.setUnitPrice(unitPrice);
        item.setQuantity(quantity);
        em.persist(item);
        return item;
    }
}

