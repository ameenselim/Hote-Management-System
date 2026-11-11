package com.hotel.dao;

import com.hotel.Idao.IRefundDAO;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.Refund;
import com.hotel.model.enums.RefundStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * DAO implementation for permanent Refund entities.
 */
public class RefundDAO extends GenericDAO<Refund> implements IRefundDAO {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    public RefundDAO() {
        super(Refund.class);
    }

    @Override
    public Refund findById(int id) {
        if (id <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT r FROM Refund r LEFT JOIN FETCH r.payment p LEFT JOIN FETCH p.booking WHERE r.refundId = :id";
            List<Refund> results = em.createQuery(jpql, Refund.class)
                    .setParameter("id", id)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Refund> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT r FROM Refund r LEFT JOIN FETCH r.payment p LEFT JOIN FETCH p.booking ORDER BY r.refundDate DESC";
            return em.createQuery(jpql, Refund.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<Refund> findByPaymentId(int paymentId) {
        if (paymentId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT r FROM Refund r LEFT JOIN FETCH r.payment p LEFT JOIN FETCH p.booking WHERE r.payment.paymentId = :paymentId ORDER BY r.refundDate DESC";
            return em.createQuery(jpql, Refund.class)
                    .setParameter("paymentId", paymentId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public BigDecimal getCumulativeCompletedRefundAmount(int paymentId) {
        if (paymentId <= 0) {
            return ZERO;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COALESCE(SUM(r.amount), 0) FROM Refund r "
                    + "WHERE r.payment.paymentId = :paymentId AND r.status = :status";
            BigDecimal sum = em.createQuery(jpql, BigDecimal.class)
                    .setParameter("paymentId", paymentId)
                    .setParameter("status", RefundStatus.COMPLETED)
                    .getSingleResult();
            return sum != null ? sum.setScale(2, RoundingMode.HALF_UP) : ZERO;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsByPaymentId(int paymentId) {
        if (paymentId <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(r) FROM Refund r WHERE r.payment.paymentId = :paymentId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("paymentId", paymentId)
                    .getSingleResult();
            return count != null && count > 0;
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
            String jpql = "SELECT COUNT(r) FROM Refund r WHERE r.payment.booking.bookingId = :bookingId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("bookingId", bookingId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public void save(Refund refund) {
        if (refund == null) {
            throw new IllegalArgumentException("Refund cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            validateRefundInTransaction(em, refund, refund.getPayment(), null, 0);
            em.persist(refund);
            tx.commit();
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public void saveRefundUpdatePaymentAndInvoice(Refund refund, Payment payment, Invoice invoice) {
        if (refund == null || payment == null) {
            throw new IllegalArgumentException("Refund and Payment cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            validateRefundInTransaction(em, refund, payment, invoice, 0);
            em.persist(refund);
            em.merge(payment);
            if (invoice != null) {
                em.merge(invoice);
            }
            tx.commit();
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public Refund updateRefundPaymentAndInvoice(Refund refund, Payment payment, Invoice invoice) {
        if (refund == null || payment == null) {
            throw new IllegalArgumentException("Refund and Payment cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            validateRefundInTransaction(em, refund, payment, invoice, refund.getRefundId());
            Refund mergedRefund = em.merge(refund);
            if (mergedRefund.getPayment() != null) {
                mergedRefund.getPayment().getPaymentId();
                if (mergedRefund.getPayment().getBooking() != null) {
                    mergedRefund.getPayment().getBooking().getBookingId();
                }
            }
            em.merge(payment);
            if (invoice != null) {
                em.merge(invoice);
            }
            tx.commit();
            return mergedRefund;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    private void validateRefundInTransaction(EntityManager em,
                                             Refund refund,
                                             Payment payment,
                                             Invoice invoice,
                                             int excludeRefundId) {
        if (payment == null || payment.getPaymentId() <= 0) {
            return;
        }
        int paymentId = payment.getPaymentId();
        Payment lockedPayment = em.find(Payment.class, paymentId, LockModeType.PESSIMISTIC_WRITE);
        if (lockedPayment == null) {
            throw new IllegalArgumentException("Payment not found with ID: " + paymentId);
        }
        if (invoice != null && invoice.getInvoiceId() > 0) {
            em.find(Invoice.class, invoice.getInvoiceId(), LockModeType.PESSIMISTIC_WRITE);
        }
        if (refund.getAmount() != null) {
            BigDecimal completedSoFar = em.createQuery(
                            "SELECT COALESCE(SUM(r.amount), 0) FROM Refund r "
                                    + "WHERE r.payment.paymentId = :paymentId AND r.status = :completed AND r.refundId <> :excludeId",
                            BigDecimal.class)
                    .setParameter("paymentId", paymentId)
                    .setParameter("completed", RefundStatus.COMPLETED)
                    .setParameter("excludeId", excludeRefundId)
                    .getSingleResult();
            BigDecimal baseCompleted = completedSoFar != null ? completedSoFar.setScale(2, RoundingMode.HALF_UP) : ZERO;
            BigDecimal refundAmount = refund.getAmount().setScale(2, RoundingMode.HALF_UP);
            BigDecimal originalAmount = lockedPayment.getAmount().setScale(2, RoundingMode.HALF_UP);
            if (baseCompleted.add(refundAmount).compareTo(originalAmount) > 0) {
                throw new IllegalStateException("Cumulative completed refunds (" + baseCompleted.add(refundAmount)
                        + ") cannot exceed original payment amount (" + originalAmount + ").");
            }
        }
    }
}
