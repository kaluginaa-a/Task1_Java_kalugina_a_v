
package ru.vsu.cs.kalugina_a_v.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import ru.vsu.cs.kalugina_a_v.models.BattlefieldState;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public class JsonFileRepository implements BattlefieldRepository {
    private final Path storage;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    public JsonFileRepository(Path storage){ this.storage = storage; }

    @Override public BattlefieldState loadOrCreate(int width, int height) throws IOException {
        if(Files.exists(storage)){
            String json = Files.readString(storage, StandardCharsets.UTF_8);
            try {
                BattlefieldState state = gson.fromJson(json, BattlefieldState.class);
                if(state != null) return state;
            } catch (Exception ignored){}
        }
        BattlefieldState fresh = new BattlefieldState();
        fresh.width = width; fresh.height = height; save(fresh); return fresh;
    }

    @Override public void save(BattlefieldState state) throws IOException {
        String json = gson.toJson(state);
        Path tmp = storage.resolveSibling(storage.getFileName()+".tmp");
        Files.writeString(tmp, json, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        try {
            Files.move(tmp, storage, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            // Fallback for FS where ATOMIC_MOVE is not supported (e.g., some Windows configs)
            Files.move(tmp, storage, StandardCopyOption.REPLACE_EXISTING);
        }
    }
    @Override public Path getStoragePath(){ return storage; }
}
