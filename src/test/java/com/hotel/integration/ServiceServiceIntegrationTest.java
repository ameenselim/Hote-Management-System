package com.hotel.integration;

import com.hotel.model.Service;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for ServiceService against SQL Server (HotelDB).
 * Tests all 6 public methods with real database persistence and Hibernate transactions.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class ServiceServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Service sharedService;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. createService
    @Test
    @Order(1)
    @DisplayName("createService: persists Service entity in HotelDB with generated ID")
    void testCreateService_Success() {
        String srvName = IntegrationTestHelper.unique("SpaMassage");
        Service service = new Service(srvName, "Full body Swedish massage 60min", BigDecimal.valueOf(120.00));

        helper.serviceService.createService(service);
        helper.trackService(service.getServiceId());

        assertTrue(service.getServiceId() > 0, "Persisted Service must have auto-generated positive ID");
        sharedService = service;

        // Verify retrieval from real database via DAO
        Service reloaded = helper.serviceDAO.findById(service.getServiceId());
        assertNotNull(reloaded, "Service must exist in HotelDB");
        assertEquals(srvName, reloaded.getName());
        assertEquals("Full body Swedish massage 60min", reloaded.getDescription());
        assertEquals(0, BigDecimal.valueOf(120.00).compareTo(reloaded.getPrice()));
    }

    @Test
    @Order(2)
    @DisplayName("createService: validates null service, blank name, and negative price")
    void testCreateService_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.createService(null));
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.createService(new Service("", "Desc", BigDecimal.valueOf(20))));
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.createService(new Service("   ", "Desc", BigDecimal.valueOf(20))));
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.createService(new Service(null, "Desc", BigDecimal.valueOf(20))));
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.createService(new Service("Name", "Desc", null)));
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.createService(new Service("Name", "Desc", BigDecimal.valueOf(-5))));
    }

    // 2. getServiceById
    @Test
    @Order(3)
    @DisplayName("getServiceById: retrieves service from HotelDB and returns null for non-existent")
    void testGetServiceById() {
        Service found = helper.serviceService.getServiceById(sharedService.getServiceId());
        assertNotNull(found);
        assertEquals(sharedService.getName(), found.getName());

        assertNull(helper.serviceService.getServiceById(999999));
    }

    // 3. getAllServices
    @Test
    @Order(4)
    @DisplayName("getAllServices: retrieves all services from HotelDB")
    void testGetAllServices() {
        List<Service> all = helper.serviceService.getAllServices();
        assertNotNull(all);
        assertFalse(all.isEmpty());
        assertTrue(all.stream().anyMatch(s -> s.getServiceId() == sharedService.getServiceId()));
    }

    // 4. updateService
    @Test
    @Order(5)
    @DisplayName("updateService: updates service name, price, description in HotelDB and trims name")
    void testUpdateService() {
        String updatedName = IntegrationTestHelper.unique("AromatherapySpa");
        BigDecimal updatedPrice = BigDecimal.valueOf(155.00);

        Service updatePayload = new Service("  " + updatedName + "  ", "Aromatherapy massage with essential oils", updatedPrice);
        updatePayload.setServiceId(sharedService.getServiceId());

        Service updated = helper.serviceService.updateService(updatePayload);
        assertNotNull(updated);
        assertEquals(updatedName, updated.getName(), "Service name must be trimmed");
        assertEquals(0, updatedPrice.compareTo(updated.getPrice()));
        assertEquals("Aromatherapy massage with essential oils", updated.getDescription());

        // Verify persistence in DB
        Service reloaded = helper.serviceDAO.findById(sharedService.getServiceId());
        assertNotNull(reloaded);
        assertEquals(updatedName, reloaded.getName());
        assertEquals(0, updatedPrice.compareTo(reloaded.getPrice()));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.updateService(null));
        Service ghost = new Service("Name", "Desc", BigDecimal.valueOf(50));
        ghost.setServiceId(999999);
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.updateService(ghost));
    }

    // 5. getServiceInfo
    @Test
    @Order(6)
    @DisplayName("getServiceInfo: returns formatted service information from HotelDB")
    void testGetServiceInfo() {
        String info = helper.serviceService.getServiceInfo(sharedService.getServiceId());
        assertNotNull(info);
        assertTrue(info.contains("Aromatherapy massage"));

        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.getServiceInfo(999999));
    }

    // 6. deleteService
    @Test
    @Order(7)
    @DisplayName("deleteService: deletes service from HotelDB")
    void testDeleteService() {
        int serviceId = sharedService.getServiceId();
        helper.serviceService.deleteService(serviceId);

        assertNull(helper.serviceDAO.findById(serviceId), "Service must be deleted from HotelDB");
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.deleteService(serviceId));
        assertThrows(IllegalArgumentException.class, () -> helper.serviceService.deleteService(999999));
    }
}

