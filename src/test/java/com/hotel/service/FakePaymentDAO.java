package com.hotel.service;

import com.hotel.Idao.IPaymentDAO;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.enums.PaymentStatus;
import com.hotel.model.enums.PaymentTransactionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class FakePaymentDAO implements IPaymentDAO {

    private final Map<Integer, Payment> database = new LinkedHashMap<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1);
    private final FakeInvoiceDAO invoiceDAO;
    private boolean failNextTransaction = false;

    public FakePaymentDAO() {
        this(null);
    }

    public FakePaymentDAO(FakeInvoiceDAO invoiceDAO) {
        this.invoiceDAO = invoiceDAO;
    }

    public void setFailNextTransaction(boolean failNextTransaction) {
        this.failNextTransaction = failNextTransaction;
    }

    @Override
    public void save(Payment entity) {
        if (entity == null) {
            return;
        }
        if (entity.getTransactionReference() != null && findByTransactionReference(entity.getTransactionReference()) != null) {
            throw new IllegalStateException("Duplicate transaction reference: " + entity.getTransactionReference());
        }
        if (entity.getPaymentId() <= 0) {
            entity.setPaymentId(idGenerator.getAndIncrement());
        }
        database.put(entity.getPaymentId(), entity);
    }

    @Override
    public Payment findById(int id) {
        return database.get(id);
    }

    @Override
    public List<Payment> findAll() {
        return new ArrayList<>(database.values());
    }

    @Override
    public Payment update(Payment entity) {
        if (entity == null || entity.getPaymentId() <= 0) {
            return null;
        }
        database.put(entity.getPaymentId(), entity);
        return entity;
    }

    @Override
    public void deleteById(int id) {
        database.remove(id);
    }

    @Override
    public List<Payment> findByBookingId(int bookingId) {
        if (bookingId <= 0) {
            return List.of();
        }
        return database.values().stream()
                .filter(p -> p.getBooking() != null && p.getBooking().getBookingId() == bookingId)
                .sorted((a, b) -> {
                    int cmp = b.getPaymentDate().compareTo(a.getPaymentDate());
                    return cmp != 0 ? cmp : Integer.compare(b.getPaymentId(), a.getPaymentId());
                })
                .collect(Collectors.toList());
    }

    @Override
    public List<Payment> findByStatus(PaymentTransactionStatus status) {
        if (status == null) {
            return List.of();
        }
        return database.values().stream()
                .filter(p -> p.getStatus() == status)
                .sorted((a, b) -> Integer.compare(b.getPaymentId(), a.getPaymentId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Payment> findByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        if (startDate == null || endDate == null) {
            return List.of();
        }
        return database.values().stream()
                .filter(p -> p.getPaymentDate() != null
                        && !p.getPaymentDate().isBefore(startDate)
                        && !p.getPaymentDate().isAfter(endDate))
                .sorted((a, b) -> b.getPaymentDate().compareTo(a.getPaymentDate()))
                .collect(Collectors.toList());
    }

    @Override
    public Payment findByTransactionReference(String transactionReference) {
        if (transactionReference == null || transactionReference.trim().isEmpty()) {
            return null;
        }
        String trimmed = transactionReference.trim();
        return database.values().stream()
                .filter(p -> p.getTransactionReference() != null && p.getTransactionReference().equals(trimmed))
                .findFirst()
                .orElse(null);
    }

    @Override
    public boolean existsByBookingId(int bookingId) {
        return !findByBookingId(bookingId).isEmpty();
    }

    @Override
    public void savePaymentAndUpdateInvoice(Payment payment, Invoice invoice) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null.");
        }
        // Snapshot invoice state prior to the payment settlement apply call
        Invoice existingInDb = (invoice != null && invoiceDAO != null) ? invoiceDAO.findById(invoice.getInvoiceId()) : null;
        BigDecimal priorPaidAmount = invoice != null
                ? invoice.getPaidAmount().subtract(payment.getAmount()) : null;
        PaymentStatus priorStatus = derivePriorStatus(invoice, priorPaidAmount);

        try {
            if (failNextTransaction) {
                failNextTransaction = false;
                throw new RuntimeException("Simulated Payment transaction failure.");
            }
            if (invoice != null && invoiceDAO != null) {
                invoiceDAO.update(invoice);
            }
            save(payment);
        } catch (RuntimeException e) {
            if (payment.getPaymentId() > 0) {
                database.remove(payment.getPaymentId());
            }
            if (invoice != null && priorPaidAmount != null && priorPaidAmount.compareTo(BigDecimal.ZERO) >= 0) {
                invoice.reconcileSettlement(priorPaidAmount, priorStatus == PaymentStatus.REFUNDED);
                if (existingInDb != null && invoiceDAO != null) {
                    databaseRollbackInvoice(existingInDb, priorPaidAmount, priorStatus);
                }
            }
            throw e;
        }
    }

    @Override
    public Payment updatePaymentAndUpdateInvoice(Payment payment, Invoice invoice) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null.");
        }
        BigDecimal priorPaidAmount = invoice != null
                ? invoice.getPaidAmount().subtract(payment.getAmount()) : null;
        PaymentStatus priorStatus = derivePriorStatus(invoice, priorPaidAmount);

        try {
            if (failNextTransaction) {
                failNextTransaction = false;
                throw new RuntimeException("Simulated Payment confirmation transaction failure.");
            }
            if (invoice != null && invoiceDAO != null) {
                invoiceDAO.update(invoice);
            }
            return update(payment);
        } catch (RuntimeException e) {
            payment.setStatus(PaymentTransactionStatus.PENDING);
            if (payment.getPaymentId() > 0) {
                database.put(payment.getPaymentId(), payment);
            }
            if (invoice != null && priorPaidAmount != null && priorPaidAmount.compareTo(BigDecimal.ZERO) >= 0) {
                invoice.reconcileSettlement(priorPaidAmount, priorStatus == PaymentStatus.REFUNDED);
            }
            throw e;
        }
    }

    private void databaseRollbackInvoice(Invoice existing, BigDecimal priorPaid, PaymentStatus priorStatus) {
        existing.reconcileSettlement(priorPaid, priorStatus == PaymentStatus.REFUNDED);
    }

    private PaymentStatus derivePriorStatus(Invoice invoice, BigDecimal priorPaidAmount) {
        if (invoice == null || priorPaidAmount == null || priorPaidAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return PaymentStatus.PENDING;
        }
        if (priorPaidAmount.compareTo(invoice.getTotalAmount()) >= 0) {
            return PaymentStatus.PAID;
        }
        return PaymentStatus.PARTIALLY_PAID;
    }
}
