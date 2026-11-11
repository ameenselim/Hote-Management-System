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

        BookingService bookingService =
                new BookingService(bookingDAO, roomDAO, packageDAO, serviceDAO);
        com.hotel.service.HotelService hotelService =
                new com.hotel.service.HotelService(hotelDAO, roomDAO, bookingDAO, roomTypeDAO);
        com.hotel.service.RoomTypeService roomTypeService =
                new com.hotel.service.RoomTypeService(roomTypeDAO, roomDAO);
        com.hotel.service.RoomService roomService =
                new com.hotel.service.RoomService(roomDAO, hotelDAO, roomTypeDAO, bookingDAO);

        try {

            // 1. Get existing room from database
            EntityManager em = JPAUtil.getEntityManagerFactory()
                    .createEntityManager();

            Room room;

            try {
                room = em.find(Room.class, 3);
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
            booking.setBookingReference("REF123456");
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