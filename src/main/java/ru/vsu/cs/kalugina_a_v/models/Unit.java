
package ru.vsu.cs.kalugina_a_v.models;
public class Unit extends Entity {
    public final String name;
    public int hp, speed, range, damage;
    public boolean alive = true;
    public Unit(String name, Position pos, Size size, int hp, int speed, int range, int damage){
        super(pos,size); this.name=name; this.hp=hp; this.speed=speed; this.range=range; this.damage=damage;
    }
    @Override public char symbol(){ return alive ? 'U' : 'x'; }
    public void hit(int dmg){ hp -= dmg; if(hp<=0){ alive=false; } }
}
