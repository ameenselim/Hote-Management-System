package com.hotel.util;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

public class JPAUtil
{

    // Create an EntityManagerFactory when the class is loaded
    private static final EntityManagerFactory emf = Persistence.createEntityManagerFactory("HotelPU");
    private JPAUtil()
    {
    }
    // Provide a method to access the EntityManagerFactory
    public static EntityManagerFactory getEntityManagerFactory()
    {
        return emf;
    }
    public static void close()
    {
        if(emf.isOpen())
        {
            emf.close();
        }
    }
}
