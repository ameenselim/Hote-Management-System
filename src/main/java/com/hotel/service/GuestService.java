package com.hotel.service;

import com.hotel.Idao.IGuestDAO;
import com.hotel.dao.GuestDAO;
import com.hotel.model.Booking;
import com.hotel.model.Guest;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class GuestService {

    private final IGuestDAO guestDAO;

    public GuestService() {
        this(new GuestDAO());
    }

    public GuestService(IGuestDAO guestDAO) {
        this.guestDAO = Objects.requireNonNull(guestDAO, "guestDAO cannot be null.");
    }

    // ================= CRUD Operations =================

    public void createGuest(Guest guest) {
        if (guest == null) {
            throw new IllegalArgumentException("Guest cannot be null.");
        }
        validateGuest(guest);

        if (guest.getNationalId() != null && !guest.getNationalId().trim().isEmpty()) {
            Guest existing = guestDAO.findByNationalId(guest.getNationalId().trim());
            if (existing != null) {
                throw new IllegalStateException("Guest with national ID '" + guest.getNationalId() + "' already exists.");
            }
        }

        guestDAO.save(guest);
    }

    public Guest getGuestById(int id) {
        return guestDAO.findById(id);
    }

    public Guest getGuestByNationalId(String nationalId) {
        return guestDAO.findByNationalId(nationalId);
    }

    public Guest getGuestByEmail(String email) {
        return guestDAO.findByEmail(email);
    }

    public Guest getGuestByPhone(String phone) {
        return guestDAO.findByPhone(phone);
    }

    public List<Guest> getAllGuests() {
        return guestDAO.findAll();
    }

    public Guest updateGuest(Guest guest) {
        if (guest == null) {
            throw new IllegalArgumentException("Guest cannot be null.");
        }
        validateGuest(guest);

        Guest existing = guestDAO.findById(guest.getGuestId());
        if (existing == null) {
            throw new IllegalArgumentException("Guest not found with ID: " + guest.getGuestId());
        }

        return guestDAO.update(guest);
    }

    public Guest updateGuestInfo(int guestId, String phone, String email, String address) {
        Guest existing = guestDAO.findById(guestId);
        if (existing == null) {
            throw new IllegalArgumentException("Guest not found with ID: " + guestId);
        }

        existing.updateGuestInfo(phone, email, address);
        return guestDAO.update(existing);
    }

    public List<Booking> getBookingHistory(int guestId) {
        Guest existing = guestDAO.findById(guestId);
        if (existing == null) {
            throw new IllegalArgumentException("Guest not found with ID: " + guestId);
        }
        return existing.getBookingHistory();
    }

    public List<Booking> getCurrentBookings(int guestId) {
        Guest existing = guestDAO.findById(guestId);
        if (existing == null) {
            throw new IllegalArgumentException("Guest not found with ID: " + guestId);
        }
        return existing.getCurrentBookings();
    }

    public void deleteGuest(int id) {
        Guest existing = guestDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Guest not found with ID: " + id);
        }
        guestDAO.deleteById(id);
    }

    // ================= Validations =================

    private void validateGuest(Guest guest) {
        boolean hasName = (guest.getFirstName() != null && !guest.getFirstName().trim().isEmpty())
                || (guest.getLastName() != null && !guest.getLastName().trim().isEmpty());
        if (!hasName) {
            throw new IllegalArgumentException("Guest must have at least a first name or last name.");
        }
    }
}
