package com.hotel.service;

import com.hotel.Idao.IGenericDAO;
import com.hotel.dao.GenericDAO;
import com.hotel.model.Service;

import java.math.BigDecimal;
import java.util.List;

public class ServiceService {

    private final IGenericDAO<Service> serviceDAO;

    public ServiceService() {
        this(new GenericDAO<>(Service.class));
    }

    public ServiceService(IGenericDAO<Service> serviceDAO) {
        if (serviceDAO == null) {
            throw new IllegalArgumentException("ServiceDAO cannot be null.");
        }
        this.serviceDAO = serviceDAO;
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

        return serviceDAO.update(service);
    }

    public void deleteService(int id) {
        Service existing = serviceDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Service not found with ID: " + id);
        }
        serviceDAO.deleteById(id);
    }

    // ================= Additional UML Methods =================

    public Service updateServiceInfo(int id, String name, BigDecimal price) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Service name cannot be null or empty.");
        }
        if (price == null) {
            throw new IllegalArgumentException("Service price cannot be null.");
        }
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Service price cannot be negative.");
        }

        Service existing = serviceDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Service not found with ID: " + id);
        }

        existing.updateServiceInfo(name.trim(), price);
        return serviceDAO.update(existing);
    }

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
