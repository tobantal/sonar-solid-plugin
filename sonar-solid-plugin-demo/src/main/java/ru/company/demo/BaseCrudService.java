package ru.company.demo;

import java.util.List;

public abstract class BaseCrudService<ID, T> {

    public abstract T read(ID id);

    public abstract List<T> readAll();

    public abstract void save(T entity);

    public abstract void update(T entity);

    public abstract void delete(ID id);
}
