package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.Idao.IGuestDAO;
import com.hotel.Idao.IInvoiceDAO;
import com.hotel.Idao.IStayDAO;
import com.hotel.model.Booking;
import com.hotel.model.BookingGuest;
import com.hotel.model.BookingRoom;
import com.hotel.model.Guest;
import com.hotel.model.Invoice;
import com.hotel.model.Room;
import com.hotel.model.Stay;
import com.hotel.model.enums.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Business service for Stay check-in, check-out, and final-checkout Invoice issuance.
 * Uses only existing BookingGuest and BookingRoom relationships and never modifies RoomStatus.
 */
public class StayService {

    private final IStayDAO stayDAO;
    private final IBookingDAO bookingDAO;
    private final IGenericDAO<Room> roomDAO;
    private final IGuestDAO guestDAO;
    private final IInvoiceDAO invoiceDAO;
    private final InvoiceService invoiceService;

    public StayService(IStayDAO stayDAO,
                       IBookingDAO bookingDAO,
                       IGenericDAO<Room> roomDAO,
                       IGuestDAO guestDAO,
                       IInvoiceDAO invoiceDAO,
                       InvoiceService invoiceService) {
        this.stayDAO = Objects.requireNonNull(stayDAO, "stayDAO cannot be null.");
        this.bookingDAO = Objects.requireNonNull(bookingDAO, "bookingDAO cannot be null.");
        this.roomDAO = Objects.requireNonNull(roomDAO, "roomDAO cannot be null.");
        this.guestDAO = Objects.requireNonNull(guestDAO, "guestDAO cannot be null.");
        this.invoiceDAO = Objects.requireNonNull(invoiceDAO, "invoiceDAO cannot be null.");
        this.invoiceService = Objects.requireNonNull(invoiceService, "invoiceService cannot be null.");
    }

    public Stay checkIn(int bookingId, int roomId, int guestId) {
        return checkIn(bookingId, roomId, guestId, LocalDateTime.now());
    }

    /**
     * Checks a guest into a room for a confirmed booking when checkInDate <= today < checkOutDate.
     * Multiple guests from the same Booking may share a room. RoomStatus is never modified.
     */
    public Stay checkIn(int bookingId, int roomId, int guestId, LocalDateTime checkInTime) {
        if (bookingId <= 0) {
            throw new IllegalArgumentException("Booking ID must be positive.");
        }
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        if (guestId <= 0) {
            throw new IllegalArgumentException("Guest ID must be positive.");
        }
        if (checkInTime == null) {
            throw new IllegalArgumentException("Check-in timestamp cannot be null.");
        }

        Booking booking = bookingDAO.findById(bookingId);
        if (booking == null) {
            throw new IllegalArgumentException("Booking not found with ID: " + bookingId);
        }

        Room room = roomDAO.findById(roomId);
        if (room == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }

        Guest guest = guestDAO.findById(guestId);
        if (guest == null) {
            throw new IllegalArgumentException("Guest not found with ID: " + guestId);
        }

        if (invoiceDAO.existsByBookingId(bookingId)) {
            throw new IllegalStateException("Cannot create a new Stay for a Booking whose Invoice has already been issued.");
        }

        if (booking.getBookingStatus() != BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Check-in is only allowed for CONFIRMED bookings (current status: "
                    + booking.getBookingStatus() + ").");
        }

        LocalDate checkInDate = booking.getCheckInDate();
        LocalDate checkOutDate = booking.getCheckOutDate();
        if (checkInDate == null || checkOutDate == null) {
            throw new IllegalStateException("Booking check-in and check-out dates are required.");
        }

        LocalDate today = checkInTime.toLocalDate();
        if (today.isBefore(checkInDate) || !today.isBefore(checkOutDate)) {
            throw new IllegalStateException("Check-in is only allowed when checkInDate <= today < checkOutDate.");
        }

        if (!isRoomInBooking(booking, roomId)) {
            throw new IllegalStateException("Room ID " + roomId + " does not belong to Booking ID " + bookingId + ".");
        }

        if (!isGuestInBooking(booking, guestId)) {
            throw new IllegalStateException("Guest ID " + guestId + " is not registered in Booking ID " + bookingId + ".");
        }

        if (stayDAO.hasActiveStay(bookingId, roomId, guestId)) {
            throw new IllegalStateException("An active Stay already exists for this booking, room, and guest.");
        }

        List<Stay> activeRoomStays = stayDAO.findActiveStaysByRoomId(roomId);
        if (activeRoomStays != null) {
            for (Stay active : activeRoomStays) {
                if (active != null && active.getBooking() != null
                        && active.getBooking().getBookingId() != bookingId) {
                    throw new IllegalStateException("Room ID " + roomId + " currently has an active Stay for another Booking.");
                }
            }
        }

        Stay stay = new Stay(booking, room, guest, checkInTime);
        stayDAO.save(stay);
        return stay;
    }

    public Invoice checkOut(int stayId) {
        return checkOut(stayId, LocalDateTime.now(), BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public Invoice checkOut(int stayId, LocalDateTime checkOutTime) {
        return checkOut(stayId, checkOutTime, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /**
     * Records check-out for a Stay without changing RoomStatus.
     * Issues and returns the Booking Invoice atomically when this check-out completes final Checkout,
     * or returns null if other active Stays still remain for the Booking.
     */
    public Invoice checkOut(int stayId, LocalDateTime checkOutTime, BigDecimal taxes, BigDecimal discounts) {
        if (stayId <= 0) {
            throw new IllegalArgumentException("Stay ID must be positive.");
        }
        if (checkOutTime == null) {
            throw new IllegalArgumentException("Check-out timestamp cannot be null.");
        }

        Stay stay = stayDAO.findById(stayId);
        if (stay == null) {
            throw new IllegalArgumentException("Stay not found with ID: " + stayId);
        }

        if (!stay.isActive()) {
            throw new IllegalStateException("Stay ID " + stayId + " has already been checked out.");
        }

        if (stay.getActualCheckIn() != null && checkOutTime.isBefore(stay.getActualCheckIn())) {
            throw new IllegalArgumentException("Check-out time cannot be before actual check-in time.");
        }

        if (stay.getBooking() == null || stay.getBooking().getBookingId() <= 0) {
            throw new IllegalStateException("Stay is not associated with a valid Booking.");
        }

        int bookingId = stay.getBooking().getBookingId();
        stay.checkOut(checkOutTime);

        List<Stay> bookingStays = stayDAO.findByBookingId(bookingId);
        boolean otherActiveStayExists = bookingStays != null && bookingStays.stream()
                .anyMatch(s -> s != null && s.getStayId() != stayId && s.isActive());

        Invoice invoiceToIssue = null;
        if (!otherActiveStayExists && !invoiceDAO.existsByBookingId(bookingId)) {
            Booking authoritativeBooking = bookingDAO.findById(bookingId);
            if (authoritativeBooking == null) {
                authoritativeBooking = stay.getBooking();
            }
            invoiceToIssue = invoiceService.prepareInvoiceForCheckout(authoritativeBooking, taxes, discounts);
        }

        return stayDAO.checkOutStayAndGenerateInvoice(stay, invoiceToIssue);
    }

    public boolean isBookingFinalCheckedOut(int bookingId) {
        if (bookingId <= 0) {
            throw new IllegalArgumentException("Booking ID must be positive.");
        }
        List<Stay> stays = stayDAO.findByBookingId(bookingId);
        if (stays == null || stays.isEmpty()) {
            return false;
        }
        return stays.stream().noneMatch(s -> s != null && s.isActive());
    }

    public Stay getStayById(int stayId) {
        if (stayId <= 0) {
            throw new IllegalArgumentException("Stay ID must be positive.");
        }
        return stayDAO.findById(stayId);
    }

    public List<Stay> getAllStays() {
        return stayDAO.findAll();
    }

    public List<Stay> getStaysByBookingId(int bookingId) {
        if (bookingId <= 0) {
            throw new IllegalArgumentException("Booking ID must be positive.");
        }
        return stayDAO.findByBookingId(bookingId);
    }

    public List<Stay> getStaysByRoomId(int roomId) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        return stayDAO.findByRoomId(roomId);
    }

    public List<Stay> getStaysByGuestId(int guestId) {
        if (guestId <= 0) {
            throw new IllegalArgumentException("Guest ID must be positive.");
        }
        return stayDAO.findByGuestId(guestId);
    }

    private boolean isRoomInBooking(Booking booking, int roomId) {
        if (booking.getBookingRooms() == null) {
            return false;
        }
        for (BookingRoom br : booking.getBookingRooms()) {
            if (br != null && br.getRoom() != null && br.getRoom().getRoomId() == roomId) {
                return true;
            }
        }
        return false;
    }

    private boolean isGuestInBooking(Booking booking, int guestId) {
        if (booking.getBookingGuests() == null) {
            return false;
        }
        for (BookingGuest bg : booking.getBookingGuests()) {
            if (bg != null && bg.getGuest() != null && bg.getGuest().getGuestId() == guestId) {
                return true;
            }
        }
        return false;
    }
}
