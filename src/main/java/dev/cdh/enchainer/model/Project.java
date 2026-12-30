package dev.cdh.enchainer.model;

import java.util.ArrayList;
import java.util.List;

/** A project gathering any number of structure collections. */
public final class Project {
    private String name;
    private final List<StructureCollection> collections = new ArrayList<>();

    public Project(String name) {
        this.name = (name == null || name.isBlank()) ? "Untitled project" : name.trim();
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        if (name != null && !name.isBlank()) this.name = name.trim();
    }

    public List<StructureCollection> collections() {
        return collections;
    }

    public StructureCollection addCollection(String collectionName) {
        StructureCollection c = new StructureCollection(collectionName);
        collections.add(c);
        return c;
    }

    public StructureCollection collectionOf(RnaStructure structure) {
        for (StructureCollection c : collections) {
            if (c.structures().contains(structure)) return c;
        }
        return null;
    }

    public int structureCount() {
        int n = 0;
        for (StructureCollection c : collections) n += c.structures().size();
        return n;
    }

    /** Returns an unused name inside a collection, e.g. "tRNA (2)". */
    public static String uniqueStructureName(StructureCollection collection, String base) {
        if (collection == null) return base;
        String candidate = base;
        int i = 2;
        while (containsName(collection, candidate)) candidate = base + " (" + i++ + ")";
        return candidate;
    }

    public static String uniqueCollectionName(Project project, String base) {
        String candidate = base;
        int i = 2;
        while (containsCollectionName(project, candidate)) candidate = base + " (" + i++ + ")";
        return candidate;
    }

    private static boolean containsName(StructureCollection collection, String name) {
        for (RnaStructure s : collection.structures()) if (s.name().equalsIgnoreCase(name)) return true;
        return false;
    }

    private static boolean containsCollectionName(Project project, String name) {
        for (StructureCollection c : project.collections()) if (c.name().equalsIgnoreCase(name)) return true;
        return false;
    }
}
