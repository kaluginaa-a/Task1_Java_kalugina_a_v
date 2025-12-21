package ru.vsu.cs.kalugina_a_v.service;

import ru.vsu.cs.kalugina_a_v.api.BattlefieldApi;
import ru.vsu.cs.kalugina_a_v.data.BattlefieldRepository;
import ru.vsu.cs.kalugina_a_v.models.*;

import java.io.IOException;
import java.util.*;
import java.util.stream.Stream;

public class BattlefieldService implements BattlefieldApi {
    private final BattlefieldRepository repo;
    private final int width;
    private final int height;

    public BattlefieldService(BattlefieldRepository repo, int initWidth, int initHeight) {
        try {
            this.repo = repo;
            var meta = repo.loadOrCreate(initWidth, initHeight);
            this.width  = meta.width();
            this.height = meta.height();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override public int getWidth()  { return width; }
    @Override public int getHeight() { return height; }

    private static boolean inside(int W,int H, Position p, Size s){
        return p.x>=0 && p.y>=0 && p.x+s.w<=W && p.y+s.h<=H;
    }
    private static Stream<Position> cells(Entity e){
        if (e.usesFootprint()){
            return e.footprint.stream().map(of -> new Position(e.topLeft.x+of.x, e.topLeft.y+of.y));
        }
        List<Position> list = new ArrayList<>();
        for (int dy=0; dy<e.size.h; dy++)
            for (int dx=0; dx<e.size.w; dx++)
                list.add(new Position(e.topLeft.x+dx, e.topLeft.y+dy));
        return list.stream();
    }
    private boolean areaFree(Position pos, Size size, String excludeId){
        if (!inside(width, height, pos, size)) return false;
        Entity probe = new Entity(pos, size){ @Override public char symbol(){ return '?'; } };
        try {
            var units = repo.listUnits();
            var objs  = repo.listObjects();

            for (Unit u: units){
                if (!u.alive) continue;
                if (excludeId!=null && u.id.equals(excludeId)) continue;
                boolean overlap = cells(probe).anyMatch(p -> cells(u).anyMatch(q -> q.equals(p)));
                if (overlap) return false;
            }
            for (StaticObject o: objs){
                if (excludeId!=null && o.id.equals(excludeId)) continue;
                boolean overlap = cells(probe).anyMatch(p -> cells(o).anyMatch(q -> q.equals(p)));
                if (overlap) return false;
            }
            return true;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public String addUnit(Unit unit) {
        if (!areaFree(unit.topLeft, unit.size, null))
            throw new IllegalArgumentException("Место занято/вне поля: " + unit.topLeft);
        try {
            repo.insertUnit(unit);
            return unit.id;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public String addObject(StaticObject obj) {
        if (!areaFree(obj.topLeft, obj.size, null))
            throw new IllegalArgumentException("Место занято/вне поля: " + obj.topLeft);
        try {
            repo.insertObject(obj);
            return obj.id;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean removeEntityById(String id) {
        try {
            boolean u = repo.deleteUnit(id);
            boolean o = repo.deleteObject(id);
            return u | o;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public Optional<Unit> findUnitById(String id) {
        try {
            return repo.getUnit(id);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public List<Unit> getUnits() {
        try {
            return repo.listUnits();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public List<StaticObject> getObjects() {
        try {
            return repo.listObjects();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean moveUnit(String unitId, Direction dir, int cellsCount) {
        try {
            var opt = repo.getUnit(unitId);
            if (opt.isEmpty()) return false;
            Unit u = opt.get();
            if (!u.alive) return false;

            int steps = Math.min(cellsCount, Math.max(0, u.speed));
            for (int i=0; i<steps; i++){
                Position next = u.topLeft.translate(dir.dx, dir.dy);
                if (!areaFree(next, u.size, u.id)) break;
                u.topLeft = next;
            }
            repo.updateUnit(u);
            return true;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean shoot(String unitId, Direction dir) {
        try {
            var opt = repo.getUnit(unitId);
            if (opt.isEmpty()) return false;
            Unit shooter = opt.get();
            if (!shooter.alive) return false;

            Position from = new Position(
                    shooter.topLeft.x + Math.max(0, shooter.size.w - 1) / 2,
                    shooter.topLeft.y + Math.max(0, shooter.size.h - 1) / 2
            );

            var objects = repo.listObjects();
            var units   = repo.listUnits();

            for (int r = 1; r <= shooter.range; r++) {
                Position p = new Position(from.x + dir.dx * r, from.y + dir.dy * r);
                if (p.x < 0 || p.y < 0 || p.x >= width || p.y >= height) break;

                for (StaticObject o : objects) {
                    boolean hit = cells(o).anyMatch(q -> q.x == p.x && q.y == p.y);
                    if (hit) {
                        o.hit(shooter.damage);
                        if (o.destructible && o.hp <= 0) {
                            repo.deleteObject(o.id);
                        } else {
                            repo.updateObject(o);
                        }
                        return true;
                    }
                }

                for (Unit t : units) {
                    if (t.id.equals(shooter.id) || !t.alive) continue;
                    boolean hit = cells(t).anyMatch(q -> q.x == p.x && q.y == p.y);
                    if (hit) {
                        t.hit(shooter.damage);
                        repo.updateUnit(t);
                        return true;
                    }
                }
            }
            return true;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    @Override
    public void tick() { }

    @Override
    public String renderToAscii() {
        try {
            var units = repo.listUnits();
            var objs  = repo.listObjects();

            char[][] grid = new char[height][width];
            for (int y=0; y<height; y++) java.util.Arrays.fill(grid[y], '.');

            for (StaticObject o: objs)
                cells(o).forEach(p -> { if (p.x>=0 && p.y>=0 && p.x<width && p.y<height) grid[p.y][p.x]=o.symbol(); });

            for (Unit u: units){
                char s = u.symbol();
                cells(u).forEach(p -> { if (p.x>=0 && p.y>=0 && p.x<width && p.y<height) grid[p.y][p.x]=s; });
            }

            StringBuilder sb = new StringBuilder();
            for (int y=0; y<height; y++) sb.append(grid[y]).append('\n');
            return sb.toString();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
