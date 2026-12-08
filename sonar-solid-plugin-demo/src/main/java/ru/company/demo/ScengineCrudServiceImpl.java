package ru.company.demo;

import java.util.List;

public class ScengineCrudServiceImpl extends BaseCrudService<Long, String> {

    @Override
    public String read(Long id) {
        return "scengine-" + id;
    }

    @Override
    public List<String> readAll() {
        return List.of("scengine-1", "scengine-2");
    }

    @Override
    public void save(String entity) {
    }

    @Override
    public void update(String entity) {
    }

    @Override
    public void delete(Long id) {
    }
}
