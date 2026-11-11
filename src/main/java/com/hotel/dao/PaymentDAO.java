package com.hotel.dao;

import com.hotel.Idao.IPaymentDAO;
import com.hotel.model.Booking;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.enums.PaymentTransactionStatus;
import com.hotel.model.enums.RefundStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DAO implementation for permanent Payment entities.
 */
public class PaymentDAO extends GenericDAO<Payment> implements IPaymentDAO {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    public PaymentDAO() {
        super(Payment.class);
    }

    @Override
    public Payment findById(int id) {
        if (id <= 0) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT p FROM Payment p LEFT JOIN FETCH p.booking WHERE p.paymentId = :id";
            List<Payment> results = em.createQuery(jpql, Payment.class)
                    .setParameter("id", id)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Payment> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT p FROM Payment p LEFT JOIN FETCH p.booking ORDER BY p.paymentDate DESC";
            return em.createQuery(jpql, Payment.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<Payment> findByBookingId(int bookingId) {
        if (bookingId <= 0) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT p FROM Payment p LEFT JOIN FETCH p.booking WHERE p.booking.bookingId = :bookingId ORDER BY p.paymentDate DESC";
            return em.createQuery(jpql, Payment.class)
                    .setParameter("bookingId", bookingId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<Payment> findByStatus(PaymentTransactionStatus status) {
        if (status == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT p FROM Payment p LEFT JOIN FETCH p.booking WHERE p.status = :status ORDER BY p.paymentDate DESC";
            return em.createQuery(jpql, Payment.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<Payment> findByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        if (startDate == null || endDate == null) {
            return List.of();
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT p FROM Payment p LEFT JOIN FETCH p.booking WHERE p.paymentDate >= :startDate AND p.paymentDate <= :endDate ORDER BY p.paymentDate DESC";
            return em.createQuery(jpql, Payment.class)
                    .setParameter("startDate", startDate)
                    .setParameter("endDate", endDate)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public Payment findByTransactionReference(String transactionReference) {
        if (transactionReference == null || transactionReference.trim().isEmpty()) {
            return null;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT p FROM Payment p LEFT JOIN FETCH p.booking WHERE p.transactionReference = :ref";
            List<Payment> results = em.createQuery(jpql, Payment.class)
                    .setParameter("ref", transactionReference.trim())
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
            String jpql = "SELECT COUNT(p) FROM Payment p WHERE p.booking.bookingId = :bookingId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("bookingId", bookingId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public void save(Payment payment) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            validatePaymentInTransaction(em, payment, null, 0);
            em.persist(payment);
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
    public Payment update(Payment payment) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            validatePaymentInTransaction(em, payment, null, payment.getPaymentId());
            Payment merged = em.merge(payment);
            if (merged.getBooking() != null) {
                merged.getBooking().getBookingId();
            }
            tx.commit();
            return merged;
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
    public void savePaymentAndUpdateInvoice(Payment payment, Invoice invoice) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            validatePaymentInTransaction(em, payment, invoice, 0);
            em.persist(payment);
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
    public Payment updatePaymentAndUpdateInvoice(Payment payment, Invoice invoice) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null.");
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            validatePaymentInTransaction(em, payment, invoice, payment.getPaymentId());
            Payment mergedPayment = em.merge(payment);
            if (mergedPayment.getBooking() != null) {
                mergedPayment.getBooking().getBookingId();
            }
            if (invoice != null) {
                em.merge(invoice);
            }
            tx.commit();
            return mergedPayment;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    private void validatePaymentInTransaction(EntityManager em, Payment payment, Invoice invoice, int excludePaymentId) {
        if (payment.getTransactionReference() != null && !payment.getTransactionReference().trim().isEmpty()) {
            Long refCount = em.createQuery(
                            "SELECT COUNT(p) FROM Payment p WHERE p.transactionReference = :ref AND p.paymentId <> :excludeId",
                            Long.class)
                    .setParameter("ref", payment.getTransactionReference().trim())
                    .setParameter("excludeId", excludePaymentId)
                    .getSingleResult();
            if (refCount != null && refCount > 0) {
                throw new IllegalStateException("Duplicate transaction reference: " + payment.getTransactionReference().trim());
            }
        }

        if (payment.getBooking() == null || payment.getBooking().getBookingId() <= 0) {
            return;
        }
        int bookingId = payment.getBooking().getBookingId();
        Booking lockedBooking = em.find(Booking.class, bookingId, LockModeType.PESSIMISTIC_WRITE);
        if (lockedBooking == null) {
            throw new IllegalArgumentException("Booking not found with ID: " + bookingId);
        }
        Invoice lockedInvoice = null;
        if (invoice != null && invoice.getInvoiceId() > 0) {
            lockedInvoice = em.find(Invoice.class, invoice.getInvoiceId(), LockModeType.PESSIMISTIC_WRITE);
        }

        if (payment.getStatus() == PaymentTransactionStatus.PAID && payment.getAmount() != null) {
            BigDecimal targetTotal = lockedInvoice != null && lockedInvoice.getTotalAmount() != null
                    ? lockedInvoice.getTotalAmount().setScale(2, RoundingMode.HALF_UP)
                    : (lockedBooking.getTotalAmount() != null
                    ? lockedBooking.getTotalAmount().setScale(2, RoundingMode.HALF_UP)
                    : ZERO);

            BigDecimal paidSum = em.createQuery(
                            "SELECT COALESCE(SUM(p.amount), 0) FROM Payment p "
                                    + "WHERE p.booking.bookingId = :bookingId AND p.paymentId <> :excludeId "
                                    + "AND p.status IN (:paid, :partialRefund, :fullRefund)",
                            BigDecimal.class)
                    .setParameter("bookingId", bookingId)
                    .setParameter("excludeId", excludePaymentId)
                    .setParameter("paid", PaymentTransactionStatus.PAID)
                    .setParameter("partialRefund", PaymentTransactionStatus.PARTIALLY_REFUNDED)
                    .setParameter("fullRefund", PaymentTransactionStatus.REFUNDED)
                    .getSingleResult();
            BigDecimal refundedSum = em.createQuery(
                            "SELECT COALESCE(SUM(r.amount), 0) FROM Refund r "
                                    + "WHERE r.payment.booking.bookingId = :bookingId AND r.status = :completed",
                            BigDecimal.class)
                    .setParameter("bookingId", bookingId)
                    .setParameter("completed", RefundStatus.COMPLETED)
                    .getSingleResult();

            BigDecimal netSettled = (paidSum != null ? paidSum : ZERO)
                    .subtract(refundedSum != null ? refundedSum : ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            if (netSettled.compareTo(ZERO) < 0) {
                netSettled = ZERO;
            }
            BigDecimal remaining = targetTotal.subtract(netSettled).setScale(2, RoundingMode.HALF_UP);
            if (remaining.compareTo(ZERO) < 0) {
                remaining = ZERO;
            }
            BigDecimal amount = payment.getAmount().setScale(2, RoundingMode.HALF_UP);
            if (amount.compareTo(remaining) > 0) {
                throw new IllegalStateException("Payment amount (" + amount
                        + ") exceeds remaining balance (" + remaining + ").");
            }
        }
    }
}
