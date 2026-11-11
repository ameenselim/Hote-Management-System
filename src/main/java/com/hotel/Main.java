package com.hotel;

import com.hotel.dao.BookingDAO;
import com.hotel.dao.GenericDAO;
import com.hotel.model.Booking;
import com.hotel.model.BookingRoom;
import com.hotel.model.Package;
import com.hotel.model.Room;
import com.hotel.model.Service;
import com.hotel.model.enums.BookingStatus;
import com.hotel.service.BookingService;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;

public class Main {

    public static void main(String[] args) {

        BookingDAO bookingDAO = new BookingDAO();
        GenericDAO<Room> roomDAO = new GenericDAO<>(Room.class);
        GenericDAO<Package> packageDAO = new GenericDAO<>(Package.class);
        GenericDAO<Service> serviceDAO = new GenericDAO<>(Service.class);
        GenericDAO<com.hotel.model.Hotel> hotelDAO = new GenericDAO<>(com.hotel.model.Hotel.class);
        GenericDAO<com.hotel.model.RoomType> roomTypeDAO = new GenericDAO<>(com.hotel.model.RoomType.class);

        com.hotel.dao.UserDAO userDAO = new com.hotel.dao.UserDAO();
        com.hotel.dao.EmployeeDAO employeeDAO = new com.hotel.dao.EmployeeDAO();
        com.hotel.dao.RoleDAO roleDAO = new com.hotel.dao.RoleDAO();
        com.hotel.dao.GuestDAO guestDAO = new com.hotel.dao.GuestDAO();
        com.hotel.dao.HousekeepingTaskDAO housekeepingTaskDAO = new com.hotel.dao.HousekeepingTaskDAO();
        com.hotel.dao.MaintenanceRequestDAO maintenanceRequestDAO = new com.hotel.dao.MaintenanceRequestDAO();
        com.hotel.dao.StayDAO stayDAO = new com.hotel.dao.StayDAO();
        com.hotel.dao.InvoiceDAO invoiceDAO = new com.hotel.dao.InvoiceDAO();
        com.hotel.dao.PaymentDAO paymentDAO = new com.hotel.dao.PaymentDAO();
        com.hotel.dao.RefundDAO refundDAO = new com.hotel.dao.RefundDAO();

        BookingService bookingService =
                new BookingService(bookingDAO, roomDAO, packageDAO, serviceDAO, paymentDAO, invoiceDAO, stayDAO);
        com.hotel.service.HotelService hotelService =
                new com.hotel.service.HotelService(hotelDAO, roomDAO, bookingDAO, roomTypeDAO);
        com.hotel.service.RoomTypeService roomTypeService =
                new com.hotel.service.RoomTypeService(roomTypeDAO, roomDAO);
        com.hotel.service.RoomService roomService =
                new com.hotel.service.RoomService(roomDAO, hotelDAO, roomTypeDAO, bookingDAO, housekeepingTaskDAO, maintenanceRequestDAO, stayDAO);

        com.hotel.service.UserService userService =
                new com.hotel.service.UserService(userDAO, roleDAO, employeeDAO);
        com.hotel.service.EmployeeService employeeService =
                new com.hotel.service.EmployeeService(employeeDAO, userDAO, roleDAO, housekeepingTaskDAO, maintenanceRequestDAO);
        com.hotel.service.RoleService roleService =
                new com.hotel.service.RoleService(roleDAO);
        com.hotel.service.GuestService guestService =
                new com.hotel.service.GuestService(guestDAO, stayDAO);

        com.hotel.service.HousekeepingTaskService housekeepingTaskService =
                new com.hotel.service.HousekeepingTaskService(housekeepingTaskDAO, roomDAO, employeeDAO);
        com.hotel.service.MaintenanceRequestService maintenanceRequestService =
                new com.hotel.service.MaintenanceRequestService(maintenanceRequestDAO, roomDAO, employeeDAO);
        com.hotel.service.InvoiceService invoiceService =
                new com.hotel.service.InvoiceService(invoiceDAO, bookingDAO, stayDAO, paymentDAO, refundDAO);
        com.hotel.service.StayService stayService =
                new com.hotel.service.StayService(stayDAO, bookingDAO, roomDAO, guestDAO, invoiceDAO, invoiceService);
        com.hotel.service.PaymentService paymentService =
                new com.hotel.service.PaymentService(paymentDAO, bookingDAO, invoiceDAO, refundDAO);
        com.hotel.service.RefundService refundService =
                new com.hotel.service.RefundService(refundDAO, paymentDAO, invoiceDAO);

        try {

            // 1. Get existing room from database
            EntityManager em = JPAUtil.getEntityManagerFactory()
                    .createEntityManager();

            Room room;

            try {
                room = em.find(Room.class, 4);
            } finally {
                em.close();
            }

            if (room == null) {
                System.out.println("Room not found!");
                return;
            }

            if (room == null) {
                System.out.println("Room not found!");
                return;
            }

            // 2. Create Booking
            Booking booking = new Booking();

            booking.setCheckInDate(LocalDate.now().plusDays(1));
            booking.setCheckOutDate(LocalDate.now().plusDays(4));
            booking.setBookingReference("REF12345678SDGFDSFSD9");
            booking.setNumberOfGuests(2);
            booking.setBookingStatus(BookingStatus.CONFIRMED);

            // 3. Create BookingRoom
            BookingRoom bookingRoom =
                    new BookingRoom(room, room.getPrice());

            bookingRoom.setBooking(booking);

            // 4. Add Room to Booking
            booking.setBookingRooms(new ArrayList<>());
            booking.getBookingRooms().add(bookingRoom);

            // 5. Save Booking
            bookingService.createBooking(booking);

            System.out.println("Booking saved successfully!");

            System.out.println("Booking ID: " + booking.getBookingId());

            // 6. Read Booking from database
            Booking savedBooking =
                    bookingDAO.findById(booking.getBookingId());

            System.out.println("========== SAVED BOOKING ==========");
            System.out.println("ID: " + savedBooking.getBookingId());
            System.out.println("Check In: " + savedBooking.getCheckInDate());
            System.out.println("Check Out: " + savedBooking.getCheckOutDate());
            System.out.println("Status: " + savedBooking.getBookingStatus());

            savedBooking.getBookingRooms().forEach(br -> {
                System.out.println("Room: " +
                        br.getRoom().getRoomNumber());

                System.out.println("Rate: " +
                        br.getRoomRate());
            });

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            JPAUtil.getEntityManagerFactory().close();
        }
    }
}