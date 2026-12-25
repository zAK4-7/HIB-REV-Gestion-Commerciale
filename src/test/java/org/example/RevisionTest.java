package org.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.example.entities.Categorie;
import org.example.entities.Client;
import org.example.entities.Commande;
import org.example.entities.Fournisseur;
import org.example.entities.Produit;
import org.example.entities.User;
import org.example.service.CommandeService;
import org.example.service.CrudService;
import org.example.service.QueryService;
import org.example.util.JpaUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

/**
 * Integration tests against a real H2 database. The persistence unit is
 * bootstrapped once per JVM, the data is reset before every test.
 */
class RevisionTest {

    private CrudService<Categorie, Long> categories;
    private CrudService<Produit, Long> produits;
    private CrudService<Client, Long> clients;
    private CrudService<Fournisseur, Long> fournisseurs;
    private QueryService queries;

    @AfterAll
    static void shutdown() {
        JpaUtil.shutdown();
    }

    @BeforeEach
    void reset() {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.createQuery("delete from CommandeProduit").executeUpdate();
            em.createQuery("delete from Commande").executeUpdate();
            em.createQuery("delete from Produit").executeUpdate();
            em.createQuery("delete from Categorie").executeUpdate();
            em.createQuery("delete from Client").executeUpdate();
            em.createQuery("delete from Fournisseur").executeUpdate();
            tx.commit();
        } finally {
            em.close();
        }
        categories = new CrudService<>(Categorie.class);
        produits = new CrudService<>(Produit.class);
        clients = new CrudService<>(Client.class);
        fournisseurs = new CrudService<>(Fournisseur.class);
        queries = new QueryService();
    }

    // ------------------------------------------------------------- generic CRUD

    @Test
    void createAssignsAnId() {
        Categorie cat = categories.create(new Categorie("Informatique"));
        assertNotNull(cat.getId());
        assertEquals(1, categories.count());
    }

    @Test
    void findByIdReturnsTheEntity() {
        Categorie cat = categories.create(new Categorie("Papeterie"));
        assertTrue(categories.getById(cat.getId()).isPresent());
        assertEquals("Papeterie", categories.getById(cat.getId()).orElseThrow().getNom());
    }

    @Test
    void updateChangesTheStoredValue() {
        Categorie cat = categories.create(new Categorie("Bureau"));
        cat.setNom("Mobilier");
        categories.update(cat);

        assertEquals("Mobilier", categories.getById(cat.getId()).orElseThrow().getNom());
    }

    @Test
    void deleteRemovesTheEntity() {
        Categorie cat = categories.create(new Categorie("Temporaire"));
        categories.delete(cat);
        assertTrue(categories.getById(cat.getId()).isEmpty());
    }

    @Test
    void createRejectsNull() {
        assertThrows(IllegalArgumentException.class, () -> categories.create(null));
    }

    @Test
    void duplicateCategoryNameIsRejectedByTheUniqueConstraint() {
        categories.create(new Categorie("Unique"));
        assertThrows(RuntimeException.class, () -> categories.create(new Categorie("Unique")));
    }

    // ------------------------------------------------------------- named queries

    @Test
    void findByCategorieReturnsOnlyItsProduits() {
        Categorie info = categories.create(new Categorie("Informatique"));
        Categorie paper = categories.create(new Categorie("Papeterie"));
        produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
        produits.create(new Produit("Souris", new BigDecimal("19.90"), info));
        produits.create(new Produit("Stylo", new BigDecimal("1.20"), paper));

        List<Produit> result = queries.findProduitsByCategorie(info.getId());

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(p -> p.getCategorie().getId().equals(info.getId())));
    }

    @Test
    void searchByLibelleIsCaseInsensitive() {
        Categorie info = categories.create(new Categorie("Informatique"));
        produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
        produits.create(new Produit("Souris", new BigDecimal("19.90"), info));

        assertEquals(1, queries.searchByLibelle("CLAV").size());
    }

    // ------------------------------------------------------------------ criteria

    @Test
    void criteriaFiltersByPriceRange() {
        Categorie info = categories.create(new Categorie("Informatique"));
        produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
        produits.create(new Produit("Souris", new BigDecimal("19.90"), info));
        produits.create(new Produit("Ecran", new BigDecimal("199.00"), info));

        List<Produit> result = queries.search(null, new BigDecimal("10"), new BigDecimal("60"), null);

        assertEquals(2, result.size());
    }

    @Test
    void criteriaFiltersByCategoryName() {
        Categorie info = categories.create(new Categorie("Informatique"));
        Categorie paper = categories.create(new Categorie("Papeterie"));
        produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
        produits.create(new Produit("Stylo", new BigDecimal("1.20"), paper));

        List<Produit> result = queries.search(null, null, null, "papeterie");

        assertEquals(1, result.size());
        assertEquals("Stylo", result.get(0).getLibelle());
    }

    @Test
    void criteriaCombinesEveryFilter() {
        Categorie info = categories.create(new Categorie("Informatique"));
        produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
        produits.create(new Produit("Souris", new BigDecimal("19.90"), info));
        produits.create(new Produit("Ecran", new BigDecimal("199.00"), info));

        List<Produit> result = queries.search("ou", new BigDecimal("10"), new BigDecimal("30"), "informatique");

        assertEquals(1, result.size());
        assertEquals("Souris", result.get(0).getLibelle());
    }

    @Test
    void criteriaWithNoFilterReturnsEverything() {
        Categorie info = categories.create(new Categorie("Informatique"));
        produits.create(new Produit("A", new BigDecimal("1"), info));
        produits.create(new Produit("B", new BigDecimal("2"), info));

        assertEquals(2, queries.search(null, null, null, null).size());
    }

    // ---------------------------------------------------------------- pagination

    @Test
    void paginationSplitsTheResultSet() {
        Categorie info = categories.create(new Categorie("Informatique"));
        for (int i = 1; i <= 5; i++) {
            produits.create(new Produit("P" + i, BigDecimal.valueOf(i), info));
        }

        assertEquals(2, queries.findPage(1, 2).size());
        assertEquals(2, queries.findPage(2, 2).size());
        assertEquals(1, queries.findPage(3, 2).size());
        assertTrue(queries.findPage(4, 2).isEmpty());
    }

    @Test
    void paginationRejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> queries.findPage(0, 10));
        assertThrows(IllegalArgumentException.class, () -> queries.findPage(1, 0));
    }

    // ------------------------------------------------------- JOINED inheritance

    @Test
    void joinedInheritanceKeepsSubtypesDistinct() {
        clients.create(new Client("Alice", "alice@test.io", LocalDate.of(2024, 1, 15)));
        clients.create(new Client("Bob", "bob@test.io", LocalDate.of(2024, 2, 20)));
        fournisseurs.create(new Fournisseur("TechDistrib", "td@test.io", "12 rue des Lilas"));

        List<User> all = queries.findAllUsers();
        assertEquals(3, all.size());
        assertEquals(2, queries.findClients().size());
        assertEquals(1, queries.findFournisseurs().size());
        assertTrue(all.stream().anyMatch(u -> u instanceof Client));
        assertTrue(all.stream().anyMatch(u -> u instanceof Fournisseur));
    }

    @Test
    void polymorphismReturnsTheRightSubtype() {
        clients.create(new Client("Alice", "alice2@test.io", LocalDate.of(2024, 1, 15)));

        User user = queries.findAllUsers().get(0);

        assertTrue(user instanceof Client);
        assertEquals(LocalDate.of(2024, 1, 15), ((Client) user).getDateInscription());
    }

    // ------------------------------------------------------------ composite key

    @Test
    void orderWithTwoLinesIsPersisted() {
        Categorie info = categories.create(new Categorie("Informatique"));
        Produit clavier = produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
        Produit stylo = produits.create(new Produit("Stylo", new BigDecimal("1.20"), info));

        Commande commande = new CommandeService().createOrder(LocalDate.of(2024, 6, 12), List.of(
                new CommandeService.Ligne(clavier.getId(), 3),
                new CommandeService.Ligne(stylo.getId(), 10)));

        assertNotNull(commande.getId());
        assertEquals(2, commande.getLignes().size());
    }

    @Test
    void orderRejectsEmptyLines() {
        assertThrows(IllegalArgumentException.class,
                () -> new CommandeService().createOrder(LocalDate.now(), List.of()));
    }

    @Test
    void orderRejectsNonPositiveQuantity() {
        Categorie info = categories.create(new Categorie("Informatique"));
        Produit clavier = produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));

        assertThrows(IllegalArgumentException.class,
                () -> new CommandeService().createOrder(LocalDate.now(),
                        List.of(new CommandeService.Ligne(clavier.getId(), 0))));
    }

    // ---------------------------------------------------------------- reporting

    @Test
    void turnoverAggregatesPriceTimesQuantityPerCategory() {
        Categorie info = categories.create(new Categorie("Informatique"));
        Categorie paper = categories.create(new Categorie("Papeterie"));
        Produit clavier = produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
        Produit stylo = produits.create(new Produit("Stylo", new BigDecimal("1.20"), paper));

        new CommandeService().createOrder(LocalDate.of(2024, 6, 12), List.of(
                new CommandeService.Ligne(clavier.getId(), 3),
                new CommandeService.Ligne(stylo.getId(), 10)));

        Map<String, BigDecimal> report = queries.chiffreAffairesParCategorie(2024, 6);

        assertEquals(2, report.size());
        assertEquals(0, new BigDecimal("149.97").compareTo(report.get("Informatique")));
        assertEquals(0, new BigDecimal("12.00").compareTo(report.get("Papeterie")));
    }

    @Test
    void turnoverIsEmptyForAMonthWithoutOrders() {
        Categorie info = categories.create(new Categorie("Informatique"));
        Produit clavier = produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
        new CommandeService().createOrder(LocalDate.of(2024, 6, 12),
                List.of(new CommandeService.Ligne(clavier.getId(), 1)));

        assertTrue(queries.chiffreAffairesParCategorie(2024, 7).isEmpty());
    }
}
