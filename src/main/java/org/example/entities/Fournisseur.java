package org.example.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Supplier subtype: only its own column lives in the "fournisseurs" table. */
@Entity
@Table(name = "fournisseurs")
public class Fournisseur extends User {

    @Column(name = "adresse", length = 200)
    private String adresse;

    public Fournisseur() {
    }

    public Fournisseur(String nom, String email, String adresse) {
        super(nom, email);
        this.adresse = adresse;
    }

    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }
}
