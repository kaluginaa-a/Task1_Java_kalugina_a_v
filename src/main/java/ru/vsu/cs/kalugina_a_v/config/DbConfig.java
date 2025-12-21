package ru.vsu.cs.kalugina_a_v.config;

public record DbConfig(String url, String user, String password) {
    public static DbConfig fromEnv() {
        String url = System.getenv("BATTLE_DB_URL");
        if (url == null || url.isBlank()) url = "jdbc:sqlite:battlefield.db";
        String user = System.getenv("BATTLE_DB_USER");
        String pass = System.getenv("BATTLE_DB_PASSWORD");
        return new DbConfig(url, user, pass);
    }
}
