package ru.vsu.cs.kalugina_a_v.ui;

import ru.vsu.cs.kalugina_a_v.api.BattlefieldApi;
import ru.vsu.cs.kalugina_a_v.models.Direction;
import ru.vsu.cs.kalugina_a_v.models.Position;
import ru.vsu.cs.kalugina_a_v.models.Size;
import ru.vsu.cs.kalugina_a_v.models.StaticObject;
import ru.vsu.cs.kalugina_a_v.models.Unit;
public class ConsoleUI {
    private final BattlefieldApi api;

    public ConsoleUI(BattlefieldApi api) {
        this.api = api;
    }


    public void demo() {
        try {
            System.out.println("== Поле боя ==");
            System.out.printf("Поле: %dx%d%n", api.getWidth(), api.getHeight());

            if (!api.getUnits().isEmpty() || !api.getObjects().isEmpty()) {
                System.out.println("-- Используем сохранённое состояние --");
                System.out.println(api.renderToAscii());
                return;
            }

            StaticObject wall  = new StaticObject("Стена", new Position(6, 3), new Size(3, 1), false, 0);
            StaticObject crate = new StaticObject("Ящик",  new Position(10, 5), new Size(1, 1), true, 30);
            api.addObject(wall);
            api.addObject(crate);

            Unit infantryA = new Unit("Пехота A", new Position(2, 2), new Size(1, 1), 40, 2, 8, 15);
            Unit infantryB = new Unit("Пехота B", new Position(12, 2), new Size(1, 1), 40, 1, 6, 10);
            String aId = api.addUnit(infantryA);
            String bId = api.addUnit(infantryB);

            System.out.println("-- Старт --");
            System.out.println(api.renderToAscii());

            api.moveUnit(aId, Direction.E, 2);
            api.moveUnit(aId, Direction.S, 1);
            System.out.println("-- A двигается (E×2, S×1) --");
            System.out.println(api.renderToAscii());

            api.shoot(bId, Direction.W);
            System.out.println("-- B стреляет на запад --");
            System.out.println(api.renderToAscii());

            api.shoot(aId, Direction.E);
            System.out.println("-- A стреляет на восток --");
            System.out.println(api.renderToAscii());

            try {
                Unit soldier = new Unit("Солдат", new Position(1, 1), new Size(1, 1), 30, 2, 6, 8);
                api.addUnit(soldier);

                Unit tank = new Unit("Танк", new Position(3, 4), new Size(2, 2), 80, 1, 7, 20);
                api.addUnit(tank);

                StaticObject trench = new StaticObject("Окоп", new Position(0, 7), new Size(1, 3), false, 0);
                api.addObject(trench);

                Unit lUnit = new Unit("Г-юнит", new Position(13, 5), new Size(3, 3), 50, 1, 6, 12);
                lUnit.footprint = java.util.List.of(
                        new Position(0, 0), new Position(1, 0), new Position(2, 0),
                        new Position(0, 1),
                        new Position(0, 2)
                );
                api.addUnit(lUnit);

                System.out.println("-- Разные конфигурации (1x1, 2x2, 1x3-объект, Г-образный) --");
                System.out.println(api.renderToAscii());
            } catch (IllegalArgumentException ex) {
                System.out.println("Пропускаем добавление: " + ex.getMessage());
                System.out.println(api.renderToAscii());
            }

            api.tick();
            api.tick();

            System.out.println("-- Демонстрация попадания в объект --");
            Unit gunner = new Unit("Стрелок", new Position(2, 1), new Size(1, 1), 50, 1, 12, 20);
            String gunId = api.addUnit(gunner);

            StaticObject target = new StaticObject("Мишень", new Position(12, 1), new Size(1, 1), true, 15);
            api.addObject(target);

            System.out.println("-- До выстрела --");
            System.out.println(api.renderToAscii());

            api.shoot(gunId, Direction.E);

            System.out.println("-- После выстрела --");
            System.out.println(api.renderToAscii());

        } catch (RuntimeException ex) {
            ex.printStackTrace(System.out);
        }
    }

}
