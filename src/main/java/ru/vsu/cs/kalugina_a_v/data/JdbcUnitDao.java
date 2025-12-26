package ru.vsu.cs.kalugina_a_v.data;

import ru.vsu.cs.kalugina_a_v.models.*;

import java.lang.reflect.Field;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class JdbcUnitDao {

    private static void setEntityId(Entity e, String id) {
        try {
            Field f = Entity.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(e, id);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException("Не удалось установить id сущности через reflection", ex);
        }
    }

    private Unit mapUnit(ResultSet rs) throws SQLException {
        Position pos = new Position(rs.getInt("x"), rs.getInt("y"));
        Size size = new Size(rs.getInt("w"), rs.getInt("h"));
        Unit u = new Unit(
                rs.getString("name"),
                pos,
                size,
                rs.getInt("hp"),
                rs.getInt("speed"),
                rs.getInt("range_"),
                rs.getInt("damage")
        );
        u.alive = rs.getInt("alive") != 0;
        setEntityId(u, rs.getString("id"));
        return u;
    }

    List<Unit> listUnits(Connection con) throws SQLException {
        List<Unit> result = new ArrayList<>();
        String sql = "SELECT id, name, x, y, w, h, hp, speed, range_, damage, alive FROM units";
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) result.add(mapUnit(rs));
        }
        return result;
    }

    Optional<Unit> getUnit(Connection con, String id) throws SQLException {
        String sql = "SELECT id, name, x, y, w, h, hp, speed, range_, damage, alive FROM units WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapUnit(rs));
            }
        }
        return Optional.empty();
    }

    void insertUnit(Connection con, Unit u) throws SQLException {
        String sql = """
                INSERT INTO units(id, name, x, y, w, h, hp, speed, range_, damage, alive)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.id);
            ps.setString(2, u.name);
            ps.setInt(3, u.topLeft.x);
            ps.setInt(4, u.topLeft.y);
            ps.setInt(5, u.size.w);
            ps.setInt(6, u.size.h);
            ps.setInt(7, u.hp);
            ps.setInt(8, u.speed);
            ps.setInt(9, u.range);
            ps.setInt(10, u.damage);
            ps.setInt(11, u.alive ? 1 : 0);
            ps.executeUpdate();
        }
    }

    void updateUnit(Connection con, Unit u) throws SQLException {
        String sql = """
                UPDATE units SET
                    name = ?, x = ?, y = ?, w = ?, h = ?,
                    hp = ?, speed = ?, range_ = ?, damage = ?, alive = ?
                WHERE id = ?
                """;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.name);
            ps.setInt(2, u.topLeft.x);
            ps.setInt(3, u.topLeft.y);
            ps.setInt(4, u.size.w);
            ps.setInt(5, u.size.h);
            ps.setInt(6, u.hp);
            ps.setInt(7, u.speed);
            ps.setInt(8, u.range);
            ps.setInt(9, u.damage);
            ps.setInt(10, u.alive ? 1 : 0);
            ps.setString(11, u.id);
            ps.executeUpdate();
        }
    }

    boolean deleteUnit(Connection con, String id) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("DELETE FROM units WHERE id = ?")) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    void clear(Connection con) throws SQLException {
        try (Statement st = con.createStatement()) {
            st.executeUpdate("DELETE FROM units");
        }
    }
}
