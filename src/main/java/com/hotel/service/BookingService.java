package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.Idao.IInvoiceDAO;
import com.hotel.Idao.IPaymentDAO;
import com.hotel.Idao.IStayDAO;
import com.hotel.model.*;
import com.hotel.model.Package;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.RoomStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class BookingService {

    private final IBookingDAO bookingDAO;
    private final IGenericDAO<Room> roomDAO;
    private final IGenericDAO<Package> packageDAO;
    private final IGenericDAO<Service> serviceDAO;
    private final IPaymentDAO paymentDAO;
    private final IInvoiceDAO invoiceDAO;
    private final IStayDAO stayDAO;

    public BookingService(IBookingDAO bookingDAO,
                          IGenericDAO<Room> roomDAO,
                          IGenericDAO<Package> packageDAO,
                          IGenericDAO<Service> serviceDAO,
                          IPaymentDAO paymentDAO,
                          IInvoiceDAO invoiceDAO,
                          IStayDAO stayDAO) {
        this.bookingDAO = Objects.requireNonNull(bookingDAO, "bookingDAO cannot be null.");
        this.roomDAO = Objects.requireNonNull(roomDAO, "roomDAO cannot be null.");
        this.packageDAO = Objects.requireNonNull(packageDAO, "packageDAO cannot be null.");
        this.serviceDAO = Objects.requireNonNull(serviceDAO, "serviceDAO cannot be null.");
        this.paymentDAO = Objects.requireNonNull(paymentDAO, "paymentDAO cannot be null.");
        this.invoiceDAO = Objects.requireNonNull(invoiceDAO, "invoiceDAO cannot be null.");
        this.stayDAO = Objects.requireNonNull(stayDAO, "stayDAO cannot be null.");
    }

    public synchronized void createBooking(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        validateAssociationsNotNull(booking);
        wireRelationships(booking);
        Map<Integer, Room> authoritativeRooms = resolveAuthoritativeRooms(booking);
        validateRoomsAvailableStatus(authoritativeRooms);
        validateBooking(booking, authoritativeRooms);
        ensureRoomsAvailable(booking, authoritativeRooms);
        booking.setTotalAmount(calculateTotal(booking));
        bookingDAO.save(booking);
    }

    public Booking getBookingById(int id) {
        return bookingDAO.findById(id);
    }

    public List<Booking> getAllBookings() {
        return bookingDAO.findAll();
    }

    public synchronized Booking updateBooking(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        ensureModifiable(booking);
        validateAssociationsNotNull(booking);
        wireRelationships(booking);
        Map<Integer, Room> authoritativeRooms = resolveAuthoritativeRooms(booking);
        validateRoomsAvailableStatus(authoritativeRooms);
        validateBooking(booking, authoritativeRooms);
        ensureRoomsAvailable(booking, authoritativeRooms);
        booking.setTotalAmount(calculateTotal(booking));
        return bookingDAO.update(booking);
    }

    public void deleteBooking(int id) {
        Booking existing = bookingDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Booking not found with ID: " + id);
        }
        if (stayDAO.existsByBookingId(id)) {
            throw new IllegalStateException("Cannot delete Booking ID " + id + " because it has historical Stay records.");
        }
        if (invoiceDAO.existsByBookingId(id)) {
            throw new IllegalStateException("Cannot delete Booking ID " + id + " because it has an issued Invoice.");
        }
        if (paymentDAO.existsByBookingId(id)) {
            throw new IllegalStateException("Cannot delete Booking ID " + id + " because it has historical Payment records.");
        }
        bookingDAO.deleteById(id);
    }

    public BigDecimal calculateTotal(Booking booking) {
        if (booking == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        long nights = 0;
        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null) {
            nights = ChronoUnit.DAYS.between(booking.getCheckInDate(), booking.getCheckOutDate());
        }

        BigDecimal roomsTotal = BigDecimal.ZERO;
        if (booking.getBookingRooms() != null && nights > 0) {
            for (BookingRoom br : booking.getBookingRooms()) {
                if (br != null && br.getRoomRate() != null) {
                    BigDecimal roomCost = br.getRoomRate()
                            .multiply(BigDecimal.valueOf(nights));
                    roomsTotal = roomsTotal.add(roomCost);
                }
            }
        }

        BigDecimal packagesTotal = BigDecimal.ZERO;
        if (booking.getBookingPackages() != null) {
            for (BookingPackage bp : booking.getBookingPackages()) {
                if (bp != null && bp.getPackagePrice() != null) {
                    packagesTotal = packagesTotal.add(bp.getPackagePrice());
                }
            }
        }

        BigDecimal servicesTotal = BigDecimal.ZERO;
        if (booking.getBookingServices() != null) {
            for (com.hotel.model.BookingService bs : booking.getBookingServices()) {
                if (bs != null && bs.getUnitPrice() != null) {
                    BigDecimal serviceCost = bs.getUnitPrice()
                            .multiply(BigDecimal.valueOf(bs.getQuantity()));
                    servicesTotal = servicesTotal.add(serviceCost);
                }
            }
        }

        BigDecimal grandTotal = roomsTotal.add(packagesTotal).add(servicesTotal);
        return grandTotal.setScale(2, RoundingMode.HALF_UP);
    }

    // ================= Association Methods =================

    public void addGuest(Booking booking, Guest guest) {
        addGuest(booking, guest, "GUEST");
    }

    public void addGuest(Booking booking, Guest guest, String guestRole) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (guest == null) {
            throw new IllegalArgumentException("Guest cannot be null.");
        }
        ensureModifiable(booking);

        if (booking.getBookingGuests() == null) {
            booking.setBookingGuests(new ArrayList<>());
        }

        boolean alreadyAdded = booking.getBookingGuests().stream()
                .anyMatch(bg -> bg != null && bg.getGuest() != null && bg.getGuest().getId() == guest.getId());
        if (alreadyAdded) {
            throw new IllegalStateException("Guest already added to this booking.");
        }

        // Operation-scoped resolution of authoritative room capacity (M-9)
        // Does NOT require AVAILABLE status because existing bookings can have OCCUPIED rooms
        Map<Integer, Room> authoritativeRooms = resolveAuthoritativeRooms(booking);
        int authoritativeCapacity = authoritativeRooms.values().stream()
                .mapToInt(Room::getCapacity)
                .sum();

        for (BookingGuest existing : booking.getBookingGuests()) {
            if (existing == null || existing.getGuest() == null) {
                throw new IllegalArgumentException("Booking contains an invalid guest association.");
            }
        }

        int resultingGuestCount = booking.getBookingGuests().size() + 1;

        if (resultingGuestCount > authoritativeCapacity) {
            throw new IllegalStateException("Cannot add guest: resulting guest count (" + resultingGuestCount 
                    + ") exceeds authoritative room capacity (" + authoritativeCapacity + ").");
        }

        if (resultingGuestCount > booking.getNumberOfGuests()) {
            throw new IllegalStateException("Cannot add guest: resulting guest count (" + resultingGuestCount 
                    + ") exceeds declared numberOfGuests (" + booking.getNumberOfGuests() + ").");
        }

        String role = (guestRole == null || guestRole.trim().isEmpty()) ? "GUEST" : guestRole.trim();
        BookingGuest bg = new BookingGuest(booking, guest, role);
        booking.getBookingGuests().add(bg);

        // Only update database if booking has already been persisted
        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void updateGuestRole(Booking booking, int guestId, String newRole) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        ensureModifiable(booking);

        BookingGuest bgToUpdate = (booking.getBookingGuests() != null)
                ? booking.getBookingGuests().stream()
                    .filter(bg -> bg != null && bg.getGuest() != null && bg.getGuest().getId() == guestId)
                    .findFirst()
                    .orElse(null)
                : null;

        if (bgToUpdate == null) {
            throw new IllegalArgumentException("Guest with ID " + guestId + " is not associated with this booking.");
        }

        bgToUpdate.updateGuestRole(newRole);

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
        if (room.getRoomId() <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        ensureModifiable(booking);

        // Reject missing or invalid dates before adding room (Fix #3)
        if (booking.getCheckInDate() == null || booking.getCheckOutDate() == null) {
            throw new IllegalArgumentException("Booking must have valid check-in and check-out dates to add a room.");
        }
        if (!booking.getCheckInDate().isBefore(booking.getCheckOutDate())) {
            throw new IllegalArgumentException("Check-in date must be before check-out date.");
        }

        if (booking.getBookingRooms() == null) {
            booking.setBookingRooms(new ArrayList<>());
        }

        boolean alreadyAdded = booking.getBookingRooms().stream()
                .anyMatch(br -> br != null && br.getRoom() != null && br.getRoom().getRoomId() == room.getRoomId());
        if (alreadyAdded) {
            throw new IllegalStateException("Room already added to this booking.");
        }

        // Authoritative room lookup via roomDAO (M-1 & M-4)
        Room persistedRoom = roomDAO.findById(room.getRoomId());
        if (persistedRoom == null) {
            throw new IllegalArgumentException("Room not found in database with ID: " + room.getRoomId());
        }

        // Enforce authoritative RoomStatus AVAILABLE (M-1)
        if (persistedRoom.getRoomStatus() != RoomStatus.AVAILABLE) {
            throw new IllegalStateException("Room is not available (status: " + persistedRoom.getRoomStatus() + ").");
        }

        // Overlap verification with current booking exclusion
        if (isRoomBooked(persistedRoom.getRoomId(), booking)) {
            throw new IllegalStateException("Room is not available during this period.");
        }

        // Snapshot authoritative catalog price (M-4)
        BookingRoom br = new BookingRoom(persistedRoom, persistedRoom.getPrice());
        br.setBooking(booking);
        booking.getBookingRooms().add(br);

        booking.setTotalAmount(calculateTotal(booking));

        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void removeRoom(Booking booking, int roomId) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (booking.getCheckInDate() == null || booking.getCheckOutDate() == null) {
            throw new IllegalArgumentException("Booking must have valid check-in and check-out dates.");
        }
        ensureModifiable(booking);

        // Cannot remove room if booking has already started
        if (!booking.getCheckInDate().isAfter(LocalDate.now())) {
            throw new IllegalStateException("Cannot remove room: booking has already started.");
        }

        // Mandatory 3-day restriction: if check-in is 3 days or less from today, room removal must be rejected
        if (!booking.getCheckInDate().isAfter(LocalDate.now().plusDays(3))) {
            throw new IllegalStateException("Cannot remove room: booking starts in 3 days or less.");
        }

        if (booking.getBookingRooms() == null || booking.getBookingRooms().isEmpty()) {
            throw new IllegalStateException("Booking contains no rooms.");
        }

        // Find the room association
        BookingRoom roomToRemove = booking.getBookingRooms().stream()
                .filter(br -> br != null && br.getRoom() != null && br.getRoom().getRoomId() == roomId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Room with ID " + roomId + " is not associated with this booking."));

        // Prevent removing the last remaining room from a booking
        if (booking.getBookingRooms().size() <= 1) {
            throw new IllegalStateException("Cannot remove the last remaining room from a booking.");
        }

        // Check that remaining rooms have sufficient capacity for current guests using authoritative room entities
        int remainingCapacity = 0;
        for (BookingRoom br : booking.getBookingRooms()) {
            if (br != roomToRemove) {
                if (br == null || br.getRoom() == null || br.getRoom().getRoomId() <= 0) {
                    throw new IllegalArgumentException("Booking contains an invalid or unassociated room.");
                }
                Room persisted = roomDAO.findById(br.getRoom().getRoomId());
                if (persisted == null) {
                    throw new IllegalArgumentException("Room not found with ID: " + br.getRoom().getRoomId());
                }
                remainingCapacity += persisted.getCapacity();
            }
        }

        if (booking.getNumberOfGuests() > remainingCapacity) {
            throw new IllegalStateException("Cannot remove room: remaining rooms capacity (" + remainingCapacity
                    + ") is insufficient for the number of guests (" + booking.getNumberOfGuests() + ").");
        }

        // Remove the association
        booking.getBookingRooms().remove(roomToRemove);
        roomToRemove.setBooking(null);

        // Recalculate total amount
        booking.setTotalAmount(calculateTotal(booking));

        // Persist update if booking is already persisted
        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void addPackage(Booking booking, Package hotelPackage) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (hotelPackage == null) {
            throw new IllegalArgumentException("Package cannot be null.");
        }
        if (hotelPackage.getPackageId() <= 0) {
            throw new IllegalArgumentException("Package ID must be positive.");
        }
        ensureModifiable(booking);

        if (booking.getBookingPackages() == null) {
            booking.setBookingPackages(new ArrayList<>());
        }

        boolean alreadyAdded = booking.getBookingPackages().stream()
                .anyMatch(bp -> bp != null && bp.getPackageEntity() != null && bp.getPackageEntity().getPackageId() == hotelPackage.getPackageId());
        if (alreadyAdded) {
            throw new IllegalStateException("Package already added to this booking.");
        }

        // Authoritative package lookup via packageDAO (M-4)
        Package persistedPackage = packageDAO.findById(hotelPackage.getPackageId());
        if (persistedPackage == null) {
            throw new IllegalArgumentException("Package not found in database with ID: " + hotelPackage.getPackageId());
        }

        // Snapshot authoritative catalog price
        BookingPackage bp = new BookingPackage(booking, persistedPackage, persistedPackage.getPrice());
        booking.getBookingPackages().add(bp);

        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null) {
            booking.setTotalAmount(calculateTotal(booking));
        }

        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void removePackage(Booking booking, int packageId) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        ensureModifiable(booking);

        BookingPackage bpToRemove = (booking.getBookingPackages() != null)
                ? booking.getBookingPackages().stream()
                    .filter(bp -> bp != null && bp.getPackageEntity() != null && bp.getPackageEntity().getPackageId() == packageId)
                    .findFirst()
                    .orElse(null)
                : null;

        if (bpToRemove == null) {
            throw new IllegalArgumentException("Package with ID " + packageId + " is not associated with this booking.");
        }

        booking.getBookingPackages().remove(bpToRemove);
        bpToRemove.setBooking(null);

        booking.setTotalAmount(calculateTotal(booking));

        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void addService(Booking booking, Service service, int quantity) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (booking.getCheckInDate() == null) {
            throw new IllegalArgumentException("Service date must be provided when booking check-in date is not set.");
        }
        addService(booking, service, quantity, booking.getCheckInDate());
    }

    public void addService(Booking booking, Service service, int quantity, LocalDate serviceDate) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (service == null) {
            throw new IllegalArgumentException("Service cannot be null.");
        }
        if (service.getServiceId() <= 0) {
            throw new IllegalArgumentException("Service ID must be positive.");
        }
        if (serviceDate == null) {
            throw new IllegalArgumentException("Service date cannot be null.");
        }
        ensureModifiable(booking);

        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }

        // Validate serviceDate within stay period: checkInDate <= serviceDate < checkOutDate (M-3)
        if (booking.getCheckInDate() == null || booking.getCheckOutDate() == null) {
                throw new IllegalArgumentException(
                        "Booking check-in and check-out dates are required."
                );
            }

        if (serviceDate.isBefore(booking.getCheckInDate())
                || !serviceDate.isBefore(booking.getCheckOutDate())) {
            throw new IllegalArgumentException(
                    "Service date must be within the booking stay period."
            );
        }

        // Authoritative service lookup via serviceDAO (M-4)
        Service persistedService = serviceDAO.findById(service.getServiceId());
        if (persistedService == null) {
            throw new IllegalArgumentException("Service not found in database with ID: " + service.getServiceId());
        }

        if (booking.getBookingServices() == null) {
            booking.setBookingServices(new ArrayList<>());
        }

        // Independent association record with snapshot authoritative price (M-3, M-4)
        com.hotel.model.BookingService bs = new com.hotel.model.BookingService(
                booking, persistedService, quantity, persistedService.getPrice(), serviceDate);
        booking.getBookingServices().add(bs);

        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null) {
            booking.setTotalAmount(calculateTotal(booking));
        }

        if (booking.getBookingId() > 0) {
            Booking updated = bookingDAO.update(booking);
            if (updated != null && updated.getBookingServices() != null
                    && updated.getBookingServices().size() == booking.getBookingServices().size()) {
                for (int i = 0; i < booking.getBookingServices().size(); i++) {
                    com.hotel.model.BookingService localBs = booking.getBookingServices().get(i);
                    com.hotel.model.BookingService mergedBs = updated.getBookingServices().get(i);
                    if (localBs != null && mergedBs != null
                            && localBs.getBookingServiceId() <= 0 && mergedBs.getBookingServiceId() > 0) {
                        localBs.setBookingServiceId(mergedBs.getBookingServiceId());
                    }
                }
            }
        }
    }

    public void updateServiceQuantity(Booking booking, int bookingServiceId, int newQuantity) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        ensureModifiable(booking);

        if (bookingServiceId <= 0) {
            throw new IllegalArgumentException("BookingService ID must be positive.");
        }

        if (newQuantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }

        com.hotel.model.BookingService bsToUpdate = (booking.getBookingServices() != null)
                ? booking.getBookingServices().stream()
                    .filter(bs -> bs != null && bs.getBookingServiceId() == bookingServiceId)
                    .findFirst()
                    .orElse(null)
                : null;

        if (bsToUpdate == null) {
            throw new IllegalArgumentException("Booked service entry with ID " + bookingServiceId + " is not associated with this booking.");
        }

        validateBookedServiceOwnership(booking, bsToUpdate, bookingServiceId);

        bsToUpdate.updateQuantity(newQuantity);

        booking.setTotalAmount(calculateTotal(booking));

        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    public void removeService(Booking booking, int bookingServiceId) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        ensureModifiable(booking);

        if (bookingServiceId <= 0) {
            throw new IllegalArgumentException("BookingService ID must be positive.");
        }

        com.hotel.model.BookingService bsToRemove = (booking.getBookingServices() != null)
                ? booking.getBookingServices().stream()
                    .filter(bs -> bs != null && bs.getBookingServiceId() == bookingServiceId)
                    .findFirst()
                    .orElse(null)
                : null;

        if (bsToRemove == null) {
            throw new IllegalArgumentException("Booked service entry with ID " + bookingServiceId + " is not associated with this booking.");
        }

        validateBookedServiceOwnership(booking, bsToRemove, bookingServiceId);

        booking.getBookingServices().remove(bsToRemove);
        bsToRemove.setBooking(null);

        booking.setTotalAmount(calculateTotal(booking));

        if (booking.getBookingId() > 0) {
            bookingDAO.update(booking);
        }
    }

    private void validateBookedServiceOwnership(Booking booking,
                                                com.hotel.model.BookingService entry,
                                                int bookingServiceId) {
        Booking owner = entry.getBooking();
        if (owner == null) {
            throw new IllegalArgumentException("Booked service entry with ID " + bookingServiceId
                    + " does not belong to this booking.");
        }
        if (booking.getBookingId() > 0 || owner.getBookingId() > 0) {
            if (booking.getBookingId() <= 0 || owner.getBookingId() != booking.getBookingId()) {
                throw new IllegalArgumentException("Booked service entry with ID " + bookingServiceId
                        + " does not belong to this booking.");
            }
        } else if (owner != booking) {
            throw new IllegalArgumentException("Booked service entry with ID " + bookingServiceId
                    + " does not belong to this booking.");
        }
    }

    public synchronized void confirm(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (booking.getBookingStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Only pending bookings can be confirmed.");
        }

        validateAssociationsNotNull(booking);
        wireRelationships(booking);
        Map<Integer, Room> authoritativeRooms = resolveAuthoritativeRooms(booking);
        validateRoomsAvailableStatus(authoritativeRooms);
        validateBooking(booking, authoritativeRooms);
        ensureRoomsAvailable(booking, authoritativeRooms);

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
                .filter(br -> br != null && br.getRoom() != null)
                .anyMatch(br -> isRoomBooked(br.getRoom().getRoomId(), booking));
    }

    /**
     * Resolves authoritative room entities for the current operation scope,
     * rejects duplicates, null/invalid associations, and unpersisted rooms,
     * and points in-memory references to persisted entities.
     * Note: This does NOT enforce RoomStatus.AVAILABLE so that operations like
     * addGuest() on existing confirmed bookings can resolve capacity for OCCUPIED rooms.
     */
    private Map<Integer, Room> resolveAuthoritativeRooms(Booking booking) {
        if (booking.getBookingRooms() == null || booking.getBookingRooms().isEmpty()) {
            throw new IllegalArgumentException("Booking must contain at least one room.");
        }

        Map<Integer, Room> resolved = new HashMap<>();
        Set<Integer> seenRoomIds = new HashSet<>();

        for (BookingRoom br : booking.getBookingRooms()) {
            if (br == null || br.getRoom() == null || br.getRoom().getRoomId() <= 0) {
                throw new IllegalArgumentException("Booking contains an invalid or unassociated room.");
            }

            int roomId = br.getRoom().getRoomId();
            if (!seenRoomIds.add(roomId)) {
                throw new IllegalArgumentException("Duplicate rooms found in booking: room ID " + roomId);
            }

            Room persisted = roomDAO.findById(roomId);
            if (persisted == null) {
                throw new IllegalArgumentException("Room not found in database with ID: " + roomId);
            }

            br.setRoom(persisted);
            resolved.put(roomId, persisted);
        }

        return resolved;
    }

    /**
     * Validates that all rooms in the given authoritative map have RoomStatus.AVAILABLE.
     * Enforced strictly during addRoom, createBooking, updateBooking, and confirm.
     */
    private void validateRoomsAvailableStatus(Map<Integer, Room> authoritativeRooms) {
        if (authoritativeRooms != null) {
            for (Room room : authoritativeRooms.values()) {
                if (room.getRoomStatus() != RoomStatus.AVAILABLE) {
                    throw new IllegalStateException("Room " + room.getRoomNumber() 
                            + " is not available (status: " + room.getRoomStatus() + ").");
                }
            }
        }
    }

    /**
     * Reuses already-resolved authoritative rooms to verify overlap in database without duplicate DAO calls.
     */
    private void ensureRoomsAvailable(Booking booking, Map<Integer, Room> authoritativeRooms) {
        if (authoritativeRooms != null) {
            for (Integer roomId : authoritativeRooms.keySet()) {
                if (isRoomBooked(roomId, booking)) {
                    throw new IllegalStateException("Room " + roomId + " is already booked during this period.");
                }
            }
        }
    }

    /** Overlap check excludes current booking ID (M-1) */
    private boolean isRoomBooked(int roomId, Booking booking) {
        return bookingDAO.existsOverlap(
                roomId,
                booking.getCheckInDate(),
                booking.getCheckOutDate(),
                booking.getBookingId());
    }

    // ================= Validation =================

    private void validateBooking(Booking booking, Map<Integer, Room> authoritativeRooms) {
        if (booking.getBookingReference() == null || booking.getBookingReference().trim().isEmpty()) {
            throw new IllegalArgumentException("Booking reference is required.");
        }
        String trimmedReference = booking.getBookingReference().trim();
        if (bookingDAO.existsByBookingReference(trimmedReference, booking.getBookingId())) {
            throw new IllegalStateException("Booking reference '" + trimmedReference + "' already exists.");
        }
        booking.setBookingReference(trimmedReference);
        if (booking.getCheckInDate() == null || booking.getCheckOutDate() == null) {
            throw new IllegalArgumentException("Check-in and check-out dates are required.");
        }
        if (!booking.getCheckInDate().isBefore(booking.getCheckOutDate())) {
            throw new IllegalArgumentException("Check-in date must be before check-out date.");
        }
        if ((booking.getBookingId() == 0 || booking.getBookingStatus() == BookingStatus.PENDING)
                && booking.getCheckInDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past.");
        }

        // M-9 Condition 1: numberOfGuests > 0
        if (booking.getNumberOfGuests() <= 0) {
            throw new IllegalArgumentException("Number of guests must be greater than zero.");
        }

        // M-9 Condition 2: registeredGuests <= numberOfGuests
        int registeredGuests = (booking.getBookingGuests() != null) ? booking.getBookingGuests().size() : 0;
        if (registeredGuests > booking.getNumberOfGuests()) {
            throw new IllegalArgumentException("Registered guests (" + registeredGuests 
                    + ") exceed declared numberOfGuests (" + booking.getNumberOfGuests() + ").");
        }

        // M-9 Condition 3: numberOfGuests <= authoritative total room capacity
        int totalCapacity = authoritativeRooms.values().stream()
                .mapToInt(Room::getCapacity)
                .sum();
        if (booking.getNumberOfGuests() > totalCapacity) {
            throw new IllegalArgumentException("Number of guests exceeds total room capacity.");
        }
    }

    /**
     * Validates that association lists do not contain null elements prior to wiring relationships.
     */
    private void validateAssociationsNotNull(Booking booking) {
        if (booking.getBookingRooms() != null) {
            for (BookingRoom br : booking.getBookingRooms()) {
                if (br == null) {
                    throw new IllegalArgumentException("Booking contains a null BookingRoom entry.");
                }
            }
        }
        if (booking.getBookingPackages() != null) {
            for (BookingPackage bp : booking.getBookingPackages()) {
                if (bp == null) {
                    throw new IllegalArgumentException("Booking contains a null BookingPackage entry.");
                }
            }
        }
        if (booking.getBookingServices() != null) {
            for (com.hotel.model.BookingService bs : booking.getBookingServices()) {
                if (bs == null) {
                    throw new IllegalArgumentException("Booking contains a null BookingService entry.");
                }
            }
        }
        if (booking.getBookingGuests() != null) {
            for (BookingGuest bg : booking.getBookingGuests()) {
                if (bg == null) {
                    throw new IllegalArgumentException("Booking contains a null BookingGuest entry.");
                }
            }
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
                if (br != null && br.getBooking() == null) {
                    br.setBooking(booking);
                }
            }
        }
        if (booking.getBookingPackages() != null) {
            for (BookingPackage bp : booking.getBookingPackages()) {
                if (bp != null && bp.getBooking() == null) {
                    bp.setBooking(booking);
                }
            }
        }
        if (booking.getBookingServices() != null) {
            for (com.hotel.model.BookingService bs : booking.getBookingServices()) {
                if (bs != null && bs.getBooking() == null) {
                    bs.setBooking(booking);
                }
            }
        }
        if (booking.getBookingGuests() != null) {
            for (BookingGuest bg : booking.getBookingGuests()) {
                if (bg != null && bg.getBooking() == null) {
                    bg.setBooking(booking);
                }
            }
        }
    }
}
