package com.hotel.service;

import com.hotel.Idao.IRefundDAO;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.Refund;
import com.hotel.model.enums.PaymentStatus;
import com.hotel.model.enums.PaymentTransactionStatus;
import com.hotel.model.enums.RefundStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class FakeRefundDAO implements IRefundDAO {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final Map<Integer, Refund> database = new LinkedHashMap<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1);
    private final FakePaymentDAO paymentDAO;
    private final FakeInvoiceDAO invoiceDAO;
    private boolean failNextTransaction = false;

    public FakeRefundDAO() {
        this(null, null);
    }

    public FakeRefundDAO(FakePaymentDAO paymentDAO, FakeInvoiceDAO invoiceDAO) {
        this.paymentDAO = paymentDAO;
        this.invoiceDAO = invoiceDAO;
    }

    public void setFailNextTransaction(boolean failNextTransaction) {
        this.failNextTransaction = failNextTransaction;
    }

    @Override
    public void save(Refund entity) {
        if (entity == null) {
            return;
        }
        if (entity.getRefundId() <= 0) {
            entity.setRefundId(idGenerator.getAndIncrement());
        }
        database.put(entity.getRefundId(), entity);
    }

    @Override
    public Refund findById(int id) {
        return database.get(id);
    }

    @Override
    public List<Refund> findAll() {
        return new ArrayList<>(database.values());
    }

    @Override
    public Refund update(Refund entity) {
        if (entity == null || entity.getRefundId() <= 0) {
            return null;
        }
        database.put(entity.getRefundId(), entity);
        return entity;
    }

    @Override
    public void deleteById(int id) {
        database.remove(id);
    }

    @Override
    public List<Refund> findByPaymentId(int paymentId) {
        if (paymentId <= 0) {
            return List.of();
        }
        return database.values().stream()
                .filter(r -> r.getPayment() != null && r.getPayment().getPaymentId() == paymentId)
                .sorted((a, b) -> {
                    int cmp = b.getRefundDate().compareTo(a.getRefundDate());
                    return cmp != 0 ? cmp : Integer.compare(b.getRefundId(), a.getRefundId());
                })
                .collect(Collectors.toList());
    }

    @Override
    public BigDecimal getCumulativeCompletedRefundAmount(int paymentId) {
        if (paymentId <= 0) {
            return ZERO;
        }
        BigDecimal sum = ZERO;
        for (Refund r : database.values()) {
            if (r.getPayment() != null
                    && r.getPayment().getPaymentId() == paymentId
                    && r.getStatus() == RefundStatus.COMPLETED
                    && r.getAmount() != null) {
                sum = sum.add(r.getAmount().setScale(2, RoundingMode.HALF_UP));
            }
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean existsByPaymentId(int paymentId) {
        return !findByPaymentId(paymentId).isEmpty();
    }

    @Override
    public boolean existsByBookingId(int bookingId) {
        if (bookingId <= 0) {
            return false;
        }
        return database.values().stream()
                .anyMatch(r -> r.getPayment() != null
                        && r.getPayment().getBooking() != null
                        && r.getPayment().getBooking().getBookingId() == bookingId);
    }

    @Override
    public void saveRefundUpdatePaymentAndInvoice(Refund refund, Payment payment, Invoice invoice) {
        if (refund == null || payment == null) {
            throw new IllegalArgumentException("Refund and Payment cannot be null.");
        }
        BigDecimal priorCompleted = getCumulativeCompletedRefundAmount(payment.getPaymentId());
        PaymentTransactionStatus priorPaymentStatus = priorCompleted.compareTo(ZERO) > 0
                ? PaymentTransactionStatus.PARTIALLY_REFUNDED
                : PaymentTransactionStatus.PAID;
        BigDecimal priorInvoicePaid = invoice != null
                ? invoice.getPaidAmount().add(refund.getAmount()).setScale(2, RoundingMode.HALF_UP) : null;
        PaymentStatus priorInvoiceStatus = derivePriorInvoiceStatus(invoice, priorInvoicePaid);

        try {
            if (failNextTransaction) {
                failNextTransaction = false;
                throw new RuntimeException("Simulated Refund atomic save failure.");
            }
            if (paymentDAO != null) {
                paymentDAO.update(payment);
            }
            if (invoice != null && invoiceDAO != null) {
                invoiceDAO.update(invoice);
            }
            save(refund);
        } catch (RuntimeException e) {
            if (refund.getRefundId() > 0) {
                database.remove(refund.getRefundId());
            }
            payment.setStatus(priorPaymentStatus);
            if (invoice != null && priorInvoicePaid != null) {
                invoice.reconcileSettlement(priorInvoicePaid, priorCompleted.compareTo(ZERO) > 0);
            }
            throw e;
        }
    }

    @Override
    public Refund updateRefundPaymentAndInvoice(Refund refund, Payment payment, Invoice invoice) {
        if (refund == null || payment == null) {
            throw new IllegalArgumentException("Refund and Payment cannot be null.");
        }
        BigDecimal priorCompleted = getCumulativeCompletedRefundAmount(payment.getPaymentId());
        PaymentTransactionStatus priorPaymentStatus = priorCompleted.compareTo(ZERO) > 0
                ? PaymentTransactionStatus.PARTIALLY_REFUNDED
                : PaymentTransactionStatus.PAID;
        BigDecimal priorInvoicePaid = invoice != null
                ? invoice.getPaidAmount().add(refund.getAmount()).setScale(2, RoundingMode.HALF_UP) : null;
        PaymentStatus priorInvoiceStatus = derivePriorInvoiceStatus(invoice, priorInvoicePaid);

        try {
            if (failNextTransaction) {
                failNextTransaction = false;
                throw new RuntimeException("Simulated Refund atomic update failure.");
            }
            if (paymentDAO != null) {
                paymentDAO.update(payment);
            }
            if (invoice != null && invoiceDAO != null) {
                invoiceDAO.update(invoice);
            }
            return update(refund);
        } catch (RuntimeException e) {
            refund.setStatus(RefundStatus.PENDING);
            if (refund.getRefundId() > 0) {
                database.put(refund.getRefundId(), refund);
            }
            payment.setStatus(priorPaymentStatus);
            if (invoice != null && priorInvoicePaid != null) {
                invoice.reconcileSettlement(priorInvoicePaid, priorCompleted.compareTo(ZERO) > 0);
            }
            throw e;
        }
    }

    private PaymentStatus derivePriorInvoiceStatus(Invoice invoice, BigDecimal priorPaid) {
        if (invoice == null || priorPaid == null) {
            return PaymentStatus.PENDING;
        }
        if (priorPaid.compareTo(invoice.getTotalAmount()) >= 0) {
            return PaymentStatus.PAID;
        }
        if (priorPaid.compareTo(ZERO) > 0) {
            return PaymentStatus.PARTIALLY_PAID;
        }
        return PaymentStatus.PENDING;
    }
}
