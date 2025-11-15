package ru.vsu.cs.kalugina_a_v.data;

import ru.vsu.cs.kalugina_a_v.models.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcBattlefieldRepository implements BattlefieldRepository {

    private final String url;
    private final String user;
    private final String password;

    public JdbcBattlefieldRepository() throws IOException {
        String envUrl = System.getenv("BATTLE_DB_URL");
        if (envUrl == null || envUrl.isBlank()) {
            envUrl = "jdbc:sqlite:battlefield.db";
        }
        this.url = envUrl;
        this.user = System.getenv("BATTLE_DB_USER");
        this.password = System.getenv("BATTLE_DB_PASSWORD");

        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IOException("Не удалось загрузить драйвер SQLite JDBC", e);
        }

        try (Connection con = getConnection()) {
            initSchema(con);
        } catch (SQLException e) {
            throw new IOException("Не удалось инициализировать схему БД", e);
        }
    }

    private Connection getConnection() throws SQLException {
        if (user != null && !user.isBlank()) {
            return DriverManager.getConnection(url, user, password);
        } else {

            return DriverManager.getConnection(url);
        }
    }

    private void initSchema(Connection con) throws SQLException {
        try (Statement st = con.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS battlefield_meta (
                    id     INTEGER PRIMARY KEY CHECK (id = 1),
                    width  INTEGER NOT NULL,
                    height INTEGER NOT NULL
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS units (
                    id      TEXT PRIMARY KEY,
                    name    TEXT NOT NULL,
                    x       INTEGER NOT NULL,
                    y       INTEGER NOT NULL,
                    w       INTEGER NOT NULL,
                    h       INTEGER NOT NULL,
                    hp      INTEGER NOT NULL,
                    speed   INTEGER NOT NULL,
                    range_  INTEGER NOT NULL,
                    damage  INTEGER NOT NULL,
                    alive   INTEGER NOT NULL
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS objects (
                    id           TEXT PRIMARY KEY,
                    type         TEXT NOT NULL,
                    x            INTEGER NOT NULL,
                    y            INTEGER NOT NULL,
                    w            INTEGER NOT NULL,
                    h            INTEGER NOT NULL,
                    destructible INTEGER NOT NULL,
                    hp           INTEGER NOT NULL
                )
                """);
        }
    }

    // ==== META ====

    private BattlefieldMeta readMeta(Connection con) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT width, height FROM battlefield_meta WHERE id = 1")) {
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new BattlefieldMeta(
                            rs.getInt("width"),
                            rs.getInt("height")
                    );
                }
            }
        }
        return null;
    }

    @Override
    public synchronized BattlefieldMeta loadOrCreate(int width, int height) throws IOException {
        try (Connection con = getConnection()) {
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
        } catch (SQLException e) {
            throw new IOException("Ошибка при работе с БД", e);
        }
    }

    @Override
    public BattlefieldMeta getMeta() throws IOException {
        try (Connection con = getConnection()) {
            BattlefieldMeta meta = readMeta(con);
            if (meta == null) {
                throw new IOException("Метаданные поля боя ещё не инициализированы");
            }
            return meta;
        } catch (SQLException e) {
            throw new IOException("Ошибка при работе с БД", e);
        }
    }

    // ==== UNIT ====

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

    @Override
    public List<Unit> listUnits() throws IOException {
        List<Unit> result = new ArrayList<>();
        String sql = "SELECT id, name, x, y, w, h, hp, speed, range_, damage, alive FROM units";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                result.add(mapUnit(rs));
            }
        } catch (SQLException e) {
            throw new IOException("Ошибка при получении списка юнитов", e);
        }
        return result;
    }

    @Override
    public Optional<Unit> getUnit(String id) throws IOException {
        String sql = "SELECT id, name, x, y, w, h, hp, speed, range_, damage, alive FROM units WHERE id = ?";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapUnit(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new IOException("Ошибка при получении юнита по id", e);
        }
    }

    @Override
    public void insertUnit(Unit u) throws IOException {
        String sql = """
                INSERT INTO units(id, name, x, y, w, h, hp, speed, range_, damage, alive)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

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
        } catch (SQLException e) {
            throw new IOException("Ошибка при вставке юнита", e);
        }
    }

    @Override
    public void updateUnit(Unit u) throws IOException {
        String sql = """
                UPDATE units SET
                    name = ?, x = ?, y = ?, w = ?, h = ?,
                    hp = ?, speed = ?, range_ = ?, damage = ?, alive = ?
                WHERE id = ?
                """;
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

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
        } catch (SQLException e) {
            throw new IOException("Ошибка при обновлении юнита", e);
        }
    }

    @Override
    public boolean deleteUnit(String id) throws IOException {
        String sql = "DELETE FROM units WHERE id = ?";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, id);
            int affected = ps.executeUpdate();
            return affected > 0;
        } catch (SQLException e) {
            throw new IOException("Ошибка при удалении юнита", e);
        }
    }

    // ==== OBJECT ====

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

    @Override
    public List<StaticObject> listObjects() throws IOException {
        List<StaticObject> result = new ArrayList<>();
        String sql = "SELECT id, type, x, y, w, h, destructible, hp FROM objects";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                result.add(mapObject(rs));
            }
        } catch (SQLException e) {
            throw new IOException("Ошибка при получении списка объектов", e);
        }
        return result;
    }

    @Override
    public Optional<StaticObject> getObject(String id) throws IOException {
        String sql = "SELECT id, type, x, y, w, h, destructible, hp FROM objects WHERE id = ?";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapObject(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new IOException("Ошибка при получении объекта по id", e);
        }
    }

    @Override
    public void insertObject(StaticObject o) throws IOException {
        String sql = """
                INSERT INTO objects(id, type, x, y, w, h, destructible, hp)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, o.id);
            ps.setString(2, o.type);
            ps.setInt(3, o.topLeft.x);
            ps.setInt(4, o.topLeft.y);
            ps.setInt(5, o.size.w);
            ps.setInt(6, o.size.h);
            ps.setInt(7, o.destructible ? 1 : 0);
            ps.setInt(8, o.hp);

            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IOException("Ошибка при вставке объекта", e);
        }
    }

    @Override
    public void updateObject(StaticObject o) throws IOException {
        String sql = """
                UPDATE objects SET
                    type = ?, x = ?, y = ?, w = ?, h = ?,
                    destructible = ?, hp = ?
                WHERE id = ?
                """;
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, o.type);
            ps.setInt(2, o.topLeft.x);
            ps.setInt(3, o.topLeft.y);
            ps.setInt(4, o.size.w);
            ps.setInt(5, o.size.h);
            ps.setInt(6, o.destructible ? 1 : 0);
            ps.setInt(7, o.hp);
            ps.setString(8, o.id);

            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IOException("Ошибка при обновлении объекта", e);
        }
    }

    @Override
    public boolean deleteObject(String id) throws IOException {
        String sql = "DELETE FROM objects WHERE id = ?";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, id);
            int affected = ps.executeUpdate();
            return affected > 0;
        } catch (SQLException e) {
            throw new IOException("Ошибка при удалении объекта", e);
        }
    }

    // ==== RESET ====

    @Override
    public synchronized void reset(int width, int height) throws IOException {
        try (Connection con = getConnection()) {
            boolean oldAutoCommit = con.getAutoCommit();
            con.setAutoCommit(false);
            try (PreparedStatement upsertMeta = con.prepareStatement("""
                         INSERT INTO battlefield_meta(id, width, height)
                         VALUES (1, ?, ?)
                         ON CONFLICT(id) DO UPDATE SET
                            width = excluded.width,
                            height = excluded.height
                    """);
                 Statement clearUnits = con.createStatement();
                 Statement clearObjects = con.createStatement()
            ) {
                upsertMeta.setInt(1, width);
                upsertMeta.setInt(2, height);
                upsertMeta.executeUpdate();

                clearUnits.executeUpdate("DELETE FROM units");
                clearObjects.executeUpdate("DELETE FROM objects");

                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(oldAutoCommit);
            }
        } catch (SQLException e) {
            throw new IOException("Ошибка при сбросе поля боя", e);
        }
    }
}
