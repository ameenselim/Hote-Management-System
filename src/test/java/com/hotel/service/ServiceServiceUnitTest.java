package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.model.Booking;
import com.hotel.model.Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ServiceServiceUnitTest {

    private FakeServiceDAO fakeDAO;
    private FakeBookingDAO fakeBookingDAO;
    private ServiceService serviceService;

    @BeforeEach
    void setUp() {
        fakeDAO = new FakeServiceDAO();
        fakeBookingDAO = new FakeBookingDAO();
        serviceService = new ServiceService(fakeDAO, fakeBookingDAO);
    }

    @Test
    @DisplayName("createService: successfully creates and saves service")
    void testCreateService_Success() {
        Service service = new Service("Laundry Express", "Same-day laundry", BigDecimal.valueOf(30.00));
        serviceService.createService(service);

        assertTrue(service.getServiceId() > 0);
        Service saved = fakeDAO.findById(service.getServiceId());
        assertNotNull(saved);
        assertEquals("Laundry Express", saved.getName());
    }

    @Test
    @DisplayName("createService: throws when service is null or fields invalid")
    void testCreateService_ValidationErrors() {
        assertThrows(IllegalArgumentException.class, () -> serviceService.createService(null));
        assertThrows(IllegalArgumentException.class, () -> serviceService.createService(new Service("", "Desc", BigDecimal.valueOf(10))));
        assertThrows(IllegalArgumentException.class, () -> serviceService.createService(new Service(null, "Desc", BigDecimal.valueOf(10))));
        assertThrows(IllegalArgumentException.class, () -> serviceService.createService(new Service("Name", "Desc", null)));
        assertThrows(IllegalArgumentException.class, () -> serviceService.createService(new Service("Name", "Desc", BigDecimal.valueOf(-5))));
    }

    @Test
    @DisplayName("getServiceById & getAllServices: retrieves services")
    void testGetServiceByIdAndAll() {
        Service s1 = new Service("S1", "D1", BigDecimal.valueOf(50.00));
        Service s2 = new Service("S2", "D2", BigDecimal.valueOf(75.00));
        serviceService.createService(s1);
        serviceService.createService(s2);

        assertEquals("S1", serviceService.getServiceById(s1.getServiceId()).getName());
        assertEquals("S2", serviceService.getServiceById(s2.getServiceId()).getName());
        assertEquals(2, serviceService.getAllServices().size());
    }

    @Test
    @DisplayName("updateService: updates existing service entity")
    void testUpdateService() {
        Service service = new Service("Old Name", "Old Desc", BigDecimal.valueOf(40.00));
        serviceService.createService(service);

        service.setName("New Name");
        service.setPrice(BigDecimal.valueOf(60.00));
        serviceService.updateService(service);

        Service updated = serviceService.getServiceById(service.getServiceId());
        assertEquals("New Name", updated.getName());
        assertEquals(BigDecimal.valueOf(60.00), updated.getPrice());
    }

    @Test
    @DisplayName("updateService: updates name and price while preserving description and trimming name")
    void testUpdateService_PreservesDescriptionAndTrimsName() {
        Service service = new Service("Airport Transfer", "Private luxury shuttle", BigDecimal.valueOf(80.00));
        serviceService.createService(service);

        Service updatePayload = new Service("  VIP Airport Transfer  ", "Private luxury shuttle", BigDecimal.valueOf(110.00));
        updatePayload.setServiceId(service.getServiceId());

        Service updated = serviceService.updateService(updatePayload);
        assertNotNull(updated);
        assertEquals("VIP Airport Transfer", updated.getName(), "Service name must be trimmed");
        assertEquals(BigDecimal.valueOf(110.00), updated.getPrice());
        assertEquals("Private luxury shuttle", updated.getDescription());
    }

    @Test
    @DisplayName("getServiceInfo: returns formatted string")
    void testGetServiceInfo() {
        Service service = new Service("Spa Package", "Full body care", BigDecimal.valueOf(120.00));
        serviceService.createService(service);

        String info = serviceService.getServiceInfo(service.getServiceId());
        assertNotNull(info);
        assertTrue(info.contains("Spa Package"));
        assertTrue(info.contains("Full body care"));
        assertTrue(info.contains("120.0"));
    }

    @Test
    @DisplayName("deleteService: removes service")
    void testDeleteService() {
        Service service = new Service("To Delete", "Desc", BigDecimal.valueOf(25.00));
        serviceService.createService(service);
        int id = service.getServiceId();

        serviceService.deleteService(id);
        assertNull(serviceService.getServiceById(id));
        assertThrows(IllegalArgumentException.class, () -> serviceService.deleteService(id));
    }

    @Test
    @DisplayName("not found scenarios throw IllegalArgumentException")
    void testNotFoundScenarios() {
        assertThrows(IllegalArgumentException.class, () -> serviceService.deleteService(999));
        assertThrows(IllegalArgumentException.class, () -> serviceService.getServiceInfo(999));

        assertThrows(IllegalArgumentException.class, () -> serviceService.updateService(null));

        Service s = new Service("Name", "Desc", BigDecimal.valueOf(50.00));
        s.setServiceId(999);
        assertThrows(IllegalArgumentException.class, () -> serviceService.updateService(s));

        Service invalidPrice = new Service("Name", "Desc", BigDecimal.valueOf(-10.00));
        invalidPrice.setServiceId(1);
        assertThrows(IllegalArgumentException.class, () -> serviceService.updateService(invalidPrice));
    }

    @Test
    @DisplayName("F-06: deleteService rejects non-positive IDs and services referenced in booking history")
    void testDeleteService_RejectsInvalidIdsAndBookingHistory() {
        assertThrows(IllegalArgumentException.class, () -> new ServiceService(null, fakeBookingDAO));
        assertThrows(IllegalArgumentException.class, () -> new ServiceService(fakeDAO, null));
        assertFalse(Arrays.stream(ServiceService.class.getConstructors())
                .anyMatch(c -> c.getParameterCount() == 1),
                "ServiceService must not expose a single-argument constructor that omits BookingDAO");

        assertThrows(IllegalArgumentException.class, () -> serviceService.deleteService(0));
        assertThrows(IllegalArgumentException.class, () -> serviceService.deleteService(-3));

        Service bookedService = new Service("Airport Transfer", "VIP Shuttle", BigDecimal.valueOf(75.00));
        serviceService.createService(bookedService);
        int serviceId = bookedService.getServiceId();
        fakeBookingDAO.servicesWithHistory.add(serviceId);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> serviceService.deleteService(serviceId));
        assertTrue(ex.getMessage().contains("referenced in booking history"));
        assertNotNull(serviceService.getServiceById(serviceId), "Booked service must not be deleted");
    }

    // ================= In-memory Fake DAO =================
    private static class FakeServiceDAO implements IGenericDAO<Service> {
        private final Map<Integer, Service> db = new HashMap<>();
        private int idSequence = 1;

        @Override
        public void save(Service entity) {
            entity.setServiceId(idSequence++);
            db.put(entity.getServiceId(), entity);
        }

        @Override
        public Service findById(int id) {
            return db.get(id);
        }

        @Override
        public List<Service> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public Service update(Service entity) {
            db.put(entity.getServiceId(), entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            db.remove(id);
        }
    }

    private static class FakeBookingDAO implements IBookingDAO {
        private final Set<Integer> servicesWithHistory = new HashSet<>();

        @Override
        public void save(Booking entity) {}
        @Override
        public Booking findById(int id) { return null; }
        @Override
        public List<Booking> findAll() { return List.of(); }
        @Override
        public Booking update(Booking entity) { return entity; }
        @Override
        public void deleteById(int id) {}
        @Override
        public boolean existsOverlap(int r, LocalDate ci, LocalDate co, int ex) { return false; }
        @Override
        public boolean hasActiveOrFutureBookings(int r, LocalDate f) { return false; }
        @Override
        public boolean hasBookingHistory(int r) { return false; }
        @Override
        public boolean hasPackageBookingHistory(int p) { return false; }
        @Override
        public boolean hasServiceBookingHistory(int serviceId) {
            return servicesWithHistory.contains(serviceId);
        }
        @Override
        public boolean existsByBookingReference(String ref, int ex) { return false; }
    }
}
