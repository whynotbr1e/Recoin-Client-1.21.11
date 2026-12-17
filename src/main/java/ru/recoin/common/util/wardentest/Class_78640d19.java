package ru.recoin.common.util.wardentest;

public record Class_78640d19(int anarchy, int supply_anarchy, String storage_clan_home, String warden_home, String supply_container, String loot_container) {

   public Class_78640d19(int anarchy, String storage_clan_home, String warden_home, String supply_container, String loot_container) {
      this(anarchy, anarchy, storage_clan_home, warden_home, supply_container, loot_container);
   }

   public int storage_anarchy() { return supply_anarchy; }

   public Class_78640d19 withTarget(int target) {
      return target == anarchy ? this : new Class_78640d19(target, supply_anarchy, storage_clan_home, warden_home, supply_container, loot_container);
   }

   public int anarchy() {
      return this.anarchy;
   }

   public String storage_clan_home() {
      return this.storage_clan_home;
   }

   public String warden_home() {
      return this.warden_home;
   }

   public String loot_container() {
      return this.loot_container;
   }
}
