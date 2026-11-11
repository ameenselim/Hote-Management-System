package com.hotel.service;

import com.hotel.Idao.IStayDAO;
import com.hotel.model.Invoice;
import com.hotel.model.Stay;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class FakeStayDAO implements IStayDAO {

    private final Map<Integer, Stay> database = new LinkedHashMap<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1);
    private final FakeInvoiceDAO invoiceDAO;
    private boolean failNextTransaction = false;

    public FakeStayDAO() {
        this(null);
    }

    public FakeStayDAO(FakeInvoiceDAO invoiceDAO) {
        this.invoiceDAO = invoiceDAO;
    }

    public void setFailNextTransaction(boolean failNextTransaction) {
        this.failNextTransaction = failNextTransaction;
    }

    @Override
    public void save(Stay entity) {
        if (entity == null) {
            return;
        }
        if (entity.getStayId() <= 0) {
            entity.setStayId(idGenerator.getAndIncrement());
        }
        database.put(entity.getStayId(), entity);
    }

    @Override
    public Stay findById(int id) {
        return database.get(id);
    }

    @Override
    public List<Stay> findAll() {
        return new ArrayList<>(database.values());
    }

    @Override
    public Stay update(Stay entity) {
        if (entity == null || entity.getStayId() <= 0) {
            return null;
        }
        database.put(entity.getStayId(), entity);
        return entity;
    }

    @Override
    public void deleteById(int id) {
        database.remove(id);
    }

    @Override
    public List<Stay> findByBookingId(int bookingId) {
        if (bookingId <= 0) {
            return List.of();
        }
        return database.values().stream()
                .filter(s -> s.getBooking() != null && s.getBooking().getBookingId() == bookingId)
                .sorted(Comparator.comparingInt(Stay::getStayId))
                .collect(Collectors.toList());
    }

    @Override
    public List<Stay> findByRoomId(int roomId) {
        if (roomId <= 0) {
            return List.of();
        }
        return database.values().stream()
                .filter(s -> s.getRoom() != null && s.getRoom().getRoomId() == roomId)
                .sorted((a, b) -> Integer.compare(b.getStayId(), a.getStayId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Stay> findByGuestId(int guestId) {
        if (guestId <= 0) {
            return List.of();
        }
        return database.values().stream()
                .filter(s -> s.getGuest() != null && s.getGuest().getGuestId() == guestId)
                .sorted((a, b) -> Integer.compare(b.getStayId(), a.getStayId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Stay> findActiveStaysByRoomId(int roomId) {
        if (roomId <= 0) {
            return List.of();
        }
        return database.values().stream()
                .filter(s -> s.getRoom() != null && s.getRoom().getRoomId() == roomId && s.isActive())
                .collect(Collectors.toList());
    }

    @Override
    public Stay findActiveStay(int bookingId, int roomId, int guestId) {
        if (bookingId <= 0 || roomId <= 0 || guestId <= 0) {
            return null;
        }
        return database.values().stream()
                .filter(s -> s.getBooking() != null && s.getBooking().getBookingId() == bookingId
                        && s.getRoom() != null && s.getRoom().getRoomId() == roomId
                        && s.getGuest() != null && s.getGuest().getGuestId() == guestId
                        && s.isActive())
                .findFirst()
                .orElse(null);
    }

    @Override
    public boolean hasActiveStay(int bookingId, int roomId, int guestId) {
        return findActiveStay(bookingId, roomId, guestId) != null;
    }

    @Override
    public boolean existsByBookingId(int bookingId) {
        return !findByBookingId(bookingId).isEmpty();
    }

    @Override
    public boolean existsByRoomId(int roomId) {
        return !findByRoomId(roomId).isEmpty();
    }

    @Override
    public boolean existsByGuestId(int guestId) {
        return !findByGuestId(guestId).isEmpty();
    }

    @Override
    public Invoice checkOutStayAndGenerateInvoice(Stay stay, Invoice invoice) {
        if (stay == null) {
            throw new IllegalArgumentException("Stay cannot be null.");
        }
        LocalDateTime attemptedCheckOut = stay.getActualCheckOut();
        try {
            if (failNextTransaction) {
                failNextTransaction = false;
                throw new RuntimeException("Simulated Stay checkout transaction failure.");
            }
            if (invoice != null) {
                if (invoiceDAO == null) {
                    throw new IllegalStateException("FakeStayDAO requires FakeInvoiceDAO when persisting Invoice.");
                }
                invoiceDAO.save(invoice);
            }
            update(stay);
            return invoice;
        } catch (RuntimeException e) {
            // Rollback stay checkout state if transaction fails
            stay.setActualCheckOut(null);
            if (attemptedCheckOut != null && stay.getStayId() > 0) {
                database.put(stay.getStayId(), stay);
            }
            throw e;
        }
    }
}
