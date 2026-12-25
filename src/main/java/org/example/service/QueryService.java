package org.example.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.example.entities.Commande;
import org.example.entities.CommandeProduit;
import org.example.entities.Produit;
import org.example.entities.User;
import org.example.util.JpaUtil;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

/**
 * Read side of the application: named queries, dynamic Criteria search,
 * pagination, polymorphic query on the JOINED hierarchy, and the sales report
 * that aggregates price * quantity per category.
 */
public class QueryService {

    // ---------------------------------------------------------- named queries

    public List<Produit> findAllProduits() {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            return em.createNamedQuery("Produit.findAll", Produit.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<Produit> findProduitsByCategorie(Long categorieId) {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            return em.createNamedQuery("Produit.findByCategorie", Produit.class)
                    .setParameter("catId", categorieId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<Produit> searchByLibelle(String term) {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            return em.createNamedQuery("Produit.searchByLibelle", Produit.class)
                    .setParameter("term", term)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    // ------------------------------------------------------------- criteria

    /**
     * Dynamic search on libelle / price range / category name. Each predicate is
     * added only when the corresponding argument is provided.
     */
    public List<Produit> search(String term, BigDecimal minPrix, BigDecimal maxPrix, String categorieNom) {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Produit> cq = cb.createQuery(Produit.class);
            Root<Produit> root = cq.from(Produit.class);
            List<Predicate> predicates = new ArrayList<>();

            if (term != null && !term.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("libelle")), "%" + term.toLowerCase() + "%"));
            }
            if (minPrix != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("prix"), minPrix));
            }
            if (maxPrix != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("prix"), maxPrix));
            }
            if (categorieNom != null && !categorieNom.isBlank()) {
                Join<Produit, ?> cat = root.join("categorie", JoinType.INNER);
                predicates.add(cb.equal(cb.lower(cat.get("nom")), categorieNom.toLowerCase()));
            }

            cq.select(root).where(cb.and(predicates.toArray(new Predicate[0])))
                    .orderBy(cb.asc(root.get("libelle")));
            return em.createQuery(cq).getResultList();
        } finally {
            em.close();
        }
    }

    /** Paginated variant: page is 1-based, exactly like the lab sheet. */
    public List<Produit> findPage(int pageNumber, int pageSize) {
        if (pageNumber < 1 || pageSize < 1) {
            throw new IllegalArgumentException("pageNumber et pageSize doivent etre >= 1");
        }
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            return em.createQuery("SELECT p FROM Produit p ORDER BY p.id", Produit.class)
                    .setFirstResult((pageNumber - 1) * pageSize)
                    .setMaxResults(pageSize)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    // ------------------------------------------------------------ hierarchy

    public List<User> findAllUsers() {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            return em.createNamedQuery("User.findAll", User.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<User> findClients() {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            return new ArrayList<>(em.createNamedQuery("User.findClients", User.class).getResultList());
        } finally {
            em.close();
        }
    }

    public List<User> findFournisseurs() {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            return new ArrayList<>(em.createNamedQuery("User.findFournisseurs", User.class).getResultList());
        } finally {
            em.close();
        }
    }

    // ------------------------------------------------------------- reporting

    /**
     * Turnover per category for a given month. Uses the Criteria API with
     * sum(price * quantity) through the associative entity.
     */
    public Map<String, BigDecimal> chiffreAffairesParCategorie(int year, int month) {
        EntityManager em = JpaUtil.getFactory().createEntityManager();
        try {
            LocalDate from = LocalDate.of(year, month, 1);
            LocalDate to = from.plusMonths(1);

            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
            Root<CommandeProduit> line = cq.from(CommandeProduit.class);
            Join<CommandeProduit, Commande> commande = line.join("commande", JoinType.INNER);
            Join<CommandeProduit, Produit> produit = line.join("produit", JoinType.INNER);
            Join<Produit, ?> categorie = produit.join("categorie", JoinType.INNER);

            var amount = cb.prod(produit.get("prix"), line.get("quantite"));
            cq.multiselect(categorie.get("nom"), cb.sum(amount));
            cq.where(
                    cb.greaterThanOrEqualTo(commande.get("dateCommande"), from),
                    cb.lessThan(commande.get("dateCommande"), to));
            cq.groupBy(categorie.get("nom"));
            cq.orderBy(cb.asc(categorie.get("nom")));

            TypedQuery<Object[]> query = em.createQuery(cq);
            Map<String, BigDecimal> result = new LinkedHashMap<>();
            for (Object[] row : query.getResultList()) {
                result.put((String) row[0], (BigDecimal) row[1]);
            }
            return result;
        } finally {
            em.close();
        }
    }
}
