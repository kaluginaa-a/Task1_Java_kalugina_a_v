
package ru.vsu.cs.kalugina_a_v.data;

import ru.vsu.cs.kalugina_a_v.models.BattlefieldState;
import java.io.IOException;
import java.nio.file.Path;

public interface BattlefieldRepository {
    BattlefieldState loadOrCreate(int width, int height) throws IOException;
    void save(BattlefieldState state) throws IOException;
    Path getStoragePath();
}
