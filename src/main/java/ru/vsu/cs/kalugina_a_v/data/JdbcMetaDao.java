package ru.vsu.cs.kalugina_a_v.data;

import ru.vsu.cs.kalugina_a_v.models.BattlefieldMeta;

import java.sql.*;

final class JdbcMetaDao {

    BattlefieldMeta readMeta(Connection con) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT width, height FROM battlefield_meta WHERE id = 1")) {
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new BattlefieldMeta(rs.getInt("width"), rs.getInt("height"));
                }
            }
        }
        return null;
    }

    BattlefieldMeta loadOrCreate(Connection con, int width, int height) throws SQLException {
        BattlefieldMeta meta = readMeta(con);
        if (meta == null) {
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO battlefield_meta(id, width, height) VALUES(1, ?, ?)")) {
                ps.setInt(1, width);
                ps.setInt(2, height);
                ps.executeUpdate();
            }
            return new BattlefieldMeta(width, height);
        }
        return meta;
    }

    void upsertMeta(Connection con, int width, int height) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("""
                INSERT INTO battlefield_meta(id, width, height)
                VALUES (1, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                   width = excluded.width,
                   height = excluded.height
                """)) {
            ps.setInt(1, width);
            ps.setInt(2, height);
            ps.executeUpdate();
        }
    }
}
