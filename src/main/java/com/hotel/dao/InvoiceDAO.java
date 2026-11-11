package com.hotel.dao;

import com.hotel.Idao.IInvoiceDAO;
import com.hotel.model.Invoice;
import com.hotel.model.enums.PaymentStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

/**
 * DAO implementation for permanent Invoice entities.
 */
public class InvoiceDAO extends GenericDAO<Invoice> implements IInvoiceDAO {

    public InvoiceDAO() {
        super(Invoice.class);
    }

    @Override
    public Invoice findById(int id) {
        if (id <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i LEFT JOIN FETCH i.booking WHERE i.invoiceId = :id";
            List<Invoice> results = em.createQuery(jpql, Invoice.class)
                    .setParameter("id", id)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Invoice> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i LEFT JOIN FETCH i.booking ORDER BY i.invoiceId DESC";
            return em.createQuery(jpql, Invoice.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public Invoice findByBookingId(int bookingId) {
        if (bookingId <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i LEFT JOIN FETCH i.booking WHERE i.booking.bookingId = :bookingId";
            List<Invoice> results = em.createQuery(jpql, Invoice.class)
                    .setParameter("bookingId", bookingId)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsByBookingId(int bookingId) {
        if (bookingId <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(i) FROM Invoice i WHERE i.booking.bookingId = :bookingId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("bookingId", bookingId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public List<Invoice> findByStatus(PaymentStatus status) {
        if (status == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i LEFT JOIN FETCH i.booking WHERE i.status = :status ORDER BY i.invoiceId DESC";
            return em.createQuery(jpql, Invoice.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
