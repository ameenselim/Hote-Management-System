package com.hotel.model;

import com.hotel.model.enums.RoomStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "rooms")
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int roomId;

    @Column(nullable = false, unique = true)
    private String roomNumber;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RoomStatus roomStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hotel_id")
    private Hotel hotel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_type_id")
    private RoomType roomType;

    // Default Constructor
    public Room() {
    }

    // Parameterized Constructor (Existing)
    public Room(String roomNumber, int capacity, BigDecimal price, RoomStatus roomStatus) {
        this.roomNumber = roomNumber;
        this.capacity = capacity;
        this.price = price;
        this.roomStatus = roomStatus;
    }

    // Parameterized Constructor with Hotel and RoomType
    public Room(String roomNumber, int capacity, BigDecimal price, RoomStatus roomStatus, Hotel hotel, RoomType roomType) {
        this.roomNumber = roomNumber;
        this.capacity = capacity;
        this.price = price;
        this.roomStatus = roomStatus;
        this.hotel = hotel;
        this.roomType = roomType;
    }

    // Getters and Setters

    public int getRoomId() {
        return roomId;
    }

    public void setRoomId(int roomId) {
        this.roomId = roomId;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public void setRoomNumber(String roomNumber) {
        this.roomNumber = roomNumber;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public RoomStatus getRoomStatus() {
        return roomStatus;
    }

    public void setRoomStatus(RoomStatus roomStatus) {
        this.roomStatus = roomStatus;
    }

    public Hotel getHotel() {
        return hotel;
    }

    public void setHotel(Hotel hotel) {
        this.hotel = hotel;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public void setRoomType(RoomType roomType) {
        this.roomType = roomType;
    }

    @Override
    public String toString() {
        return "Room{" +
                "roomId=" + roomId +
                ", roomNumber='" + roomNumber + '\'' +
                ", capacity=" + capacity +
                ", price=" + price +
                ", roomStatus=" + roomStatus +
                ", hotelId=" + (hotel != null ? hotel.getHotelId() : null) +
                ", roomTypeId=" + (roomType != null ? roomType.getRoomTypeId() : null) +
                '}';
    }
}
