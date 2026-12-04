package ru.kazan.weapons.items;

public enum Rarity {
    COMMON("Обычное", "<gray>"),
    UNCOMMON("Необычное", "<green>"),
    RARE("Редкое", "<aqua>"),
    EPIC("Эпическое", "<light_purple>"),
    LEGENDARY("Легендарное", "<gold>");

    private final String title;
    private final String color;

    Rarity(String title, String color) {
        this.title = title;
        this.color = color;
    }

    public String title() {
        return title;
    }

    public String color() {
        return color;
    }
}
