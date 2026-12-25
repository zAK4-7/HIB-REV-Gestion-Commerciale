package org.example.util;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

/**
 * Singleton JPA bootstrap. The factory is expensive to build, so it is created
 * once per JVM and shared by every DAO.
 */
public final class JpaUtil {

    private static final EntityManagerFactory EMF =
            Persistence.createEntityManagerFactory("CommercialPU");

    public static EntityManagerFactory getFactory() {
        return EMF;
    }

    public static void shutdown() {
        if (EMF.isOpen()) {
            EMF.close();
        }
    }

    private JpaUtil() {
    }
}
