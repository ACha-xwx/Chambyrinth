package com.chambyrinth;

import java.util.*;
import java.util.function.IntConsumer;

final class RunEconomy {
    enum Potion {
        LIFE("生命药", "恢复 3 格生命并解毒", 0),
        ENERGY("能量药", "恢复 64 能量", 0),
        POWER("强力药", "开火伤害 +50%", 2),
        SAVING("节能药", "开火耗能 −50%", 3),
        STRIDE("轻步药", "走路速度 +30%", 2),
        DASH("疾闪药", "冲刺冷却 −45%", 3),
        ARMOR("护甲药", "饮下回 3 格盾，回充等待缩至 2 秒", 2);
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
    private final Set<Integer> floorsWithPartReward = new HashSet<>();
    private final Set<Integer> awarded = new HashSet<>();
    private final EnumSet<Passive> acquired = EnumSet.noneOf(Passive.class);
    private Potion carried;
    private final EnumMap<Potion,Integer> doses=new EnumMap<>(Potion.class);
    private String doseReadout="";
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
                chest.coins=elite?4:3;
                int roll=rng.nextInt(100);
                if(roll<35) chest.tickets=elite?2:1;
                else if(roll<60) chest.coins+=elite?12:6;
                else if(roll<(elite?75:78)) chest.waiting=restorative();
                else if(!elite || roll<90) chest.waiting=temporaries(rng).getFirst();
                else chest.part=randomPart(rng);
            }
            return chest;
        });
    }
    // Use the existing chest, parts and slots. Two guaranteed drops frame the existing workshop visits.
    Chest clearRoomChest(int stage,int id,ChestKind kind) {
        Chest chest=prepareChest(stage,id,kind);
        if ((stage!=1 && stage!=4) || !floorsWithPartReward.add(stage)) return chest;
        var trajectories=List.of(WeaponMod.RICOCHET,WeaponMod.PIERCE,WeaponMod.SPLITTER);
        var impacts=List.of(WeaponMod.ARC_BURST,WeaponMod.COIL,WeaponMod.SHRAPNEL);
        boolean wantsTrajectory=stage==1 && weapons.installed(WeaponMod.Slot.TRAJECTORY)==null;
        var pool=new ArrayList<>(wantsTrajectory?trajectories:impacts);
        pool.removeIf(weapons::owns);
        if(pool.isEmpty()) {
            pool.addAll(wantsTrajectory?impacts:trajectories);
            pool.removeIf(weapons::owns);
        }
        if(!pool.isEmpty()) {
            var rng=stream(new RoomKey(stage,0),0x2892bd1aL);
            chest.part=pool.get(rng.nextInt(pool.size()));
        }
        return chest;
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
            var goods=new ArrayList<>(List.of(new Offer(Potion.LIFE,null,6),new Offer(Potion.ENERGY,null,4),
                    new Offer(types.get(0),null,6),new Offer(types.get(1),null,6)));
            // Give each shelf a play-changing trajectory and a complementary on-hit choice.
            for (var slot : List.of(WeaponMod.Slot.TRAJECTORY,WeaponMod.Slot.IMPACT)) {
                var pool=Arrays.stream(WeaponMod.values()).filter(mod -> mod.slot==slot && mod.availableInDemo()
                        && !weapons.owns(mod) && weapons.compatibleProfile(mod)!=null).toList();
                if (pool.isEmpty()) goods.add(new Offer(null,null,6));
                else goods.add(new Offer(null,pool.get(rng.nextInt(pool.size())),slot==WeaponMod.Slot.TRAJECTORY?10:8));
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
    boolean owns(WeaponMod part) { return weapons.owns(part); }
    WeaponMod replacedBy(WeaponMod part) { return weapons.installed(part.slot); }
    Potion carried() { return carried; }
    String slotText() { return carried==null ? "空" : carried.title; }
    String effectText() { return doseReadout; }
    private void refreshDoses() {
        var text=new StringBuilder();
        int count=0;
        for(var entry:doses.entrySet()) {
            if(count==0) text.append(fighting ? "生效中" : "下一战");
            if(count==3) text.append('\n');
            text.append("  ").append(entry.getKey().title).append('·').append(entry.getValue()).append("战");
            count++;
        }
        doseReadout=text.toString();
    }
    String passiveText() { return String.join(" · ",acquired.stream().map(p->p.title).toList()); }
    String drink() {
        if(carried==null) return "药槽为空";
        var used=carried;
        if(used==Potion.LIFE) {
            if(vitals.health==vitals.maxHealth && vitals.poison<0) return "生命已满，药水保留";
            vitals.health=Math.min(vitals.health+3,vitals.maxHealth);
            vitals.clearPoison();
        } else if(used==Potion.ENERGY) {
            if(weapons.energy()==weapons.capacity()) return "能量已满，药水保留";
            weapons.restore(64);
        } else {
            doses.put(used,used.rooms);
            refreshDoses();
            if(used==Potion.ARMOR) {
                vitals.shield=Math.min(vitals.shield+3,vitals.maxShield);
                if(fighting) vitals.shortenRechargeDelay(2);
            }
        }
        carried=null;
        if(used.rooms==0) return "已饮用"+used.title+" · "+used.effect;
        return used.title+" · "+(fighting?"本场生效":"下一战生效")+" · "+used.effect;
    }
    void beginBattle() {
        fighting=true;
        refreshDoses();
        vitals.regenDelay=active(Potion.ARMOR)?2:5;
    }
    void enterFreshFloor(int stage) {
        fighting = false;
        refreshDoses();
        vitals.regenDelay = 5;
        chests.keySet().removeIf(key -> key.stage() == stage);
        shops.keySet().removeIf(key -> key.stage() == stage);
    }
    void clearBattle() {
        if(!fighting) return;
        fighting=false;
        doses.replaceAll((p,rooms)->rooms-1);
        doses.values().removeIf(rooms -> rooms<=0);
        refreshDoses();
        vitals.regenDelay=5;
    }
    private boolean active(Potion p) { return fighting && doses.containsKey(p); }
    boolean power() { return active(Potion.POWER); }
    boolean saving() { return active(Potion.SAVING); }
    double walkMultiplier() { return active(Potion.STRIDE)?1.3:1; }
    double dashCooldownMultiplier() { return active(Potion.DASH)?.55:1; }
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
