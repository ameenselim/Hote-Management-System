package com.hotel.integration;

import com.hotel.model.Package;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for PackageService against SQL Server (HotelDB).
 * Tests all 7 public methods with real database persistence, element collections,
 * and Hibernate transactions.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class PackageServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Package sharedPackage;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. createPackage
    @Test
    @Order(1)
    @DisplayName("createPackage: persists Package with included meals in HotelDB")
    void testCreatePackage_Success() {
        String pkgName = IntegrationTestHelper.unique("AllInclusive");
        List<String> meals = List.of("Breakfast", "Lunch", "Dinner");
        Package pkg = new Package(pkgName, "Full board with luxury services", BigDecimal.valueOf(350.00), meals);

        helper.packageService.createPackage(pkg);
        helper.trackPackage(pkg.getPackageId());

        assertTrue(pkg.getPackageId() > 0, "Persisted Package must have auto-generated positive ID");
        sharedPackage = pkg;

        // Verify retrieval from real database via DAO
        Package reloaded = helper.packageDAO.findById(pkg.getPackageId());
        assertNotNull(reloaded, "Package must exist in HotelDB");
        assertEquals(pkgName, reloaded.getName());
        assertEquals(0, BigDecimal.valueOf(350.00).compareTo(reloaded.getPrice()));
        assertNotNull(reloaded.getIncludedMeals());
        assertEquals(3, reloaded.getIncludedMeals().size());
        assertTrue(reloaded.getIncludedMeals().contains("Breakfast"));
    }

    @Test
    @Order(2)
    @DisplayName("createPackage: validates null package, blank name, and negative price")
    void testCreatePackage_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.createPackage(null));
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.createPackage(new Package("", "Desc", BigDecimal.valueOf(50))));
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.createPackage(new Package("   ", "Desc", BigDecimal.valueOf(50))));
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.createPackage(new Package(null, "Desc", BigDecimal.valueOf(50))));
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.createPackage(new Package("Name", "Desc", null)));
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.createPackage(new Package("Name", "Desc", BigDecimal.valueOf(-1))));
    }

    // 2. getPackageById
    @Test
    @Order(3)
    @DisplayName("getPackageById: retrieves package from HotelDB and returns null for non-existent")
    void testGetPackageById() {
        Package found = helper.packageService.getPackageById(sharedPackage.getPackageId());
        assertNotNull(found);
        assertEquals(sharedPackage.getName(), found.getName());

        assertNull(helper.packageService.getPackageById(999999));
    }

    // 3. getAllPackages
    @Test
    @Order(4)
    @DisplayName("getAllPackages: retrieves all packages from HotelDB")
    void testGetAllPackages() {
        List<Package> all = helper.packageService.getAllPackages();
        assertNotNull(all);
        assertFalse(all.isEmpty());
        assertTrue(all.stream().anyMatch(p -> p.getPackageId() == sharedPackage.getPackageId()));
    }

    // 4. updatePackage
    @Test
    @Order(5)
    @DisplayName("updatePackage: updates package fields in HotelDB and trims name")
    void testUpdatePackage() {
        String updatedName = IntegrationTestHelper.unique("UltraVIP");
        BigDecimal updatedPrice = BigDecimal.valueOf(450.00);

        Package updatePayload = new Package("  " + updatedName + "  ", "Updated luxury description", updatedPrice, null);
        updatePayload.setPackageId(sharedPackage.getPackageId());

        Package updated = helper.packageService.updatePackage(updatePayload);
        assertNotNull(updated);
        assertEquals(updatedName, updated.getName(), "Name must be trimmed");
        assertEquals(0, updatedPrice.compareTo(updated.getPrice()));
        assertEquals("Updated luxury description", updated.getDescription());

        // Verify in DB
        Package reloaded = helper.packageDAO.findById(sharedPackage.getPackageId());
        assertNotNull(reloaded);
        assertEquals(updatedName, reloaded.getName());
        assertEquals(0, updatedPrice.compareTo(reloaded.getPrice()));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.updatePackage(null));
        Package ghost = new Package("Ghost", "Desc", BigDecimal.valueOf(100));
        ghost.setPackageId(999999);
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.updatePackage(ghost));
    }

    // 5. getIncludedMeals
    @Test
    @Order(6)
    @DisplayName("getIncludedMeals: returns element collection from HotelDB")
    void testGetIncludedMeals() {
        List<String> meals = helper.packageService.getIncludedMeals(sharedPackage.getPackageId());
        assertNotNull(meals);
        assertEquals(3, meals.size());
        assertTrue(meals.contains("Breakfast"));
        assertTrue(meals.contains("Lunch"));
        assertTrue(meals.contains("Dinner"));

        assertThrows(IllegalArgumentException.class, () -> helper.packageService.getIncludedMeals(999999));
    }

    // 6. calculateEffectivePrice
    @Test
    @Order(7)
    @DisplayName("calculateEffectivePrice: calculates price and validates date and package ID")
    void testCalculateEffectivePrice() {
        BigDecimal effective = helper.packageService.calculateEffectivePrice(sharedPackage.getPackageId(), LocalDate.now().plusDays(10));
        assertNotNull(effective);
        assertEquals(0, BigDecimal.valueOf(450.00).compareTo(effective));

        assertThrows(IllegalArgumentException.class,
                () -> helper.packageService.calculateEffectivePrice(sharedPackage.getPackageId(), null));
        assertThrows(IllegalArgumentException.class,
                () -> helper.packageService.calculateEffectivePrice(999999, LocalDate.now().plusDays(5)));
    }

    // 7. deletePackage
    @Test
    @Order(8)
    @DisplayName("deletePackage: removes package and meals element collection from HotelDB")
    void testDeletePackage() {
        int packageId = sharedPackage.getPackageId();
        helper.packageService.deletePackage(packageId);

        assertNull(helper.packageDAO.findById(packageId), "Package must be deleted from HotelDB");
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.deletePackage(packageId));
        assertThrows(IllegalArgumentException.class, () -> helper.packageService.deletePackage(999999));
    }
}

