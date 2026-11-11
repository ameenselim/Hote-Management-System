package com.hotel.service;

import com.hotel.Idao.IPackageDAO;
import com.hotel.model.Package;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PackageServiceUnitTest {

    private FakePackageDAO fakeDAO;
    private PackageService packageService;

    @BeforeEach
    void setUp() {
        fakeDAO = new FakePackageDAO();
        packageService = new PackageService(fakeDAO);
    }

    @Test
    @DisplayName("createPackage: successfully saves valid package")
    void testCreatePackage_Success() {
        Package pkg = new Package("Half Board", "Breakfast and Dinner", BigDecimal.valueOf(150.00), List.of("Breakfast", "Dinner"));
        packageService.createPackage(pkg);

        assertTrue(pkg.getPackageId() > 0);
        Package saved = fakeDAO.findById(pkg.getPackageId());
        assertNotNull(saved);
        assertEquals("Half Board", saved.getName());
    }

    @Test
    @DisplayName("createPackage: throws when package is null or invalid")
    void testCreatePackage_ValidationErrors() {
        assertThrows(IllegalArgumentException.class, () -> packageService.createPackage(null));
        assertThrows(IllegalArgumentException.class, () -> packageService.createPackage(new Package("", "Desc", BigDecimal.valueOf(50))));
        assertThrows(IllegalArgumentException.class, () -> packageService.createPackage(new Package(null, "Desc", BigDecimal.valueOf(50))));
        assertThrows(IllegalArgumentException.class, () -> packageService.createPackage(new Package("Name", "Desc", null)));
        assertThrows(IllegalArgumentException.class, () -> packageService.createPackage(new Package("Name", "Desc", BigDecimal.valueOf(-1))));
    }

    @Test
    @DisplayName("getPackageById & getAllPackages: retrieves packages")
    void testGetPackageByIdAndAll() {
        Package pkg1 = new Package("P1", "D1", BigDecimal.valueOf(100.00));
        Package pkg2 = new Package("P2", "D2", BigDecimal.valueOf(200.00));
        packageService.createPackage(pkg1);
        packageService.createPackage(pkg2);

        assertEquals("P1", packageService.getPackageById(pkg1.getPackageId()).getName());
        assertEquals("P2", packageService.getPackageById(pkg2.getPackageId()).getName());
        assertEquals(2, packageService.getAllPackages().size());
    }

    @Test
    @DisplayName("updatePackage: updates existing package")
    void testUpdatePackage() {
        Package pkg = new Package("Old", "Old Desc", BigDecimal.valueOf(100.00));
        packageService.createPackage(pkg);

        pkg.setName("New");
        pkg.setPrice(BigDecimal.valueOf(150.00));
        packageService.updatePackage(pkg);

        Package updated = packageService.getPackageById(pkg.getPackageId());
        assertEquals("New", updated.getName());
        assertEquals(BigDecimal.valueOf(150.00), updated.getPrice());
    }

    @Test
    @DisplayName("updatePackage: updates name and price while trimming name")
    void testUpdatePackage_NameAndPrice() {
        Package pkg = new Package("Original", "Desc", BigDecimal.valueOf(120.00));
        packageService.createPackage(pkg);

        Package updatePayload = new Package("  Modified  ", "Desc", BigDecimal.valueOf(180.00));
        updatePayload.setPackageId(pkg.getPackageId());

        Package updated = packageService.updatePackage(updatePayload);
        assertNotNull(updated);
        assertEquals("Modified", updated.getName(), "Package name must be trimmed");
        assertEquals(BigDecimal.valueOf(180.00), updated.getPrice());
    }

    @Test
    @DisplayName("getIncludedMeals: returns meals list and handles empty meals and invalid IDs")
    void testGetIncludedMeals() {
        Package pkg = new Package("Full Board", "All meals", BigDecimal.valueOf(200.00), List.of("Breakfast", "Lunch", "Dinner"));
        packageService.createPackage(pkg);

        List<String> meals = packageService.getIncludedMeals(pkg.getPackageId());
        assertEquals(3, meals.size());
        assertTrue(meals.contains("Breakfast"));
        assertTrue(meals.contains("Lunch"));
        assertTrue(meals.contains("Dinner"));

        Package noMealsPkg = new Package("Room Only", "No meals", BigDecimal.valueOf(80.00));
        packageService.createPackage(noMealsPkg);
        List<String> emptyMeals = packageService.getIncludedMeals(noMealsPkg.getPackageId());
        assertNotNull(emptyMeals);
        assertTrue(emptyMeals.isEmpty());

        assertThrows(IllegalArgumentException.class, () -> packageService.getIncludedMeals(999));
    }

    @Test
    @DisplayName("calculateEffectivePrice: returns package price and validates inputs")
    void testCalculateEffectivePrice() {
        Package pkg = new Package("Standard", "Desc", BigDecimal.valueOf(99.00));
        packageService.createPackage(pkg);

        BigDecimal price = packageService.calculateEffectivePrice(pkg.getPackageId(), LocalDate.now().plusDays(10));
        assertEquals(BigDecimal.valueOf(99.00), price);

        assertThrows(IllegalArgumentException.class, () -> packageService.calculateEffectivePrice(pkg.getPackageId(), null));
        assertThrows(IllegalArgumentException.class, () -> packageService.calculateEffectivePrice(999, LocalDate.now().plusDays(1)));
    }

    @Test
    @DisplayName("updatePackage: rejects null package and non-existent package")
    void testUpdatePackage_Validation() {
        assertThrows(IllegalArgumentException.class, () -> packageService.updatePackage(null));

        Package ghost = new Package("Ghost", "Desc", BigDecimal.valueOf(50.00));
        ghost.setPackageId(999);
        assertThrows(IllegalArgumentException.class, () -> packageService.updatePackage(ghost));
    }

    @Test
    @DisplayName("deletePackage: removes package")
    void testDeletePackage() {
        Package pkg = new Package("To Delete", "Desc", BigDecimal.valueOf(50.00));
        packageService.createPackage(pkg);
        int id = pkg.getPackageId();

        packageService.deletePackage(id);
        assertNull(packageService.getPackageById(id));
        assertThrows(IllegalArgumentException.class, () -> packageService.deletePackage(id));
    }

    @Test
    @DisplayName("F-06: deletePackage rejects non-positive IDs and packages referenced in booking history")
    void testDeletePackage_RejectsInvalidIdsAndBookingHistory() {
        assertThrows(IllegalArgumentException.class, () -> packageService.deletePackage(0));
        assertThrows(IllegalArgumentException.class, () -> packageService.deletePackage(-5));

        Package bookedPkg = new Package("Booked Package", "Desc", BigDecimal.valueOf(120.00));
        packageService.createPackage(bookedPkg);
        int bookedId = bookedPkg.getPackageId();
        fakeDAO.packagesWithHistory.add(bookedId);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> packageService.deletePackage(bookedId));
        assertTrue(ex.getMessage().contains("referenced in booking history"));
        assertNotNull(packageService.getPackageById(bookedId), "Booked package must not be deleted");
    }

    @Test
    @DisplayName("F-12: updatePackage preserves meals when null, clears when empty, and replaces when non-empty")
    void testUpdatePackage_IncludedMeals_NullPreserves_EmptyClears_NonEmptyReplaces() {
        Package pkg = new Package("Board", "Desc", BigDecimal.valueOf(100.00), List.of("Breakfast", "Dinner"));
        packageService.createPackage(pkg);
        int id = pkg.getPackageId();

        // 1. includedMeals is null -> leave existing meals unchanged
        Package nullMealsUpdate = new Package("Board Updated", "Desc", BigDecimal.valueOf(110.00), null);
        nullMealsUpdate.setPackageId(id);
        packageService.updatePackage(nullMealsUpdate);
        assertEquals(List.of("Breakfast", "Dinner"), packageService.getIncludedMeals(id));

        // 2. includedMeals is empty -> clear existing meals
        Package emptyMealsUpdate = new Package("Room Only", "Desc", BigDecimal.valueOf(80.00), Collections.emptyList());
        emptyMealsUpdate.setPackageId(id);
        packageService.updatePackage(emptyMealsUpdate);
        assertTrue(packageService.getIncludedMeals(id).isEmpty(), "Empty list must clear existing meals");

        // 3. includedMeals is non-empty -> replace existing meals with provided list
        Package newMealsUpdate = new Package("Full Board", "Desc", BigDecimal.valueOf(160.00), List.of("Breakfast", "Lunch", "Dinner"));
        newMealsUpdate.setPackageId(id);
        packageService.updatePackage(newMealsUpdate);
        assertEquals(List.of("Breakfast", "Lunch", "Dinner"), packageService.getIncludedMeals(id));
    }

    // ================= In-memory Fake DAO =================
    private static class FakePackageDAO implements IPackageDAO {
        private final Map<Integer, Package> db = new HashMap<>();
        private final Set<Integer> packagesWithHistory = new HashSet<>();
        private int idSequence = 1;

        @Override
        public void save(Package entity) {
            entity.setPackageId(idSequence++);
            db.put(entity.getPackageId(), entity);
        }

        @Override
        public Package findById(int id) {
            return db.get(id);
        }

        @Override
        public List<Package> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public Package update(Package entity) {
            db.put(entity.getPackageId(), entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            db.remove(id);
        }

        @Override
        public void delete(Package pkg) {
            if (pkg != null) {
                deleteById(pkg.getPackageId());
            }
        }

        @Override
        public void delete(int id) {
            deleteById(id);
        }

        @Override
        public boolean hasBookingHistory(int packageId) {
            return packagesWithHistory.contains(packageId);
        }
    }
}
