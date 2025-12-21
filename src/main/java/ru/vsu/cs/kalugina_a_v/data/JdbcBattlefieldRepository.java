package ru.vsu.cs.kalugina_a_v.data;

import ru.vsu.cs.kalugina_a_v.models.*;
import ru.vsu.cs.kalugina_a_v.config.DbConfig;

import java.io.IOException;
import java.sql.*;
import java.util.List;
import java.util.Optional;

public class JdbcBattlefieldRepository implements BattlefieldRepository {

    private final String url;
    private final String user;
    private final String password;
    private final JdbcMetaDao metaDao = new JdbcMetaDao();
    private final JdbcUnitDao unitDao = new JdbcUnitDao();
    private final JdbcObjectDao objectDao = new JdbcObjectDao();


    public JdbcBattlefieldRepository() throws IOException {
        this(DbConfig.fromEnv());
    }

    public JdbcBattlefieldRepository(DbConfig cfg) throws IOException {

        this.url = cfg.url();
        this.user = cfg.user();
        this.password = cfg.password();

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


    @Override
    public synchronized BattlefieldMeta loadOrCreate(int width, int height) throws IOException {
        try (Connection con = getConnection()) {
            return metaDao.loadOrCreate(con, width, height);
        } catch (SQLException e) {
            throw new IOException("Ошибка при работе с БД", e);
        }
    }

    @Override
    public BattlefieldMeta getMeta() throws IOException {
        try (Connection con = getConnection()) {
            BattlefieldMeta meta = metaDao.readMeta(con);
            if (meta == null) throw new IOException("Метаданные поля боя ещё не инициализированы");
            return meta;
        } catch (SQLException e) {
            throw new IOException("Ошибка при работе с БД", e);
        }
    }


    @Override
    public List<Unit> listUnits() throws IOException {
        try (Connection con = getConnection()) {
            return unitDao.listUnits(con);
        } catch (SQLException e) {
            throw new IOException("Ошибка при получении списка юнитов", e);
        }
    }

    @Override
    public Optional<Unit> getUnit(String id) throws IOException {
        try (Connection con = getConnection()) {
            return unitDao.getUnit(con, id);
        } catch (SQLException e) {
            throw new IOException("Ошибка при получении юнита по id", e);
        }
    }

    @Override
    public void insertUnit(Unit u) throws IOException {
        try (Connection con = getConnection()) {
            unitDao.insertUnit(con, u);
        } catch (SQLException e) {
            throw new IOException("Ошибка при вставке юнита", e);
        }
    }

    @Override
    public void updateUnit(Unit u) throws IOException {
        try (Connection con = getConnection()) {
            unitDao.updateUnit(con, u);
        } catch (SQLException e) {
            throw new IOException("Ошибка при обновлении юнита", e);
        }
    }

    @Override
    public boolean deleteUnit(String id) throws IOException {
        try (Connection con = getConnection()) {
            return unitDao.deleteUnit(con, id);
        } catch (SQLException e) {
            throw new IOException("Ошибка при удалении юнита", e);
        }
    }


    @Override
    public List<StaticObject> listObjects() throws IOException {
        try (Connection con = getConnection()) {
            return objectDao.listObjects(con);
        } catch (SQLException e) {
            throw new IOException("Ошибка при получении списка объектов", e);
        }
    }

    @Override
    public Optional<StaticObject> getObject(String id) throws IOException {
        try (Connection con = getConnection()) {
            return objectDao.getObject(con, id);
        } catch (SQLException e) {
            throw new IOException("Ошибка при получении объекта по id", e);
        }
    }

    @Override
    public void insertObject(StaticObject o) throws IOException {
        try (Connection con = getConnection()) {
            objectDao.insertObject(con, o);
        } catch (SQLException e) {
            throw new IOException("Ошибка при вставке объекта", e);
        }
    }

    @Override
    public void updateObject(StaticObject o) throws IOException {
        try (Connection con = getConnection()) {
            objectDao.updateObject(con, o);
        } catch (SQLException e) {
            throw new IOException("Ошибка при обновлении объекта", e);
        }
    }

    @Override
    public boolean deleteObject(String id) throws IOException {
        try (Connection con = getConnection()) {
            return objectDao.deleteObject(con, id);
        } catch (SQLException e) {
            throw new IOException("Ошибка при удалении объекта", e);
        }
    }

    @Override
    public synchronized void reset(int width, int height) throws IOException {
        try (Connection con = getConnection()) {
            boolean oldAutoCommit = con.getAutoCommit();
            con.setAutoCommit(false);
            try {
                metaDao.upsertMeta(con, width, height);
                unitDao.clear(con);
                objectDao.clear(con);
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
