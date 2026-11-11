package com.hotel.dao;

import com.hotel.Idao.IPackageDAO;
import com.hotel.model.Package;
import com.hotel.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class PackageDAO extends GenericDAO<Package> implements IPackageDAO {

    public PackageDAO() {
        super(Package.class);
    }

    @Override
    public Package findById(int id) {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            Package pkg = em.find(Package.class, id);
            if (pkg != null) {
                initializePackageCollections(pkg);
            }
            return pkg;
        } finally {
            em.close();
        }
    }

    @Override
    public List<Package> findAll() {
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT p FROM Package p";
            List<Package> packages = em.createQuery(jpql, Package.class).getResultList();
            for (Package pkg : packages) {
                initializePackageCollections(pkg);
            }
            return packages;
        } finally {
            em.close();
        }
    }

    private void initializePackageCollections(Package pkg) {
        if (pkg.getIncludedMeals() != null) {
            pkg.getIncludedMeals().size();
        }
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
        if (packageId <= 0) {
            return false;
        }
        EntityManager em = JPAUtil.getEntityManagerFactory().createEntityManager();
        try {
            String jpql = "SELECT COUNT(bp) FROM BookingPackage bp WHERE bp.packageEntity.packageId = :packageId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("packageId", packageId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }
}

