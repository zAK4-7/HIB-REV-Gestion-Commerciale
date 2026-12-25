package org.example.service;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;

import org.example.dao.GenericDAO;

/**
 * Generic CRUD service: adds the input validation that must not live in the
 * DAO, and delegates the persistence work to GenericDAO.
 */
public class CrudService<T, ID extends Serializable> {

    private final GenericDAO<T, ID> dao;

    public CrudService(Class<T> entityClass) {
        this.dao = new GenericDAO<>(entityClass);
    }

    public Optional<T> getById(ID id) {
        if (id == null) {
            throw new IllegalArgumentException("L identifiant ne doit pas etre nul");
        }
        return dao.find(id);
    }

    public List<T> getAll() {
        return dao.findAll();
    }

    public long count() {
        return dao.count();
    }

    public T create(T entity) {
        if (entity == null) {
            throw new IllegalArgumentException("L entite ne doit pas etre nulle");
        }
        return dao.create(entity);
    }

    public T update(T entity) {
        if (entity == null) {
            throw new IllegalArgumentException("L entite ne doit pas etre nulle");
        }
        return dao.update(entity);
    }

    public void delete(T entity) {
        if (entity == null) {
            throw new IllegalArgumentException("L entite ne doit pas etre nulle");
        }
        dao.delete(entity);
    }

    public void deleteById(ID id) {
        dao.deleteById(id);
    }
}
