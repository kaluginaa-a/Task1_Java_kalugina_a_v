package ru.vsu.cs.kalugina_a_v.service;

import ru.vsu.cs.kalugina_a_v.api.BattlefieldApi;
import ru.vsu.cs.kalugina_a_v.models.*;
import ru.vsu.cs.kalugina_a_v.data.BattlefieldRepository;

import java.io.IOException;
import java.util.*;
import java.util.stream.Stream;
public class BattlefieldService implements BattlefieldApi {
    private final BattlefieldRepository repo;
    private final BattlefieldState state;

    public BattlefieldService(BattlefieldRepository repo, int width, int height) throws IOException {
        this.repo = repo;
        this.state = repo.loadOrCreate(width, height);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { repo.save(state); } catch (Exception ignored) {}
        }));
    }

    private void autosave() {
        try { repo.save(state); } catch (Exception e) { throw new RuntimeException(e); }
    }

    @Override public int getWidth() { return state.width; }
    @Override public int getHeight() { return state.height; }

    private static boolean inside(int W, int H, Position p, Size s) {
        return p.x >= 0 && p.y >= 0 && p.x + s.w <= W && p.y + s.h <= H;
    }
    private Stream<Position> cells(Entity e) {
        if (e.usesFootprint()) {
            return e.footprint.stream().map(of -> new Position(e.topLeft.x + of.x, e.topLeft.y + of.y));
        } else {
            List<Position> list = new ArrayList<>();
            for (int dy = 0; dy < e.size.h; dy++) {
                for (int dx = 0; dx < e.size.w; dx++) {
                    list.add(new Position(e.topLeft.x + dx, e.topLeft.y + dy));
                }
            }
            return list.stream();
        }
    }

    private boolean areaFree(Position pos, Size size, String excludeId) {
        if (!inside(state.width, state.height, pos, size)) return false;
        Entity probe = new Entity(pos, size) { @Override public char symbol() { return '?'; } };

        for (Unit u : state.units) {
            if (!u.alive) continue;
            if (excludeId != null && u.id.equals(excludeId)) continue;
            boolean overlap = cells(probe).anyMatch(p -> cells(u).anyMatch(q -> q.equals(p)));
            if (overlap) return false;
        }
        for (StaticObject o : state.objects) {
            boolean overlap = cells(probe).anyMatch(p -> cells(o).anyMatch(q -> q.equals(p)));
            if (overlap) return false;
        }
        return true;
    }

    @Override
    public String addUnit(Unit unit) {
        if (!areaFree(unit.topLeft, unit.size, null))
            throw new IllegalArgumentException("Место занято/вне поля: " + unit.topLeft);
        state.units.add(unit);
        autosave();
        return unit.id;
    }

    @Override
    public String addObject(StaticObject obj) {
        if (!areaFree(obj.topLeft, obj.size, null))
            throw new IllegalArgumentException("Место занято/вне поля: " + obj.topLeft);
        state.objects.add(obj);
        autosave();
        return obj.id;
    }

    @Override
    public boolean removeEntityById(String id) {
        boolean removed = state.units.removeIf(u -> u.id.equals(id)) | state.objects.removeIf(o -> o.id.equals(id));
        if (removed) autosave();
        return removed;
    }

    @Override
    public Optional<Unit> findUnitById(String id) {
        return state.units.stream().filter(u -> u.id.equals(id)).findFirst();
    }

    @Override public List<Unit> getUnits() { return state.units; }
    @Override public List<StaticObject> getObjects() { return state.objects; }

    @Override
    public boolean moveUnit(String unitId, Direction dir, int cellsCount) {
        Optional<Unit> opt = findUnitById(unitId);
        if (opt.isEmpty()) return false;
        Unit u = opt.get();
        if (!u.alive) return false;

        int steps = Math.min(cellsCount, Math.max(0, u.speed));
        for (int i = 0; i < steps; i++) {
            Position next = u.topLeft.translate(dir.dx, dir.dy);
            if (!areaFree(next, u.size, u.id)) break;
            u.topLeft = next;
        }
        autosave();
        return true;
    }

    @Override
    public boolean shoot(String unitId, Direction dir) {
        Optional<Unit> opt = findUnitById(unitId);
        if (opt.isEmpty()) return false;
        Unit u = opt.get();
        if (!u.alive) return false;

        Position from = new Position(
                u.topLeft.x + Math.max(0, u.size.w - 1) / 2,
                u.topLeft.y + Math.max(0, u.size.h - 1) / 2
        );

        for (int r = 1; r <= u.range; r++) {
            Position p = new Position(from.x + dir.dx * r, from.y + dir.dy * r);
            if (p.x < 0 || p.y < 0 || p.x >= state.width || p.y >= state.height) break;

            for (Iterator<StaticObject> it = state.objects.iterator(); it.hasNext();) {
                StaticObject o = it.next();
                boolean hit = cells(o).anyMatch(q -> q.x == p.x && q.y == p.y);
                if (hit) {
                    o.hit(u.damage);
                    if (o.destructible && o.hp <= 0) {
                        it.remove();
                    }
                    autosave();
                    return true;
                }
            }

            for (Unit t : state.units) {
                if (t.id.equals(u.id) || !t.alive) continue;
                boolean hit = cells(t).anyMatch(q -> q.x == p.x && q.y == p.y);
                if (hit) {
                    t.hit(u.damage);
                    autosave();
                    return true;
                }
            }
        }

        autosave();
        return true;
    }

    @Override
    public void tick() {
        autosave();
    }

    @Override
    public String renderToAscii() {
        char[][] grid = new char[state.height][state.width];
        for (int y = 0; y < state.height; y++) {
            java.util.Arrays.fill(grid[y], '.');
        }
        for (StaticObject o : state.objects) {
            cells(o).forEach(p -> {
                if (p.x >= 0 && p.y >= 0 && p.x < state.width && p.y < state.height) grid[p.y][p.x] = o.symbol();
            });
        }
        for (Unit u : state.units) {
            char s = u.symbol();
            cells(u).forEach(p -> {
                if (p.x >= 0 && p.y >= 0 && p.x < state.width && p.y < state.height) grid[p.y][p.x] = s;
            });
        }
        StringBuilder sb = new StringBuilder();
        for (int y = 0; y < state.height; y++) {
            sb.append(grid[y]).append('\n');
        }
        return sb.toString();
    }
}
