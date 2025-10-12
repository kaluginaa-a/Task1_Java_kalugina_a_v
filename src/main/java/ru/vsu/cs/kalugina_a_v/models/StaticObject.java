
package ru.vsu.cs.kalugina_a_v.models;
public class StaticObject extends Entity {
    public final String type;
    public boolean destructible;
    public int hp;
    public StaticObject(String type, Position pos, Size size, boolean destructible, int hp){
        super(pos,size); this.type=type; this.destructible=destructible; this.hp=hp;
    }
    @Override public char symbol(){ return destructible ? 'O' : '#'; }
    public void hit(int dmg){ if(!destructible) return; hp -= dmg; if(hp<0) hp=0; }
}
