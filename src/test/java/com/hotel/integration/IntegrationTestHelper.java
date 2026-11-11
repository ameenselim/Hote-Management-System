package com.hotel.integration;

import com.hotel.Idao.*;
import com.hotel.dao.*;
import com.hotel.model.*;
import com.hotel.model.Package;
import com.hotel.service.*;
import com.hotel.util.JPAUtil;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared integration testing utility for real database tests against HotelDB.
 * Initializes real DAOs, real Services, provides unique test data identifiers,
 * tracks test-created record IDs, and provides strict, safe cleanup that never touches
 * pre-existing business records.
 */
public class IntegrationTestHelper {

    public static final String TEST_PREFIX = "TEST_INT_";

    // Known pre-existing business IDs that must NEVER be touched under any circumstance
    public static final Set<Integer> PROTECTED_ROOM_IDS = Set.of(1, 2, 3);
    public static final Set<Integer> PROTECTED_BOOKING_IDS = Set.of(2, 9, 12, 46);

    // Trackers for IDs created during test execution
    private final Set<Integer> createdBookingIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdGuestIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdEmployeeIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdUserIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdRoleIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdRoomIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdRoomTypeIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdHotelIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdPackageIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Integer> createdServiceIds = Collections.newSetFromMap(new ConcurrentHashMap<>());

    // Real DAOs
    public final IGenericDAO<Hotel> hotelDAO = new GenericDAO<>(Hotel.class);
    public final IGenericDAO<RoomType> roomTypeDAO = new GenericDAO<>(RoomType.class);
    public final IGenericDAO<Room> roomDAO = new GenericDAO<>(Room.class);
    public final IPackageDAO packageDAO = new PackageDAO();
    public final IGenericDAO<Service> serviceDAO = new GenericDAO<>(Service.class);
    public final IRoleDAO roleDAO = new RoleDAO();
    public final IUserDAO userDAO = new UserDAO();
    public final IEmployeeDAO employeeDAO = new EmployeeDAO();
    public final IGuestDAO guestDAO = new GuestDAO();
    public final IBookingDAO bookingDAO = new BookingDAO();
    public final IHousekeepingTaskDAO housekeepingTaskDAO = new HousekeepingTaskDAO();
    public final IMaintenanceRequestDAO maintenanceRequestDAO = new MaintenanceRequestDAO();
    public final IStayDAO stayDAO = new StayDAO();
    public final IInvoiceDAO invoiceDAO = new InvoiceDAO();
    public final IPaymentDAO paymentDAO = new PaymentDAO();
    public final IRefundDAO refundDAO = new RefundDAO();

    // Real Services
    public final HotelService hotelService = new HotelService(hotelDAO, roomDAO, bookingDAO, roomTypeDAO);
    public final RoomTypeService roomTypeService = new RoomTypeService(roomTypeDAO, roomDAO);
    public final RoomService roomService = new RoomService(roomDAO, hotelDAO, roomTypeDAO, bookingDAO, housekeepingTaskDAO, maintenanceRequestDAO, stayDAO);
    public final PackageService packageService = new PackageService(packageDAO);
    public final ServiceService serviceService = new ServiceService(serviceDAO, bookingDAO);
    public final RoleService roleService = new RoleService(roleDAO);
    public final UserService userService = new UserService(userDAO, roleDAO, employeeDAO);
    public final EmployeeService employeeService = new EmployeeService(employeeDAO, userDAO, roleDAO, housekeepingTaskDAO, maintenanceRequestDAO);
    public final GuestService guestService = new GuestService(guestDAO, stayDAO);
    public final com.hotel.service.BookingService bookingService = new com.hotel.service.BookingService(bookingDAO, roomDAO, packageDAO, serviceDAO, paymentDAO, invoiceDAO, stayDAO);
    public final HousekeepingTaskService housekeepingTaskService = new HousekeepingTaskService(housekeepingTaskDAO, roomDAO, employeeDAO);
    public final MaintenanceRequestService maintenanceRequestService = new MaintenanceRequestService(maintenanceRequestDAO, roomDAO, employeeDAO);
    public final InvoiceService invoiceService = new InvoiceService(invoiceDAO, bookingDAO, stayDAO, paymentDAO, refundDAO);
    public final StayService stayService = new StayService(stayDAO, bookingDAO, roomDAO, guestDAO, invoiceDAO, invoiceService);
    public final PaymentService paymentService = new PaymentService(paymentDAO, bookingDAO, invoiceDAO, refundDAO);
    public final RefundService refundService = new RefundService(refundDAO, paymentDAO, invoiceDAO);

    public static String unique(String label) {
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return TEST_PREFIX + label + "_" + token;
    }

    public static String uniqueNationalId() {
        return "NID" + (System.currentTimeMillis() % 10000000000L) + (int)(Math.random() * 1000);
    }

    public static String uniquePhone() {
        return "010" + (10000000 + (int)(Math.random() * 90000000));
    }

    public void trackBooking(int id) { if (id > 0) createdBookingIds.add(id); }
    public void trackGuest(int id) { if (id > 0) createdGuestIds.add(id); }
    public void trackEmployee(int id) { if (id > 0) createdEmployeeIds.add(id); }
    public void trackUser(int id) { if (id > 0) createdUserIds.add(id); }
    public void trackRole(int id) { if (id > 0) createdRoleIds.add(id); }
    public void trackRoom(int id) { if (id > 0) createdRoomIds.add(id); }
    public void trackRoomType(int id) { if (id > 0) createdRoomTypeIds.add(id); }
    public void trackHotel(int id) { if (id > 0) createdHotelIds.add(id); }
    public void trackPackage(int id) { if (id > 0) createdPackageIds.add(id); }
    public void trackService(int id) { if (id > 0) createdServiceIds.add(id); }

    public Set<Integer> getCreatedBookingIds() { return Collections.unmodifiableSet(createdBookingIds); }
    public Set<Integer> getCreatedHotelIds() { return Collections.unmodifiableSet(createdHotelIds); }
    public Set<Integer> getCreatedRoomTypeIds() { return Collections.unmodifiableSet(createdRoomTypeIds); }
    public Set<Integer> getCreatedRoomIds() { return Collections.unmodifiableSet(createdRoomIds); }
    public Set<Integer> getCreatedPackageIds() { return Collections.unmodifiableSet(createdPackageIds); }
    public Set<Integer> getCreatedServiceIds() { return Collections.unmodifiableSet(createdServiceIds); }
    public Set<Integer> getCreatedRoleIds() { return Collections.unmodifiableSet(createdRoleIds); }
    public Set<Integer> getCreatedUserIds() { return Collections.unmodifiableSet(createdUserIds); }
    public Set<Integer> getCreatedEmployeeIds() { return Collections.unmodifiableSet(createdEmployeeIds); }
    public Set<Integer> getCreatedGuestIds() { return Collections.unmodifiableSet(createdGuestIds); }

    /**
     * Safe cleanup that deletes ONLY test-created entities in proper dependency order.
     * Guaranteed never to delete or touch protected pre-existing records.
     */
    public void safeCleanup() {
        // 1. Delete test Bookings (cascades to BookingRooms, BookingPackages, BookingServices, BookingGuests)
        for (Integer id : new ArrayList<>(createdBookingIds)) {
            if (PROTECTED_BOOKING_IDS.contains(id)) continue;
            try {
                Booking b = bookingDAO.findById(id);
                if (b != null && b.getBookingReference() != null && b.getBookingReference().startsWith(TEST_PREFIX)) {
                    bookingDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 2. Delete test Guests (only if unlinked)
        for (Integer id : new ArrayList<>(createdGuestIds)) {
            try {
                Guest g = guestDAO.findById(id);
                if (g != null && (g.getFirstName() != null && g.getFirstName().startsWith(TEST_PREFIX) || g.getNationalId() != null && g.getNationalId().startsWith("NID"))) {
                    guestDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 3. Delete test Employees
        for (Integer id : new ArrayList<>(createdEmployeeIds)) {
            try {
                Employee e = employeeDAO.findById(id);
                if (e != null && e.getName() != null && e.getName().startsWith(TEST_PREFIX)) {
                    employeeDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 4. Delete test Users
        for (Integer id : new ArrayList<>(createdUserIds)) {
            try {
                User u = userDAO.findById(id);
                if (u != null && u.getUsername() != null && u.getUsername().startsWith(TEST_PREFIX)) {
                    userDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 5. Delete test Roles
        for (Integer id : new ArrayList<>(createdRoleIds)) {
            try {
                Role r = roleDAO.findById(id);
                if (r != null) {
                    roleDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 6. Delete test Rooms
        for (Integer id : new ArrayList<>(createdRoomIds)) {
            if (PROTECTED_ROOM_IDS.contains(id)) continue;
            try {
                Room r = roomDAO.findById(id);
                if (r != null && r.getRoomNumber() != null && r.getRoomNumber().startsWith(TEST_PREFIX)) {
                    roomDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 7. Delete test Hotels
        for (Integer id : new ArrayList<>(createdHotelIds)) {
            try {
                Hotel h = hotelDAO.findById(id);
                if (h != null && h.getName() != null && h.getName().startsWith(TEST_PREFIX)) {
                    hotelDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 8. Delete test RoomTypes
        for (Integer id : new ArrayList<>(createdRoomTypeIds)) {
            try {
                RoomType rt = roomTypeDAO.findById(id);
                if (rt != null && rt.getName() != null && rt.getName().startsWith(TEST_PREFIX)) {
                    roomTypeDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 9. Delete test Packages
        for (Integer id : new ArrayList<>(createdPackageIds)) {
            try {
                Package p = packageDAO.findById(id);
                if (p != null && p.getName() != null && p.getName().startsWith(TEST_PREFIX)) {
                    packageDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }

        // 10. Delete test Services
        for (Integer id : new ArrayList<>(createdServiceIds)) {
            try {
                Service s = serviceDAO.findById(id);
                if (s != null && s.getName() != null && s.getName().startsWith(TEST_PREFIX)) {
                    serviceDAO.deleteById(id);
                }
            } catch (Exception ignored) {
            }
        }
    }
}
