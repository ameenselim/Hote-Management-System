package com.hotel.service;

import com.hotel.Idao.IInvoiceDAO;
import com.hotel.Idao.IPaymentDAO;
import com.hotel.Idao.IRefundDAO;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.Refund;
import com.hotel.model.enums.PaymentStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service class for processing refunds against completed payments.
 * Ensures refunds do not exceed the refundable amount and maintains
 * transactional consistency between Refund, Payment, and Invoice entities.
 */
public class RefundService {

    private final IRefundDAO refundDAO;
    private final IPaymentDAO paymentDAO;
    private final IInvoiceDAO invoiceDAO;

    public RefundService(IRefundDAO refundDAO, IPaymentDAO paymentDAO, IInvoiceDAO invoiceDAO) {
        this.refundDAO = refundDAO;
        this.paymentDAO = paymentDAO;
        this.invoiceDAO = invoiceDAO;
    }

    /**
     * Processes a refund against a completed payment.
     * Validates the refundable amount, creates the Refund record,
     * and updates the Invoice's paid amount in a single transaction.
     */
    public Refund processRefund(Payment payment, BigDecimal amount, String reason,
                                String refundReference) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be positive.");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Refund reason cannot be null or empty.");
        }

        // Validate payment is completed
        if (payment.getPaymentStatus() != PaymentStatus.COMPLETED) {
            throw new IllegalStateException(
                    "Can only refund completed payments. Current status: "
                            + payment.getPaymentStatus());
        }

        // Validate refundable amount
        BigDecimal refundable = payment.getRefundableAmount();
        if (amount.compareTo(refundable) > 0) {
            throw new IllegalStateException(
                    "Refund amount (" + amount + ") exceeds refundable amount ("
                            + refundable + ").");
        }

        // Process in a single transaction
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();

        try {
            tx.begin();

            // Create the refund record
            Refund refund = new Refund(payment, amount, reason, LocalDateTime.now());
            refund.setRefundStatus(PaymentStatus.COMPLETED);
            refund.setRefundReference(refundReference);

            // Update invoice to reduce paid amount
            Invoice invoice = payment.getInvoice();
            Invoice managedInvoice = em.merge(invoice);
            managedInvoice.registerRefund(amount);

            // Persist refund with managed payment
            Payment managedPayment = em.merge(payment);
            refund.setPayment(managedPayment);
            em.persist(refund);

            tx.commit();

            // Update the passed-in invoice's fields
            invoice.setPaidAmount(managedInvoice.getPaidAmount());
            invoice.setInvoiceStatus(managedInvoice.getInvoiceStatus());

            return refund;

        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /**
     * Updates the status of a refund.
     */
    public Refund updateRefundStatus(int refundId, PaymentStatus newStatus) {
        Refund refund = refundDAO.findById(refundId);
        if (refund == null) {
            throw new IllegalArgumentException("Refund not found with ID: " + refundId);
        }
        refund.setRefundStatus(newStatus);
        return refundDAO.update(refund);
    }

    /**
     * Validates the maximum amount that can be refunded for a payment.
     */
    public BigDecimal getRefundableAmount(int paymentId) {
        Payment payment = paymentDAO.findById(paymentId);
        if (payment == null) {
            throw new IllegalArgumentException("Payment not found with ID: " + paymentId);
        }
        return payment.getRefundableAmount();
    }

    /**
     * Retrieves all refunds for a payment.
     */
    public List<Refund> getRefundsByPaymentId(int paymentId) {
        return refundDAO.findByPaymentId(paymentId);
    }

    /**
     * Retrieves a refund by ID.
     */
    public Refund getRefundById(int refundId) {
        return refundDAO.findById(refundId);
    }
}
