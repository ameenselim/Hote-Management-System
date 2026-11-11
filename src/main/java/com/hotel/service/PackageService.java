package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IPackageDAO;
import com.hotel.dao.BookingDAO;
import com.hotel.dao.PackageDAO;
import com.hotel.model.Package;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PackageService {

    private final IPackageDAO packageDAO;
    private final IBookingDAO bookingDAO;

    public PackageService() {
        this(new PackageDAO(), new BookingDAO());
    }

    public PackageService(IPackageDAO packageDAO) {
        if (packageDAO == null) {
            throw new IllegalArgumentException("PackageDAO cannot be null.");
        }
        this.packageDAO = packageDAO;
        this.bookingDAO = null;
    }

    public PackageService(IPackageDAO packageDAO, IBookingDAO bookingDAO) {
        if (packageDAO == null) {
            throw new IllegalArgumentException("PackageDAO cannot be null.");
        }
        if (bookingDAO == null) {
            throw new IllegalArgumentException("BookingDAO cannot be null.");
        }
        this.packageDAO = packageDAO;
        this.bookingDAO = bookingDAO;
    }

    // ================= CRUD Operations =================

    public void createPackage(Package pkg) {
        if (pkg == null) {
            throw new IllegalArgumentException("Package cannot be null.");
        }
        validatePackage(pkg);
        if (pkg.getIncludedMeals() == null) {
            pkg.setIncludedMeals(new ArrayList<>());
        }
        packageDAO.save(pkg);
    }

    public Package getPackageById(int id) {
        return packageDAO.findById(id);
    }

    public List<Package> getAllPackages() {
        return packageDAO.findAll();
    }

    public Package updatePackage(Package pkg) {
        if (pkg == null) {
            throw new IllegalArgumentException("Package cannot be null.");
        }
        validatePackage(pkg);

        Package existing = packageDAO.findById(pkg.getPackageId());
        if (existing == null) {
            throw new IllegalArgumentException("Package not found with ID: " + pkg.getPackageId());
        }
        existing.setName(pkg.getName().trim());
        existing.setPrice(pkg.getPrice());
        existing.setDescription(pkg.getDescription());
        if (pkg.getIncludedMeals() != null) {
            existing.setIncludedMeals(new ArrayList<>(pkg.getIncludedMeals()));
        }
        return packageDAO.update(existing);
    }

    public void deletePackage(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Package ID must be positive.");
        }
        Package existing = packageDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Package not found with ID: " + id);
        }
        if (packageDAO.hasBookingHistory(id) || (bookingDAO != null && bookingDAO.hasPackageBookingHistory(id))) {
            throw new IllegalStateException("Cannot delete Package ID " + id + " because it is referenced in booking history.");
        }
        packageDAO.deleteById(id);
    }

    // ================= Additional UML Methods =================

    public List<String> getIncludedMeals(int packageId) {
        Package existing = packageDAO.findById(packageId);
        if (existing == null) {
            throw new IllegalArgumentException("Package not found with ID: " + packageId);
        }
        return existing.getIncludedMeals() != null ? new ArrayList<>(existing.getIncludedMeals()) : new ArrayList<>();
    }

    public BigDecimal calculateEffectivePrice(int packageId, LocalDate bookingDate) {
        if (bookingDate == null) {
            throw new IllegalArgumentException("Booking date cannot be null.");
        }

        Package existing = packageDAO.findById(packageId);
        if (existing == null) {
            throw new IllegalArgumentException("Package not found with ID: " + packageId);
        }

        // Return current package price if no special seasonal pricing rule exists
        return existing.getPrice();
    }

    // ================= Validation Helpers =================

    private void validatePackage(Package pkg) {
        if (pkg.getName() == null || pkg.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Package name cannot be null or empty.");
        }
        if (pkg.getPrice() == null) {
            throw new IllegalArgumentException("Package price cannot be null.");
        }
        if (pkg.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Package price cannot be negative.");
        }
    }
}
