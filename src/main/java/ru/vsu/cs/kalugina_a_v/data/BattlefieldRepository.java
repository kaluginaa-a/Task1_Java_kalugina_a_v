package ru.vsu.cs.kalugina_a_v.data;

import ru.vsu.cs.kalugina_a_v.models.*;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public interface BattlefieldRepository {
    BattlefieldMeta loadOrCreate(int width, int height) throws IOException;
    BattlefieldMeta getMeta() throws IOException;

    List<Unit> listUnits() throws IOException;
    Optional<Unit> getUnit(String id) throws IOException;
    void insertUnit(Unit u) throws IOException;
    void updateUnit(Unit u) throws IOException;
    boolean deleteUnit(String id) throws IOException;

    List<StaticObject> listObjects() throws IOException;
    Optional<StaticObject> getObject(String id) throws IOException;
    void insertObject(StaticObject o) throws IOException;
    void updateObject(StaticObject o) throws IOException;
    boolean deleteObject(String id) throws IOException;

    void reset(int width, int height) throws java.io.IOException;

}
