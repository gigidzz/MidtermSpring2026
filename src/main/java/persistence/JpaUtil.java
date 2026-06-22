package persistence;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

/** Bootstraps the JPA persistence units declared in META-INF/persistence.xml. */
public final class JpaUtil {

    private JpaUtil() {
    }

    public static EntityManagerFactory createFactory(String persistenceUnitName) {
        return Persistence.createEntityManagerFactory(persistenceUnitName);
    }
}
