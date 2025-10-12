
package ru.vsu.cs.kalugina_a_v;

import ru.vsu.cs.kalugina_a_v.ui.ConsoleUI;
import ru.vsu.cs.kalugina_a_v.data.JsonFileRepository;
import ru.vsu.cs.kalugina_a_v.service.BattlefieldService;

import java.nio.file.Files;
import java.nio.file.Path;

public class BattlefieldApp {
    public static void main(String[] args) throws Exception {
        try {
            Path save = Path.of("battlefield_state.json");
            try { Files.deleteIfExists(save); } catch (Exception ignore) {}

            var repo = new JsonFileRepository(save);
            var service = new BattlefieldService(repo, 20, 10);
            new ConsoleUI(service).demo();
        } catch (Exception e) {
            e.printStackTrace(System.out);
        }
    }
}
