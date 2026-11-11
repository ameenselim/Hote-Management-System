package com.hotel.service;

import com.hotel.Idao.IInvoiceDAO;
import com.hotel.model.Invoice;
import com.hotel.model.enums.PaymentStatus;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class FakeInvoiceDAO implements IInvoiceDAO {

    private final Map<Integer, Invoice> database = new LinkedHashMap<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1);
    private boolean failNextWrite = false;

    public void setFailNextWrite(boolean failNextWrite) {
        this.failNextWrite = failNextWrite;
    }

    @Override
    public void save(Invoice entity) {
        if (entity == null) {
            return;
        }
        if (failNextWrite) {
            failNextWrite = false;
            throw new RuntimeException("Simulated Invoice persistence failure.");
        }
        if (entity.getBooking() != null && existsByBookingId(entity.getBooking().getBookingId())) {
            throw new IllegalStateException("Duplicate invoice for booking ID: " + entity.getBooking().getBookingId());
        }
        if (entity.getInvoiceId() <= 0) {
            entity.setInvoiceId(idGenerator.getAndIncrement());
        }
        database.put(entity.getInvoiceId(), entity);
    }

    @Override
    public Invoice findById(int id) {
        return database.get(id);
    }

    @Override
    public List<Invoice> findAll() {
        return new ArrayList<>(database.values());
    }

    @Override
    public Invoice update(Invoice entity) {
        if (entity == null || entity.getInvoiceId() <= 0) {
            return null;
        }
        if (failNextWrite) {
            failNextWrite = false;
            throw new RuntimeException("Simulated Invoice update failure.");
        }
        database.put(entity.getInvoiceId(), entity);
        return entity;
    }

    @Override
    public void deleteById(int id) {
        database.remove(id);
    }

    @Override
    public Invoice findByBookingId(int bookingId) {
        if (bookingId <= 0) {
            return null;
        }
        return database.values().stream()
                .filter(i -> i.getBooking() != null && i.getBooking().getBookingId() == bookingId)
                .findFirst()
                .orElse(null);
    }

    @Override
    public boolean existsByBookingId(int bookingId) {
        return findByBookingId(bookingId) != null;
    }

    @Override
    public List<Invoice> findByStatus(PaymentStatus status) {
        if (status == null) {
            return List.of();
        }
        return database.values().stream()
                .filter(i -> i.getStatus() == status)
                .sorted((a, b) -> Integer.compare(b.getInvoiceId(), a.getInvoiceId()))
                .collect(Collectors.toList());
    }
}
