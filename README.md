# Révision — Gestion commerciale avec Hibernate & JPA

Projet de révision couvrant l'ensemble du cours : GenericDAO, service CRUD générique, relations JPA, requêtes avancées, héritage JOINED, clé composée et rapport d'agrégation.

## Résultat d'exécution

```
=== 1. Generic CRUD: creating categories ===
  created: Categorie{id=1, nom='Informatique'}, Categorie{id=2, nom='Papeterie'}, Categorie{id=3, nom='Bureau'}
  count = 3

=== 2. Produits with ManyToOne ===
  created: Produit{id=1, libelle='Clavier', prix=49.99}, ... Produit{id=4, libelle='Chaise', prix=89.00}

=== 3. Named query: produits of Informatique ===
  - Produit{id=1, libelle='Clavier', prix=49.99}
  - Produit{id=2, libelle='Souris', prix=19.90}

=== 4. Named query: libelle contains "ou" ===
  - Produit{id=2, libelle='Souris', prix=19.90}

=== 5. Criteria: prix between 10 and 60 ===
  - Produit{id=1, libelle='Clavier', prix=49.99}
  - Produit{id=2, libelle='Souris', prix=19.90}

=== 6. Criteria: category Papeterie only ===
  - Produit{id=3, libelle='Stylo', prix=1.20}

=== 7. Pagination (2 per page) ===
  page 1 -> [Clavier, Souris]
  page 2 -> [Stylo, Chaise]

=== 8. JOINED inheritance ===
  all users:
    Client{id=1, nom='Alice'}
    Client{id=2, nom='Bob'}
    Fournisseur{id=3, nom='TechDistrib'}
  clients only: [Client{id=1, nom='Alice'}, Client{id=2, nom='Bob'}]
  fournisseurs only: [Fournisseur{id=3, nom='TechDistrib'}]

=== 9. Composite key: order with two lines ===
  commande id = 1, lignes = 2

=== 10. Turnover report per category (2024-06) ===
  Informatique : 149.97
  Papeterie : 12.00
```

Le rapport de CA est vérifiable à la main : `Clavier 49.99 × 3 = 149.97` et `Stylo 1.20 × 10 = 12.00`.

## Structure

```
src/main/java/org/example/
├── entities/     Categorie, Produit, User (JOINED), Client, Fournisseur,
│                 Commande, CommandeProduit, CommandeProduitPK
├── dao/          GenericDAO<T, ID> — CRUD générique
├── service/      CrudService<T, ID>, CommandeService, QueryService
├── util/         JpaUtil (EntityManagerFactory singleton)
└── App.java      démonstration des 10 scénarios
src/main/resources/META-INF/persistence.xml
```

## Choix techniques

**GenericDAO** — chaque méthode ouvre son `EntityManager`, démarre une transaction pour les écritures, `rollback` sur exception et ferme toujours dans un `finally` :

```java
public T create(T entity) {
    EntityManager em = JpaUtil.getFactory().createEntityManager();
    EntityTransaction tx = em.getTransaction();
    try {
        tx.begin();
        em.persist(entity);
        tx.commit();
        return entity;
    } catch (RuntimeException ex) {
        if (tx.isActive()) tx.rollback();
        throw ex;
    } finally {
        em.close();
    }
}
```

**Héritage JOINED** — `User` abstrait, `Client` et `Fournisseur` en sous-tables. Une requête sur `User` produit automatiquement les jointures, et Hibernate retourne les bons sous-types (vérifié par `polymorphismReturnsTheRightSubtype`).

**Clé composée N:N** — `CommandeProduitPK` en `@Embeddable` avec `equals`/`hashCode`, et `@MapsId` qui réutilise les identifiants parents sans colonne supplémentaire.

**Rapport de CA** — agrégation Criteria `sum(prix × quantité)` groupée par catégorie, avec un filtre sur le mois :

```java
var amount = cb.prod(produit.get("prix"), line.get("quantite"));
cq.multiselect(categorie.get("nom"), cb.sum(amount));
cq.where(cb.greaterThanOrEqualTo(commande.get("dateCommande"), from),
         cb.lessThan(commande.get("dateCommande"), to));
cq.groupBy(categorie.get("nom"));
```

## Installation

```bash
mvn clean test      # 21 tests
mvn exec:java       # démonstration
```

Base H2 en mémoire. Pour passer à MySQL : changer `jakarta.persistence.jdbc.url` et `hibernate.dialect` dans `persistence.xml` (le connecteur MySQL est déjà dans le `pom.xml`).

## Tests (21)

| Domaine | Couverture |
|---|---|
| CRUD générique | création + id, lecture, mise à jour, suppression, entité nulle, contrainte d'unicité |
| Named queries | produits par catégorie, recherche insensible à la casse |
| Criteria | plage de prix, nom de catégorie, combinaison de filtres, aucun filtre |
| Pagination | découpage sur 5 éléments, arguments invalides |
| Héritage JOINED | sous-types distincts, polymorphisme correct |
| Clé composée | commande à 2 lignes, lignes vides, quantité non positive |
| Rapport | agrégation exacte, mois sans commande |

## Points durs rencontrés

- **Le TP cible `javax.persistence` 2.2 + Hibernate 5.6 + MySQL**, qui ne compile pas sur JDK 17. Projet en **Jakarta Persistence 3.1 + Hibernate 6.5 + H2**, code JPA identique.
- **`detached entity passed to persist: Produit`** : `commande.addProduit(clavier, 3)` avec un `Produit` créé dans une transaction précédente. La cascade `persist` refuse une entité détachée. Corrigé par un `CommandeService` qui résout les produits avec `em.getReference(Produit.class, id)` dans le **même** contexte de persistance que la commande.
- **`CommandeProduitPK` doit implémenter `equals`/`hashCode`**, sinon Hibernate ne retrouve pas l'entité dans le contexte et duplique les lignes.
- **La clé de `CommandeProduit` ne peut pas être construite dans le constructeur** avec `commande.getId()` : l'id n'existe pas encore au moment de `addProduit`. `@MapsId` s'en charge au flush.
- **`orphanRemoval = true` + `cascade = ALL` sur `Categorie.produits`** : supprimer un produit de la collection le supprime physiquement. Indispensable pour éviter les lignes orphelines.
- **La suppression dans les tests doit suivre l'ordre des dépendances** (`CommandeProduit` → `Commande` → `Produit` → `Categorie`), sinon violation de clé étrangère.
