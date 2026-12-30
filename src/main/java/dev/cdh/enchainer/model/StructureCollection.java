package dev.cdh.enchainer.model;

import java.util.ArrayList;
import java.util.List;

/** A named collection of RNA 2D structures. */
public final class StructureCollection {
    private String name;
    private final List<RnaStructure> structures = new ArrayList<>();

    public StructureCollection(String name) {
        this.name = (name == null || name.isBlank()) ? "Untitled collection" : name.trim();
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        if (name != null && !name.isBlank()) this.name = name.trim();
    }

    public List<RnaStructure> structures() {
        return structures;
    }

    public void add(RnaStructure structure) {
        structures.add(structure);
    }

    public void remove(RnaStructure structure) {
        structures.remove(structure);
    }

    @Override
    public String toString() {
        return name;
    }
}
