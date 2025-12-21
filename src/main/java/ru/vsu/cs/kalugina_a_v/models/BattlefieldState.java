
package ru.vsu.cs.kalugina_a_v.models;

import java.util.ArrayList;
import java.util.List;
public class BattlefieldState {
    public int width; public int height;
    public List<Unit> units = new ArrayList<>();
    public List<StaticObject> objects = new ArrayList<>();

}
