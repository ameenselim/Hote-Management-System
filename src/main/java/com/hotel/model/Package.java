package com.hotel.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "packages")
public class  Package {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int packageId;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    // Meals associated with each package
    @ElementCollection
    @CollectionTable(
            name = "PackageMeals",
            joinColumns = @JoinColumn(name = "packageId")
    )
    private List<String> includedMeals = new ArrayList<>();

    // Default Constructor
    public Package() {
    }

    // Parameterized Constructor
    public Package(String name, String description, BigDecimal price) {
        this.name = name;
        this.description = description;
        this.price = price;
    }

    // Parameterized Constructor with included meals
    public Package(String name, String description, BigDecimal price, List<String> includedMeals) {
        this.name = name;
        this.description = description;
        this.price = price;
        this.includedMeals = includedMeals != null ? includedMeals : new ArrayList<>();
    }

    // Getters and Setters

    public int getPackageId() {
        return packageId;
    }

    public void setPackageId(int packageId) {
        this.packageId = packageId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public List<String> getIncludedMeals() {
        return includedMeals;
    }

    public void setIncludedMeals(List<String> includedMeals) {
        this.includedMeals = includedMeals;
    }

    // Backward-compatible delegates for meals
    public List<String> getMeals() {
        return includedMeals;
    }

    public void setMeals(List<String> meals) {
        this.includedMeals = meals;
    }

    @Override
    public String toString() {
        return "Package{" +
                "packageId=" + packageId +
                ", name='" + name + '\'' +
                ", description='" + description + '\'' +
                ", price=" + price +
                ", includedMeals=" + includedMeals +
                '}';
    }
}
