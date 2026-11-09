package com.hotel.dao;

import com.hotel.Idao.IInvoiceDAO;
import com.hotel.model.Invoice;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class InvoiceDAO extends GenericDAO<Invoice> implements IInvoiceDAO {

    public InvoiceDAO() {
        super(Invoice.class);
    }

    @Override
    public Invoice findByInvoiceNumber(String invoiceNumber) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i WHERE i.invoiceNumber = :num";
            List<Invoice> results = em.createQuery(jpql, Invoice.class)
                    .setParameter("num", invoiceNumber)
                    .getResultList();
            if (results.isEmpty()) {
                return null;
            }
            Invoice invoice = results.get(0);
            // Initialize payments to avoid LazyInitializationException
            if (invoice.getPayments() != null) {
                invoice.getPayments().size();
            }
            return invoice;
        } finally {
            em.close();
        }
    }

    @Override
    public List<Invoice> findByBookingId(int bookingId) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i WHERE i.booking.bookingId = :bookingId";
            List<Invoice> results = em.createQuery(jpql, Invoice.class)
                    .setParameter("bookingId", bookingId)
                    .getResultList();
            // Initialize payments for each invoice
            for (Invoice invoice : results) {
                if (invoice.getPayments() != null) {
                    invoice.getPayments().size();
                }
            }
            return results;
        } finally {
            em.close();
        }
    }

    @Override
    public Invoice findById(int id) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            Invoice invoice = em.find(Invoice.class, id);
            if (invoice != null && invoice.getPayments() != null) {
                invoice.getPayments().size();
            }
            return invoice;
        } finally {
            em.close();
        }
    }
}
