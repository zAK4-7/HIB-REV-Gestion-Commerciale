package org.example.service;

import java.time.LocalDate;
import java.util.List;

import org.example.entities.Commande;
import org.example.entities.Produit;
import org.example.util.JpaUtil;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

/**
 * Order creation. The products are resolved with getReference inside the same
 * persistence context as the Commande, otherwise a detached Produit cannot be
 * cascaded through persist.
 */
public class CommandeService {

    /** One line of the order: product id and quantity. */
    public record Ligne(Long produitId, int quantite) {
    }

    public Commande createOrder(LocalDate date, List<Ligne> lignes) {
        if (lignes == null || lignes.isEmpty()) {
            throw new IllegalArgumentException("Une commande doit contenir au moins une ligne");
        }

        EntityManager em = JpaUtil.getFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Commande commande = new Commande(date);
            em.persist(commande);

            for (Ligne ligne : lignes) {
                if (ligne.quantite() <= 0) {
                    throw new IllegalArgumentException("La quantite doit etre strictement positive");
                }
                // getReference returns a managed proxy: no select, no detached instance
                Produit produit = em.getReference(Produit.class, ligne.produitId());
                commande.addProduit(produit, ligne.quantite());
            }

            tx.commit();
            return commande;
        } catch (RuntimeException ex) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }
}
