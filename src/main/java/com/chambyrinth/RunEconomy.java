package com.chambyrinth;

import java.util.*;
import java.util.function.IntConsumer;

final class RunEconomy {
    enum Potion {
        LIFE("生命药", "恢复 2 格生命", 0),
        ENERGY("能量药", "恢复 64 能量", 0),
        POWER("强力药", "开火伤害 +20%", 2),
        SAVING("节能药", "开火耗能 −25%", 3),
        STRIDE("轻步药", "走路速度 +15%", 2),
        DASH("疾闪药", "冲刺冷却 −25%", 3),
        ARMOR("护甲药", "护盾回充等待缩至 2 秒", 2);
        final String title, effect;
        final int rooms;
        Potion(String title, String effect, int rooms) {
            this.title=title; this.effect=effect; this.rooms=rooms;
        }
        String description() { return rooms==0 ? effect : effect+"，持续 "+rooms+" 间战斗房"; }
    }

    enum Passive {
        STRIDE("越线","冲刺距离 +30%"),
        ARC("展盾","反弹盾扇区扩大至 170°"),
        DRAW("快拔","拔枪仅需 0.08 秒，切枪后一秒内首发弹速 +30%"),
        ANTIDOTE("毒素免疫","免疫孢子毒区与毒伤，清除当前中毒"),
        FIRE("火焰免疫","免疫喷火带与火属性直伤"),
        TRAP("机关免疫","免疫尖刺等物理机关"),
        CELL("大容量电池","能量上限与现有能量各 +100"),
        HEART("强健","生命上限与当前生命各 +1"),
        SHIELD("加固护盾","护盾上限与当前护盾各 +1");
        final String title, effect;
        Passive(String title,String effect) { this.title=title; this.effect=effect; }
        boolean immunity() { return this==ANTIDOTE || this==FIRE || this==TRAP; }
    }

    enum ChestKind { NORMAL, ELITE, BOSS }
    record RoomKey(int stage,int id) {}
    static final class Chest {
        final ChestKind kind;
        final List<String> receipts = new ArrayList<>();
        Potion waiting, lastTaken;
        WeaponMod part;
        int coins, tickets;
        boolean opened;
        Chest(ChestKind kind) { this.kind=kind; }
    }
    record Offer(Potion potion, WeaponMod mod, int price) {
        boolean ticket() { return potion==null && mod==null; }
        String title() { return potion!=null ? potion.title : mod!=null ? mod.name : "改枪券"; }
    }
    static final class Shop {
        final List<Offer> goods;
        private final Set<Integer> sold = new HashSet<>();
        private final Map<Integer,Potion> leftOnCounter = new HashMap<>();
        Shop(List<Offer> goods) { this.goods=List.copyOf(goods); }
        boolean sold(int index) { return sold.contains(index); }
        Potion leftAt(int index) { return leftOnCounter.get(index); }
    }
    final PlayerVitals vitals;
    private final WeaponState weapons;
    private final IntConsumer tickets;
    private final long seed;
    private final Map<RoomKey,Chest> chests = new HashMap<>();
    private final Map<RoomKey,Shop> shops = new HashMap<>();
    private final Map<Integer,List<Passive>> deals = new HashMap<>();
    private final Set<Integer> awarded = new HashSet<>();
    private final EnumSet<Passive> acquired = EnumSet.noneOf(Passive.class);
    private Potion carried, effect;
    private int roomsLeft;
    private boolean fighting;

    RunEconomy(long seed,PlayerVitals vitals,WeaponState weapons,IntConsumer addTickets) {
        this.seed=seed; this.vitals=vitals; this.weapons=weapons; this.tickets=addTickets;
    }
    private Random stream(RoomKey key, long salt) {
        return new Random(seed ^ ((long)key.stage * 0x9e3779b97f4a7c15L) ^ ((long)key.id * 0xbf58476d1ce4e5b9L) ^ salt);
    }
    private List<Potion> temporaries(Random r) {
        var types = new ArrayList<>(List.of(Potion.POWER,Potion.SAVING,Potion.STRIDE,Potion.DASH,Potion.ARMOR));
        Collections.shuffle(types,r);
        return types;
    }
    private WeaponMod randomPart(Random r) {
        var options=Arrays.stream(WeaponMod.values()).filter(p -> p.availableInDemo()
                && !weapons.owns(p) && weapons.compatibleProfile(p)!=null).toList();
        return options.isEmpty()?null:options.get(r.nextInt(options.size()));
    }
    Chest prepareChest(int stage,int id,ChestKind kind) {
        return chests.computeIfAbsent(new RoomKey(stage,id),key -> {
            Chest chest=new Chest(kind);
            if(kind==ChestKind.BOSS) {
                chest.coins=8;
                chest.waiting=Potion.LIFE;
            } else {
                var rng=stream(key,0x731cdc12L);
                boolean elite=kind==ChestKind.ELITE;
                chest.coins=elite?4:0;
                int roll=rng.nextInt(100);
                if(roll<(elite?35:45)) chest.tickets=elite?2:1;
                else if(roll<(elite?60:80)) chest.coins+=elite?12:6;
                else if(roll<(elite?75:92)) chest.waiting=restorative();
                else if(!elite || roll<90) chest.waiting=temporaries(rng).getFirst();
                else chest.part=randomPart(rng);
            }
            return chest;
        });
    }
    Chest chest(int stage,int id,ChestKind kind) {
        Chest chest=prepareChest(stage,id,kind);
        if(!chest.opened) {
            chest.opened=true;
            if(chest.coins>0) awardCoins(chest,chest.coins);
            if(chest.tickets>0) {
                tickets.accept(chest.tickets);
                chest.receipts.add("改枪券 +"+chest.tickets);
            }
        }
        if(carried==null) exchangeBottle(chest);
        return chest;
    }
    private Potion restorative() {
        return vitals.health*(long)weapons.capacity()<weapons.energy()*(long)vitals.maxHealth ? Potion.LIFE : Potion.ENERGY;
    }
    private void awardCoins(Chest c,int n) {
        vitals.coins+=n;
        c.receipts.add("金币 +"+n);
    }
    boolean exchangeBottle(Chest c) {
        if(c.waiting==null) return false;
        c.waiting=putInBelt(c.waiting);
        c.lastTaken=carried;
        return true;
    }
    private Potion putInBelt(Potion next) {
        Potion previous=carried;
        carried=next;
        return previous;
    }
    void resolvePart(Chest c,boolean install) {
        if(c.part==null) return;
        if(install && !weapons.installCompatible(c.part)) return;
        c.receipts.add((install?"已安装 · ":"已放弃 · ")+c.part.name);
        c.part=null;
    }

    Shop shop(int stage,int id) {
        RoomKey key=new RoomKey(stage,id);
        return shops.computeIfAbsent(key,k -> {
            Random rng=stream(k,0xbbcb4aaaL);
            var types=temporaries(rng);
            var goods=new ArrayList<>(List.of(new Offer(Potion.LIFE,null,12),new Offer(Potion.ENERGY,null,10),
                    new Offer(types.get(0),null,16),new Offer(types.get(1),null,16)));
            int rare=rng.nextInt(100);
            if(rare<8) goods.add(new Offer(null,null,15));
            else if(rare<12) {
                var mod=randomPart(rng);
                if(mod!=null) goods.add(new Offer(null,mod,24));
            }
            return new Shop(goods);
        });
    }
    boolean purchase(Shop shop,int index,boolean confirmed) {
        if(index<0 || index>=shop.goods.size() || shop.sold(index)) return false;
        Offer offer=shop.goods.get(index);
        if(vitals.coins<offer.price || !confirmed && (offer.mod!=null || offer.potion!=null && carried!=null)) return false;
        if(offer.mod!=null && (weapons.owns(offer.mod)
                || !offer.mod.availableInDemo() || weapons.compatibleProfile(offer.mod)==null)) return false;
        if(offer.mod!=null && !weapons.installCompatible(offer.mod)) return false;
        vitals.coins-=offer.price;
        shop.sold.add(index);
        if(offer.ticket()) tickets.accept(1);
        else if(offer.potion!=null) {
            Potion previous=putInBelt(offer.potion);
            if(previous!=null) shop.leftOnCounter.put(index,previous);
        }
        return true;
    }
    boolean retrieveBottle(Shop shop,int index) {
        Potion waiting=shop.leftAt(index);
        if(waiting==null) return false;
        Potion previous=putInBelt(waiting);
        if(previous==null) shop.leftOnCounter.remove(index);
        else shop.leftOnCounter.put(index,previous);
        return true;
    }
    WeaponMod replacedBy(WeaponMod part) { return weapons.installed(part.slot); }
    Potion carried() { return carried; }
    String slotText() { return carried==null ? "空" : carried.title; }
    String effectText() { return effect==null ? "" : effect.title+" · "+(fighting?"剩 "+roomsLeft+" 战":"下一战开始 · "+roomsLeft+" 战"); }
    String passiveText() { return String.join(" · ",acquired.stream().map(p->p.title).toList()); }
    String drink(boolean combat) {
        if(carried==null) return "药槽为空";
        var used=carried;
        if(used==Potion.LIFE) {
            if(vitals.health==vitals.maxHealth) return "生命已满，药水保留";
            vitals.health=Math.min(vitals.health+2,vitals.maxHealth);
        } else if(used==Potion.ENERGY) {
            if(weapons.energy()==weapons.capacity()) return "能量已满，药水保留";
            weapons.restore(64);
        } else {
            if(combat || fighting) return "请在安全时饮用";
            if(effect!=null) return "当前药效尚未结束";
            effect=used; roomsLeft=used.rooms;
        }
        carried=null;
        return used.rooms>0 ? used.title+"将在下一战生效" : "已饮用"+used.title;
    }
    void beginBattle() {
        fighting=true;
        vitals.regenDelay=active(Potion.ARMOR)?2:5;
    }
    void enterFreshFloor(int stage) {
        fighting = false;
        vitals.regenDelay = 5;
        chests.keySet().removeIf(key -> key.stage() == stage);
        shops.keySet().removeIf(key -> key.stage() == stage);
    }
    void clearBattle() {
        if(!fighting) return;
        fighting=false;
        if(effect!=null && --roomsLeft==0) effect=null;
        vitals.regenDelay=5;
    }
    private boolean active(Potion p) { return fighting && effect==p; }
    boolean power() { return active(Potion.POWER); }
    boolean saving() { return active(Potion.SAVING); }
    double walkMultiplier() { return active(Potion.STRIDE)?1.15:1; }
    double dashCooldownMultiplier() { return active(Potion.DASH)?.75:1; }
    double dashDistanceMultiplier() { return acquired.contains(Passive.STRIDE)?1.3:1; }
    double shieldHalfAngle() { return acquired.contains(Passive.ARC)?85:60; }
    boolean trapImmune() { return acquired.contains(Passive.TRAP); }
    boolean fireImmune() { return acquired.contains(Passive.FIRE); }
    boolean poisonImmune() { return acquired.contains(Passive.ANTIDOTE); }
    boolean passivePending(int stage) { return (stage==3 || stage==5) && !awarded.contains(stage); }
    List<Passive> passives(int stage) {
        if(!passivePending(stage)) return List.of();
        return deals.computeIfAbsent(stage,k -> {
            var pool=new ArrayList<>(List.of(Passive.values())); pool.removeAll(acquired);
            if(vitals.maxHealth>=10) pool.remove(Passive.HEART);
            if(vitals.maxShield>=10) pool.remove(Passive.SHIELD);
            Collections.shuffle(pool,stream(new RoomKey(k,0),0x3daed018L));
            var options=new ArrayList<Passive>();
            boolean immune=false;
            for(var p:pool) {
                if(p.immunity() && immune) continue;
                options.add(p);
                immune|=p.immunity();
                if(options.size()==3) break;
            }
            return List.copyOf(options);
        });
    }
    boolean choose(int stage, Passive passive) {
        if(!passives(stage).contains(passive)) return false;
        awarded.add(stage); acquired.add(passive);
        switch(passive) {
            case CELL -> weapons.increaseCapacity();
            case DRAW -> weapons.setFastDraw(true);
            case HEART -> { vitals.maxHealth++; vitals.health++; }
            case SHIELD -> { vitals.maxShield++; vitals.shield++; }
            case ANTIDOTE -> vitals.clearPoison();
            default -> { }
        }
        return true;
    }
}
