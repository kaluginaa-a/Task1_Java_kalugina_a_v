package ru.vsu.cs.kalugina_a_v.data;

import ru.vsu.cs.kalugina_a_v.models.*;

import java.lang.reflect.Field;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class JdbcObjectDao {

    private static void setEntityId(Entity e, String id) {
        try {
            Field f = Entity.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(e, id);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException("Не удалось установить id сущности через reflection", ex);
        }
    }

    private StaticObject mapObject(ResultSet rs) throws SQLException {
        Position pos = new Position(rs.getInt("x"), rs.getInt("y"));
        Size size = new Size(rs.getInt("w"), rs.getInt("h"));
        StaticObject o = new StaticObject(
                rs.getString("type"),
                pos,
                size,
                rs.getInt("destructible") != 0,
                rs.getInt("hp")
        );
        setEntityId(o, rs.getString("id"));
        return o;
    }

    List<StaticObject> listObjects(Connection con) throws SQLException {
        List<StaticObject> result = new ArrayList<>();
        String sql = "SELECT id, type, x, y, w, h, destructible, hp FROM objects";
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) result.add(mapObject(rs));
        }
        return result;
    }

    Optional<StaticObject> getObject(Connection con, String id) throws SQLException {
        String sql = "SELECT id, type, x, y, w, h, destructible, hp FROM objects WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapObject(rs));
            }
        }
        return Optional.empty();
    }

    void insertObject(Connection con, StaticObject o) throws SQLException {
        String sql = """
                INSERT INTO objects(id, type, x, y, w, h, destructible, hp)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, o.id);
            ps.setString(2, o.type);
            ps.setInt(3, o.topLeft.x);
            ps.setInt(4, o.topLeft.y);
            ps.setInt(5, o.size.w);
            ps.setInt(6, o.size.h);
            ps.setInt(7, o.destructible ? 1 : 0);
            ps.setInt(8, o.hp);
            ps.executeUpdate();
        }
    }

    void updateObject(Connection con, StaticObject o) throws SQLException {
        String sql = """
                UPDATE objects SET
                    type = ?, x = ?, y = ?, w = ?, h = ?,
                    destructible = ?, hp = ?
                WHERE id = ?
                """;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, o.type);
            ps.setInt(2, o.topLeft.x);
            ps.setInt(3, o.topLeft.y);
            ps.setInt(4, o.size.w);
            ps.setInt(5, o.size.h);
            ps.setInt(6, o.destructible ? 1 : 0);
            ps.setInt(7, o.hp);
            ps.setString(8, o.id);
            ps.executeUpdate();
        }
    }

    boolean deleteObject(Connection con, String id) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("DELETE FROM objects WHERE id = ?")) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    void clear(Connection con) throws SQLException {
        try (Statement st = con.createStatement()) {
            st.executeUpdate("DELETE FROM objects");
        }
    }
}
