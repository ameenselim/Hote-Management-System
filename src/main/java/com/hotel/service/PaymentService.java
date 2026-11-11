package com.hotel.service;

import com.hotel.Idao.IInvoiceDAO;
import com.hotel.Idao.IPaymentDAO;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.enums.PaymentMethod;
import com.hotel.model.enums.PaymentStatus;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service class for processing payments against invoices.
 * Handles transactional payment processing to ensure consistency
 * between Payment and Invoice entities.
 */
public class PaymentService {

    private final IPaymentDAO paymentDAO;
    private final IInvoiceDAO invoiceDAO;

    public PaymentService(IPaymentDAO paymentDAO, IInvoiceDAO invoiceDAO) {
        this.paymentDAO = paymentDAO;
        this.invoiceDAO = invoiceDAO;
    }

    /**
     * Processes a payment against an invoice.
     * Creates a Payment record and updates the Invoice in a single transaction.
     * If the transaction fails, all changes are rolled back.
     */
    public Payment processPayment(Invoice invoice, BigDecimal amount,
                                  PaymentMethod paymentMethod,
                                  String transactionReference) {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice cannot be null.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive.");
        }
        if (paymentMethod == null) {
            throw new IllegalArgumentException("Payment method cannot be null.");
        }

        // Validate that payment does not exceed outstanding balance
        if (amount.compareTo(invoice.getRemainingBalance()) > 0) {
            throw new IllegalStateException(
                    "Payment amount (" + amount + ") exceeds outstanding balance ("
                            + invoice.getRemainingBalance() + ").");
        }

        // Process in a single transaction
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();

        try {
            tx.begin();

            // Create the payment record
            Payment payment = new Payment(invoice, amount, paymentMethod, LocalDateTime.now());
            payment.setPaymentStatus(PaymentStatus.COMPLETED);
            payment.setTransactionReference(transactionReference);

            // Update invoice paid amount and balance
            Invoice managedInvoice = em.merge(invoice);
            managedInvoice.registerPayment(amount);

            // Set invoice reference and persist payment
            payment.setInvoice(managedInvoice);
            em.persist(payment);

            tx.commit();

            // Update the passed-in invoice's fields to reflect the changes
            invoice.setPaidAmount(managedInvoice.getPaidAmount());
            invoice.setInvoiceStatus(managedInvoice.getInvoiceStatus());

            return payment;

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
     * Updates the status of a payment.
     */
    public Payment updatePaymentStatus(int paymentId, PaymentStatus newStatus) {
        Payment payment = paymentDAO.findById(paymentId);
        if (payment == null) {
            throw new IllegalArgumentException("Payment not found with ID: " + paymentId);
        }
        payment.setPaymentStatus(newStatus);
        return paymentDAO.update(payment);
    }

    /**
     * Retrieves payment by ID.
     */
    public Payment getPaymentById(int paymentId) {
        return paymentDAO.findById(paymentId);
    }

    /**
     * Retrieves all payments for an invoice.
     */
    public List<Payment> getPaymentsByInvoiceId(int invoiceId) {
        return paymentDAO.findByInvoiceId(invoiceId);
    }

    /**
     * Retrieves all payments.
     */
    public List<Payment> getAllPayments() {
        return paymentDAO.findAll();
    }
}
