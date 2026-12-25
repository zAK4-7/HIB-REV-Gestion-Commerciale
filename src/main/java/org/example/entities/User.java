package org.example.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.Table;

/**
 * Abstract root of the user hierarchy. JOINED creates one table per class:
 * "users" holds the shared columns, "clients" and "fournisseurs" only their own.
 * A query on User triggers the joins automatically.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.JOINED)
@NamedQuery(name = "User.findAll", query = "SELECT u FROM User u ORDER BY u.nom")
@NamedQuery(name = "User.findClients", query = "SELECT c FROM Client c ORDER BY c.nom")
@NamedQuery(name = "User.findFournisseurs", query = "SELECT f FROM Fournisseur f ORDER BY f.nom")
public abstract class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 150, unique = true)
    private String email;

    protected User() {
    }

    protected User(String nom, String email) {
        this.nom = nom;
        this.email = email;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", nom='" + nom + "'}";
    }
}
