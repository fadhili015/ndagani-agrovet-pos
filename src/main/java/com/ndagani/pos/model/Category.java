package com.ndagani.pos.model;

/**
 * A product category — for example "Seeds", "Fertilizer", "Animal Feeds"
 * or "Veterinary Drugs". The four initial categories match the product
 * lines named in the case study.
 *
 * <p>Categories are referenced by {@link Product#getCategoryId()} and are
 * shown in the JavaFX POS client's category list so cashiers can quickly
 * narrow the visible products.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class Category {

    private int id;
    private String name;
    private String description;

    public Category() {
    }

    public Category(int id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    @Override
    public String toString() {
        return name;
    }
}
