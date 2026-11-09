package com.hotel.dao;

import com.hotel.Idao.IPaymentDAO;
import com.hotel.model.Payment;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class PaymentDAO extends GenericDAO<Payment> implements IPaymentDAO {

    public PaymentDAO() {
        super(Payment.class);
    }

    @Override
    public List<Payment> findByInvoiceId(int invoiceId) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT p FROM Payment p WHERE p.invoice.invoiceId = :invoiceId";
            List<Payment> results = em.createQuery(jpql, Payment.class)
                    .setParameter("invoiceId", invoiceId)
                    .getResultList();
            // Initialize refunds for each payment
            for (Payment payment : results) {
                if (payment.getRefunds() != null) {
                    payment.getRefunds().size();
                }
            }
            return results;
        } finally {
            em.close();
        }
    }

    @Override
    public Payment findById(int id) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            Payment payment = em.find(Payment.class, id);
            if (payment != null && payment.getRefunds() != null) {
                payment.getRefunds().size();
            }
            return payment;
        } finally {
            em.close();
        }
    }
}
