package com.hotel.service;

import com.hotel.Idao.IGuestDAO;
import com.hotel.Idao.IStayDAO;
import com.hotel.model.Guest;

import java.util.List;
import java.util.Objects;

public class GuestService {

    private final IGuestDAO guestDAO;
    private final IStayDAO stayDAO;

    public GuestService(IGuestDAO guestDAO, IStayDAO stayDAO) {
        this.guestDAO = Objects.requireNonNull(guestDAO, "guestDAO cannot be null.");
        this.stayDAO = Objects.requireNonNull(stayDAO, "stayDAO cannot be null.");
    }

    // ================= CRUD Operations =================

    public void createGuest(Guest guest) {
        if (guest == null) {
            throw new IllegalArgumentException("Guest cannot be null.");
        }
        validateGuest(guest);

        if (guest.getNationalId() != null && !guest.getNationalId().trim().isEmpty()) {
            String trimmedNationalId = guest.getNationalId().trim();
            if (guestDAO.existsByNationalId(trimmedNationalId, 0)) {
                throw new IllegalStateException("Guest with national ID '" + trimmedNationalId + "' already exists.");
            }
            guest.setNationalId(trimmedNationalId);
        }

        if (guest.getEmail() != null && !guest.getEmail().trim().isEmpty()) {
            String trimmedEmail = guest.getEmail().trim();
            if (guestDAO.existsByEmail(trimmedEmail, 0)) {
                throw new IllegalStateException("Guest with email '" + trimmedEmail + "' already exists.");
            }
            guest.setEmail(trimmedEmail);
        }

        if (guest.getPhone() != null && !guest.getPhone().trim().isEmpty()) {
            String trimmedPhone = guest.getPhone().trim();
            if (guestDAO.existsByPhone(trimmedPhone, 0)) {
                throw new IllegalStateException("Guest with phone '" + trimmedPhone + "' already exists.");
            }
            guest.setPhone(trimmedPhone);
        }

        if (guest.getFirstName() != null) {
            guest.setFirstName(guest.getFirstName().trim());
        }
        if (guest.getLastName() != null) {
            guest.setLastName(guest.getLastName().trim());
        }
        if (guest.getNationality() != null) {
            guest.setNationality(guest.getNationality().trim());
        }
        if (guest.getAddress() != null) {
            guest.setAddress(guest.getAddress().trim());
        }

        guestDAO.save(guest);
    }

    public Guest getGuestById(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Guest ID must be positive.");
        }
        return guestDAO.findById(id);
    }

    public Guest getGuestByNationalId(String nationalId) {
        if (nationalId == null || nationalId.trim().isEmpty()) {
            return null;
        }
        return guestDAO.findByNationalId(nationalId.trim());
    }

    public Guest getGuestByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        return guestDAO.findByEmail(email.trim());
    }

    public Guest getGuestByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return null;
        }
        return guestDAO.findByPhone(phone.trim());
    }

    public List<Guest> getAllGuests() {
        return guestDAO.findAll();
    }

    public Guest updateGuest(Guest guest) {
        if (guest == null) {
            throw new IllegalArgumentException("Guest cannot be null.");
        }
        if (guest.getGuestId() <= 0) {
            throw new IllegalArgumentException("Guest ID must be positive.");
        }
        validateGuest(guest);

        Guest existing = guestDAO.findById(guest.getGuestId());
        if (existing == null) {
            throw new IllegalArgumentException("Guest not found with ID: " + guest.getGuestId());
        }

        if (guest.getNationalId() != null && !guest.getNationalId().trim().isEmpty()) {
            String trimmedNationalId = guest.getNationalId().trim();
            if (guestDAO.existsByNationalId(trimmedNationalId, existing.getGuestId())) {
                throw new IllegalStateException("Guest with national ID '" + trimmedNationalId + "' already exists.");
            }
            existing.setNationalId(trimmedNationalId);
        } else {
            existing.setNationalId(null);
        }

        if (guest.getEmail() != null && !guest.getEmail().trim().isEmpty()) {
            String trimmedEmail = guest.getEmail().trim();
            if (guestDAO.existsByEmail(trimmedEmail, existing.getGuestId())) {
                throw new IllegalStateException("Guest with email '" + trimmedEmail + "' already exists.");
            }
            existing.setEmail(trimmedEmail);
        } else {
            existing.setEmail(null);
        }

        if (guest.getPhone() != null && !guest.getPhone().trim().isEmpty()) {
            String trimmedPhone = guest.getPhone().trim();
            if (guestDAO.existsByPhone(trimmedPhone, existing.getGuestId())) {
                throw new IllegalStateException("Guest with phone '" + trimmedPhone + "' already exists.");
            }
            existing.setPhone(trimmedPhone);
        } else {
            existing.setPhone(null);
        }

        existing.setFirstName(guest.getFirstName() != null ? guest.getFirstName().trim() : null);
        existing.setLastName(guest.getLastName() != null ? guest.getLastName().trim() : null);
        existing.setDateOfBirth(guest.getDateOfBirth());
        existing.setNationality(guest.getNationality() != null ? guest.getNationality().trim() : null);
        existing.setAddress(guest.getAddress() != null ? guest.getAddress().trim() : null);

        // Booking associations are preserved intact
        return guestDAO.update(existing);
    }

    public void deleteGuest(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Guest ID must be positive.");
        }

        Guest existing = guestDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Guest not found with ID: " + id);
        }

        // Guest with any booking history MUST NOT be deleted
        if (guestDAO.hasBookingHistory(id)) {
            throw new IllegalStateException("Cannot delete Guest ID " + id + " because they have associated booking history.");
        }

        // Guest with any historical stay records MUST NOT be deleted
        if (stayDAO.existsByGuestId(id)) {
            throw new IllegalStateException("Cannot delete Guest ID " + id + " because they have associated stay history.");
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
