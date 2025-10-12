
package ru.vsu.cs.kalugina_a_v.api;

import ru.vsu.cs.kalugina_a_v.models.*;

import java.util.List;
import java.util.Optional;

public interface BattlefieldApi {
    int getWidth(); int getHeight();
    String addUnit(Unit unit);
    String addObject(StaticObject obj);
    boolean removeEntityById(String id);
    Optional<Unit> findUnitById(String id);
    List<Unit> getUnits();
    List<StaticObject> getObjects();
    boolean moveUnit(String unitId, Direction dir, int cells);
    boolean shoot(String unitId, Direction dir);
    void tick();
    String renderToAscii();
}
