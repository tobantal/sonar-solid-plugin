package ru.company.demo;

import java.util.List;

/** Контрольный класс: полная реализация контракта, чист по ISP/LSP; помечается только DIP (наследование класса). */
public class RuleCrudServiceImpl extends BaseCrudService<Long, String> {

    @Override
    public String read(Long id) {
        return "rule-" + id;
    }

    @Override
    public List<String> readAll() {
        return List.of("rule-1", "rule-2");
    }

    @Override
    public void save(String entity) {
        System.out.println("saved " + entity);
    }

    @Override
    public void update(String entity) {
        System.out.println("updated " + entity);
    }

    @Override
    public void delete(Long id) {
        System.out.println("deleted " + id);
    }
}
