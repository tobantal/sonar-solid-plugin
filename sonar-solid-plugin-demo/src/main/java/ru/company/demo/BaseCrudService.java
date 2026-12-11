package ru.company.demo;

import java.util.List;

/** Толстый абстрактный базовый класс CRUD: навязывает наследникам полный набор операций. Источник нарушений ISP/LSP в наследниках и DIP (верхушка иерархии - класс, не интерфейс). */
public abstract class BaseCrudService<ID, T> {

    public abstract T read(ID id);

    public abstract List<T> readAll();

    public abstract void save(T entity);

    public abstract void update(T entity);

    public abstract void delete(ID id);
}
