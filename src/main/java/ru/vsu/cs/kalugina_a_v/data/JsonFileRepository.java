package ru.vsu.cs.kalugina_a_v.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import ru.vsu.cs.kalugina_a_v.models.*;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JsonFileRepository implements BattlefieldRepository {

    private final File file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    private BattlefieldState state;

    public JsonFileRepository(File file) {
        this.file = file;
    }

    private synchronized void save() throws IOException {
        String json = gson.toJson(state);
        Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
    }

    private synchronized void load() throws IOException {
        if (!file.exists()) {
            state = null;
            return;
        }
        String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        state = gson.fromJson(json, BattlefieldState.class);
    }

    private synchronized BattlefieldState requireState() throws IOException {
        if (state == null) load();
        if (state == null) throw new IOException("State not initialized");
        return state;
    }

    @Override
    public synchronized BattlefieldMeta loadOrCreate(int width, int height) throws IOException {
        load();
        if (state == null) {

            state = new BattlefieldState();
            state.width  = width;
            state.height = height;
            save();
        }
        return new BattlefieldMeta(state.width, state.height);
    }

    @Override
    public synchronized BattlefieldMeta getMeta() throws IOException {
        var s = requireState();
        return new BattlefieldMeta(s.width, s.height);
    }

    @Override
    public synchronized List<Unit> listUnits() throws IOException {
        return new ArrayList<>(requireState().units);
    }

    @Override
    public synchronized Optional<Unit> getUnit(String id) throws IOException {
        return requireState().units.stream().filter(u -> u.id.equals(id)).findFirst();
    }

    @Override
    public synchronized void insertUnit(Unit u) throws IOException {
        var s = requireState();
        s.units.add(u);
        save();
    }

    @Override
    public synchronized void updateUnit(Unit u) throws IOException {
        var s = requireState();
        for (int i = 0; i < s.units.size(); i++) {
            if (s.units.get(i).id.equals(u.id)) {
                s.units.set(i, u);
                save();
                return;
            }
        }
        throw new IOException("Unit not found: " + u.id);
    }

    @Override
    public synchronized boolean deleteUnit(String id) throws IOException {
        var s = requireState();
        boolean removed = s.units.removeIf(u -> u.id.equals(id));
        if (removed) save();
        return removed;
    }

    @Override
    public synchronized List<StaticObject> listObjects() throws IOException {
        return new ArrayList<>(requireState().objects);
    }

    @Override
    public synchronized Optional<StaticObject> getObject(String id) throws IOException {
        return requireState().objects.stream().filter(o -> o.id.equals(id)).findFirst();
    }

    @Override
    public synchronized void insertObject(StaticObject o) throws IOException {
        var s = requireState();
        s.objects.add(o);
        save();
    }

    @Override
    public synchronized void updateObject(StaticObject o) throws IOException {
        var s = requireState();
        for (int i = 0; i < s.objects.size(); i++) {
            if (s.objects.get(i).id.equals(o.id)) {
                s.objects.set(i, o);
                save();
                return;
            }
        }
        throw new IOException("Object not found: " + o.id);
    }

    @Override
    public synchronized boolean deleteObject(String id) throws IOException {
        var s = requireState();
        boolean removed = s.objects.removeIf(o -> o.id.equals(id));
        if (removed) save();
        return removed;
    }

    @Override
    public synchronized void reset(int width, int height) throws IOException {
        state = new BattlefieldState();
        state.width  = width;
        state.height = height;
        save();
    }

}
