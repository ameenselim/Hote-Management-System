package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.dao.BookingDAO;
import com.hotel.dao.GenericDAO;
import com.hotel.model.Service;

import java.math.BigDecimal;
import java.util.List;

public class ServiceService {

    private final IGenericDAO<Service> serviceDAO;
    private final IBookingDAO bookingDAO;

    public ServiceService() {
        this(new GenericDAO<>(Service.class), new BookingDAO());
    }

    public ServiceService(IGenericDAO<Service> serviceDAO, IBookingDAO bookingDAO) {
        if (serviceDAO == null) {
            throw new IllegalArgumentException("ServiceDAO cannot be null.");
        }
        if (bookingDAO == null) {
            throw new IllegalArgumentException("BookingDAO cannot be null.");
        }
        this.serviceDAO = serviceDAO;
        this.bookingDAO = bookingDAO;
    }

    // ================= CRUD Operations =================

    public void createService(Service service) {
        if (service == null) {
            throw new IllegalArgumentException("Service cannot be null.");
        }
        validateService(service);
        serviceDAO.save(service);
    }

    public Service getServiceById(int id) {
        return serviceDAO.findById(id);
    }

    public List<Service> getAllServices() {
        return serviceDAO.findAll();
    }

    public Service updateService(Service service) {
        if (service == null) {
            throw new IllegalArgumentException("Service cannot be null.");
        }
        validateService(service);

        Service existing = serviceDAO.findById(service.getServiceId());
        if (existing == null) {
            throw new IllegalArgumentException("Service not found with ID: " + service.getServiceId());
        }
        existing.setName(service.getName().trim());
        existing.setPrice(service.getPrice());
        existing.setDescription(service.getDescription());
        return serviceDAO.update(existing);
    }

    public void deleteService(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Service ID must be positive.");
        }
        Service existing = serviceDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Service not found with ID: " + id);
        }
        if (bookingDAO.hasServiceBookingHistory(id)) {
            throw new IllegalStateException("Cannot delete Service ID " + id + " because it is referenced in booking history.");
        }
        serviceDAO.deleteById(id);
    }

    // ================= Additional UML Methods =================

    public String getServiceInfo(int serviceId) {
        Service existing = serviceDAO.findById(serviceId);
        if (existing == null) {
            throw new IllegalArgumentException("Service not found with ID: " + serviceId);
        }
        return existing.getServiceInfo();
    }

    // ================= Validation Helpers =================

    private void validateService(Service service) {
        if (service.getName() == null || service.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Service name cannot be null or empty.");
        }
        if (service.getPrice() == null) {
            throw new IllegalArgumentException("Service price cannot be null.");
        }
        if (service.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Service price cannot be negative.");
        }
    }
}
