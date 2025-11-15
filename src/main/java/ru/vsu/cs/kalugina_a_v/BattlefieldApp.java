package ru.vsu.cs.kalugina_a_v;

import ru.vsu.cs.kalugina_a_v.data.JdbcBattlefieldRepository;
import ru.vsu.cs.kalugina_a_v.service.BattlefieldService;
import ru.vsu.cs.kalugina_a_v.ui.ConsoleUI;

import java.io.File;

public class BattlefieldApp {
    public static void main(String[] args) {
        try {
            var repo    = new JdbcBattlefieldRepository();
            var service = new BattlefieldService(repo, 20, 10);
            //repo.reset(20, 10);
            new ConsoleUI(service).demo();
        } catch (Exception e) {
            e.printStackTrace(System.out);
        }
    }
}
