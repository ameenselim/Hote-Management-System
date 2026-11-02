package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.model.*;
import com.hotel.model.enums.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class BookingService {

    private final IBookingDAO bookingDAO;

    public BookingService(IBookingDAO bookingDAO) {
        this.bookingDAO = bookingDAO;
    }

    // ================= CRUD =================

    public void createBooking(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        wireRelationships(booking);
        validateBooking(booking);
        ensureRoomsAvailable(booking);
        booking.setTotalAmount(calculateTotal(booking));
        bookingDAO.save(booking);
    }

    public Booking getBookingById(int id) {
        return bookingDAO.findById(id);
    }

    public List<Booking> getAllBookings() {
        return bookingDAO.findAll();
    }

    public Booking updateBooking(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        ensureModifiable(booking);
        wireRelationships(booking);
        validateBooking(booking);
        ensureRoomsAvailable(booking);
        booking.setTotalAmount(calculateTotal(booking));
        return bookingDAO.update(booking);
    }

    public void deleteBooking(int id) {
        Booking existing = bookingDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Booking not found with ID: " + id);
        }
        bookingDAO.deleteById(id);
    }

    // ================= Business Logic =================

    public BigDecimal calculateTotal(Booking booking) {
        if (booking == null || booking.getCheckInDate() == null || booking.getCheckOutDate() == null) {
            return BigDecimal.ZERO;
        }

        long nights = ChronoUnit.DAYS.between(booking.getCheckInDate(), booking.getCheckOutDate());
        if (nights <= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal total = BigDecimal.ZERO;

        // سعر الغرف × عدد الليالي
        if (booking.getBookingRooms() != null) {
            for (BookingRoom room : booking.getBookingRooms()) {
                if (room.getRoomRate() != null) {
                    total = total.add(room.getRoomRate().multiply(BigDecimal.valueOf(nights)));
                }
            }
        }

        // أسعار الباقات
        if (booking.getBookingPackages() != null) {
            for (BookingPackage bp : booking.getBookingPackages()) {
                if (bp.getPackagePrice() != null) {
                    total = total.add(bp.getPackagePrice());
                }
            }
        }

        // أسعار الخدمات
        if (booking.getBookingServices() != null) {
            for (com.hotel.model.BookingService bs : booking.getBookingServices()) {
                if (bs.getUnitPrice() != null && bs.getQuantity() > 0) {
                    total = total.add(bs.getUnitPrice().multiply(BigDecimal.valueOf(bs.getQuantity())));
                }
            }
        }

        return total.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public void addGuest(Booking booking, Guest guest) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (guest == null) {
            throw new IllegalArgumentException("Guest cannot be null.");
        }
        ensureModifiable(booking);

        boolean alreadyAdded = booking.getBookingGuests().stream()
                .anyMatch(bg -> bg.getGuest() != null && bg.getGuest().getId() == guest.getId());
        if (alreadyAdded) {
            throw new IllegalStateException("Guest already added to this booking.");
        }

        int capacity = booking.getBookingRooms().stream()
                .filter(br -> br.getRoom() != null)
                .mapToInt(br -> br.getRoom().getCapacity())
                .sum();

        if (booking.getBookingGuests().size() >= capacity) {
            throw new IllegalStateException("Rooms capacity exceeded.");
        }

        if (booking.getNumberOfGuests() > 0 && booking.getBookingGuests().size() >= booking.getNumberOfGuests()) {
            throw new IllegalStateException("Number of guests exceeded.");
        }

        BookingGuest bg = new BookingGuest(guest, "GUEST");
        bg.setBooking(booking);
        booking.getBookingGuests().add(bg);

        // Only update database if booking has already been persisted
        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void addRoom(Booking booking, Room room) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        ensureModifiable(booking);

        boolean alreadyAdded = booking.getBookingRooms().stream()
                .anyMatch(br -> br.getRoom() != null && br.getRoom().getRoomId() == room.getRoomId());
        if (alreadyAdded) {
            throw new IllegalStateException("Room already added to this booking.");
        }

        // نتحقق من التوفر إذا كانت التواريخ محددة
        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null && isRoomBooked(room.getRoomId(), booking)) {
            throw new IllegalStateException("Room is not available during this period.");
        }

        BookingRoom br = new BookingRoom(room, room.getPrice());
        br.setBooking(booking);
        booking.getBookingRooms().add(br);

        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null) {
            booking.setTotalAmount(calculateTotal(booking));
        }

        // Only update database if booking has already been persisted
        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void addPackage(Booking booking, com.hotel.model.Package hotelPackage) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (hotelPackage == null) {
            throw new IllegalArgumentException("Package cannot be null.");
        }
        ensureModifiable(booking);

        BookingPackage bp = new BookingPackage();
        bp.setBooking(booking);
        bp.setPackageEntity(hotelPackage);
        bp.setPackagePrice(hotelPackage.getPrice());
        booking.getBookingPackages().add(bp);

        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null) {
            booking.setTotalAmount(calculateTotal(booking));
        }

        // Only update database if booking has already been persisted
        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void addService(Booking booking, com.hotel.model.Service service, int quantity) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (service == null) {
            throw new IllegalArgumentException("Service cannot be null.");
        }
        ensureModifiable(booking);

        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }

        com.hotel.model.BookingService bs = new com.hotel.model.BookingService();
        bs.setBooking(booking);
        bs.setService(service);
        bs.setQuantity(quantity);
        bs.setUnitPrice(service.getPrice());
        bs.setServiceDate(LocalDate.now());
        booking.getBookingServices().add(bs);

        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null) {
            booking.setTotalAmount(calculateTotal(booking));
        }

        // Only update database if booking has already been persisted
        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void confirm(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (booking.getBookingStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Only pending bookings can be confirmed.");
        }

        validateBooking(booking);
        ensureRoomsAvailable(booking);

        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setTotalAmount(calculateTotal(booking));

        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public BigDecimal cancel(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (booking.getBookingStatus() == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking is already cancelled.");
        }
        if (booking.getBookingStatus() == BookingStatus.COMPLETED) {
            throw new IllegalStateException("Completed booking cannot be cancelled.");
        }

        BigDecimal cancelledAmount = booking.getTotalAmount();
        booking.setBookingStatus(BookingStatus.CANCELLED);

        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
        return cancelledAmount;
    }

    // ================= Availability =================

    public boolean hasConflicts(Booking booking) {
        if (booking == null || booking.getBookingRooms() == null) {
            return false;
        }
        return booking.getBookingRooms().stream()
                .filter(br -> br.getRoom() != null)
                .anyMatch(br -> isRoomBooked(br.getRoom().getRoomId(), booking));
    }

    /** يرمي exception لو أي غرفة في الحجز محجوزة في نفس الفترة */
    private void ensureRoomsAvailable(Booking booking) {
        if (booking.getBookingRooms() != null) {
            for (BookingRoom br : booking.getBookingRooms()) {
                if (br.getRoom() != null && isRoomBooked(br.getRoom().getRoomId(), booking)) {
                    throw new IllegalStateException(
                            "Room " + br.getRoom().getRoomId()
                                    + " is already booked during this period.");
                }
            }
        }
    }

    /** الفحص بيتم في الداتا بيز مش في الذاكرة */
    private boolean isRoomBooked(int roomId, Booking booking) {
        return bookingDAO.existsOverlap(
                roomId,
                booking.getCheckInDate(),
                booking.getCheckOutDate(),
                booking.getBookingId());
    }

    // ================= Validation =================

    private void validateBooking(Booking booking) {
        if (booking.getBookingReference() == null || booking.getBookingReference().trim().isEmpty()) {
            throw new IllegalArgumentException("Booking reference is required.");
        }
        if (booking.getCheckInDate() == null || booking.getCheckOutDate() == null) {
            throw new IllegalArgumentException("Check-in and check-out dates are required.");
        }
        if (!booking.getCheckInDate().isBefore(booking.getCheckOutDate())) {
            throw new IllegalArgumentException("Check-in date must be before check-out date.");
        }
        // التحقق من أن تاريخ الوصول ليس في الماضي للحجوزات الجديدة أو قيد الانتظار
        if ((booking.getBookingId() == 0 || booking.getBookingStatus() == BookingStatus.PENDING)
                && booking.getCheckInDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past.");
        }
        if (booking.getNumberOfGuests() <= 0) {
            throw new IllegalArgumentException("Number of guests must be greater than zero.");
        }
        if (booking.getBookingRooms() == null || booking.getBookingRooms().isEmpty()) {
            throw new IllegalArgumentException("Booking must contain at least one room.");
        }

        // منع تكرار الغرفة داخل نفس الحجز
        long distinctRooms = booking.getBookingRooms().stream()
                .filter(br -> br.getRoom() != null)
                .map(br -> br.getRoom().getRoomId())
                .distinct()
                .count();
        if (distinctRooms < booking.getBookingRooms().size()) {
            throw new IllegalArgumentException("Duplicate rooms found in booking.");
        }

        // التحقق من سعة الغرف مقابل عدد النزلاء
        int totalCapacity = booking.getBookingRooms().stream()
                .filter(br -> br.getRoom() != null)
                .mapToInt(br -> br.getRoom().getCapacity())
                .sum();
        if (booking.getNumberOfGuests() > totalCapacity) {
            throw new IllegalArgumentException("Number of guests exceeds total room capacity.");
        }
    }

    private void ensureModifiable(Booking booking) {
        BookingStatus s = booking.getBookingStatus();
        if (s == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking can no longer be modified.");
        }
        if (s == BookingStatus.COMPLETED) {
            throw new IllegalStateException("Completed booking can no longer be modified.");
        }
    }

    private void wireRelationships(Booking booking) {
        if (booking.getBookingRooms() != null) {
            for (BookingRoom br : booking.getBookingRooms()) {
                if (br.getBooking() == null) {
                    br.setBooking(booking);
                }
            }
        }
        if (booking.getBookingPackages() != null) {
            for (BookingPackage bp : booking.getBookingPackages()) {
                if (bp.getBooking() == null) {
                    bp.setBooking(booking);
                }
            }
        }
        if (booking.getBookingServices() != null) {
            for (com.hotel.model.BookingService bs : booking.getBookingServices()) {
                if (bs.getBooking() == null) {
                    bs.setBooking(booking);
                }
            }
        }
        if (booking.getBookingGuests() != null) {
            for (BookingGuest bg : booking.getBookingGuests()) {
                if (bg.getBooking() == null) {
                    bg.setBooking(booking);
                }
            }
        }
    }
}