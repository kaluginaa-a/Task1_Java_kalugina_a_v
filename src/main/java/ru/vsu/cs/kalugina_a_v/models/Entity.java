
package ru.vsu.cs.kalugina_a_v.models;

import java.util.UUID;
public abstract class Entity {
    public java.util.List<Position> footprint = java.util.List.of();
    public boolean usesFootprint(){ return footprint!=null && !footprint.isEmpty(); }
    public final String id = UUID.randomUUID().toString();
    public Position topLeft;
    public Size size;
    protected Entity(Position topLeft, Size size){ this.topLeft = topLeft; this.size = size; }
    public abstract char symbol();
}
