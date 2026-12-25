package org.example;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.example.entities.Categorie;
import org.example.entities.Client;
import org.example.entities.Commande;
import org.example.entities.Fournisseur;
import org.example.entities.Produit;
import org.example.service.CommandeService;
import org.example.service.CrudService;
import org.example.service.QueryService;
import org.example.util.JpaUtil;

/**
 * Demonstration of every layer: generic CRUD, named queries, Criteria search,
 * pagination, JOINED hierarchy and the turnover report.
 */
public final class App {

    public static void main(String[] args) {
        try {
            CrudService<Categorie, Long> categories = new CrudService<>(Categorie.class);
            CrudService<Produit, Long> produits = new CrudService<>(Produit.class);
            CrudService<Client, Long> clients = new CrudService<>(Client.class);
            CrudService<Fournisseur, Long> fournisseurs = new CrudService<>(Fournisseur.class);
            CrudService<Commande, Long> commandes = new CrudService<>(Commande.class);
            QueryService queries = new QueryService();

            System.out.println("=== 1. Generic CRUD: creating categories ===");
            Categorie info = categories.create(new Categorie("Informatique"));
            Categorie paper = categories.create(new Categorie("Papeterie"));
            Categorie bureau = categories.create(new Categorie("Bureau"));
            System.out.println("  created: " + info + ", " + paper + ", " + bureau);
            System.out.println("  count = " + categories.count());

            System.out.println();
            System.out.println("=== 2. Produits with ManyToOne ===");
            Produit clavier = produits.create(new Produit("Clavier", new BigDecimal("49.99"), info));
            Produit souris = produits.create(new Produit("Souris", new BigDecimal("19.90"), info));
            Produit stylo = produits.create(new Produit("Stylo", new BigDecimal("1.20"), paper));
            Produit chaise = produits.create(new Produit("Chaise", new BigDecimal("89.00"), bureau));
            System.out.println("  created: " + clavier + ", " + souris + ", " + stylo + ", " + chaise);

            System.out.println();
            System.out.println("=== 3. Named query: produits of Informatique ===");
            queries.findProduitsByCategorie(info.getId()).forEach(p -> System.out.println("  - " + p));

            System.out.println();
            System.out.println("=== 4. Named query: libelle contains \"" + "ou" + "\" ===");
            queries.searchByLibelle("ou").forEach(p -> System.out.println("  - " + p));

            System.out.println();
            System.out.println("=== 5. Criteria: prix between 10 and 60 ===");
            queries.search(null, new BigDecimal("10"), new BigDecimal("60"), null)
                    .forEach(p -> System.out.println("  - " + p));

            System.out.println();
            System.out.println("=== 6. Criteria: category Papeterie only ===");
            queries.search(null, null, null, "papeterie")
                    .forEach(p -> System.out.println("  - " + p));

            System.out.println();
            System.out.println("=== 7. Pagination (2 per page) ===");
            int page = 1;
            while (true) {
                List<Produit> chunk = queries.findPage(page, 2);
                if (chunk.isEmpty()) {
                    break;
                }
                System.out.println("  page " + page + " -> " + chunk.stream().map(Produit::getLibelle).toList());
                page++;
            }

            System.out.println();
            System.out.println("=== 8. JOINED inheritance ===");
            clients.create(new Client("Alice", "alice@shop.test", LocalDate.of(2024, 1, 15)));
            clients.create(new Client("Bob", "bob@shop.test", LocalDate.of(2024, 3, 2)));
            fournisseurs.create(new Fournisseur("TechDistrib", "contact@techdistrib.test", "12 rue des Lilas"));
            System.out.println("  all users:");
            queries.findAllUsers().forEach(u -> System.out.println("    " + u));
            System.out.println("  clients only: " + queries.findClients());
            System.out.println("  fournisseurs only: " + queries.findFournisseurs());

            System.out.println();
            System.out.println("=== 9. Composite key: order with two lines ===");
            CommandeService commandeService = new CommandeService();
            Commande commande = commandeService.createOrder(LocalDate.of(2024, 6, 12), List.of(
                    new CommandeService.Ligne(clavier.getId(), 3),
                    new CommandeService.Ligne(stylo.getId(), 10)));

            System.out.println("  commande id = " + commande.getId()
                    + ", lignes = " + commande.getLignes().size());
            commande.getLignes().forEach(l -> System.out.println("    produit " + l.getProduit().getId() + " x" + l.getQuantite()));

            System.out.println();
            System.out.println("=== 10. Turnover report per category (2024-06) ===");
            Map<String, BigDecimal> report = queries.chiffreAffairesParCategorie(2024, 6);
            if (report.isEmpty()) {
                System.out.println("  (no order this month)");
            }
            report.forEach((cat, total) -> System.out.println("  " + cat + " : " + total));

        } finally {
            JpaUtil.shutdown();
        }
    }

    private App() {
    }
}
