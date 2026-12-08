package ru.company.demo;

import java.util.List;

public class OperationCrudServiceImpl extends BaseCrudService<Long, String> {

    @Override
    public String read(Long id) {
        return "operation-" + id;
    }

    @Override
    public List<String> readAll() {
        return List.of("operation-1", "operation-2");
    }

    @Override
    public void save(String entity) {
        System.out.println("saved " + entity);
    }

    @Override
    public void update(String entity) {
        throw new IllegalStateException("OperationCrudServiceImpl is read-only");
    }

    @Override
    public void delete(Long id) {
        throw new UnsupportedOperationException("OperationCrudServiceImpl is read-only");
    }
}
