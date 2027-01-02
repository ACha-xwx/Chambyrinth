package com.chambyrinth;

import java.util.*;
import java.util.function.IntConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class RunEconomy {
    enum Potion {
        LIFE_SMALL("小瓶生命药", "恢复 1 格生命并解毒", 0, 0, 1),
        LIFE_LARGE("大瓶生命药", "恢复 2 格生命并解毒", 0, 0, 2),
        ENERGY_SMALL("小瓶能量药", "恢复 100 能量", 0, 1, 100),
        ENERGY_LARGE("大瓶能量药", "恢复 200 能量", 0, 1, 200),
        POWER("强力药", "开火伤害 +50%，超过 135% 的部分折算", 2, 2, 0),
        SAVING("节能药", "开火耗能 −50%", 3, 3, 0),
        STRIDE("轻步药", "走路速度 +30%", 2, 4, 0),
        DASH("疾闪药", "冲刺冷却 −45%", 3, 5, 0),
        ARMOR("护甲药", "饮下回 3 格盾，回充等待缩至 2 秒", 2, 6, 0);
        final String title, effect;
        final int rooms, icon, restore;
        Potion(String title, String effect, int rooms, int icon, int restore) {
            this.title=title; this.effect=effect; this.rooms=rooms; this.icon=icon; this.restore=restore;
        }
        String description() { return rooms==0 ? effect : effect+"，持续 "+rooms+" 间战斗房"; }
        boolean life() { return this==LIFE_SMALL || this==LIFE_LARGE; }
        boolean large() { return this==LIFE_LARGE || this==ENERGY_LARGE; }
    }

    enum Passive {
        STRIDE("越线","冲刺距离 +30%",7),
        SHADOW_STEP("影步","冲刺冷却 −25%",7),
        ARC("展盾","格挡与弹反覆盖 360°",8),
        QUICK_SHOOTER("快枪手","射速 +15%，每第 6 枪角色伤害 +2，停火 2 秒重计",9),
        SLOW_DRAW("慢拔","射速 −25%，角色额外伤害等于主弹基础伤害的 50%",9),
        KINETIC_CONVERSION("动能转换","配件每增加 10% 射速，角色伤害 +0.2",9),
        READY_SHOT("蓄势待发","松开扳机每 0.2 秒，下一枪角色伤害 +0.5，最多 +3",9),
        MOMENTUM("越战越勇","连续命中每枪射速 +3%，最多 +30%，落空或停火 2 秒清空",9),
        PRECISE_STRIKE("精准打击","暴击后射速 +20%，持续 2 秒，再次暴击刷新时间",9),
        SUPPRESSIVE_FIRE("火力压制","连续命中同一目标，每枪角色伤害 +0.2，最多 +2",9),
        ANTIDOTE("毒素免疫","免疫孢子毒区与毒伤，清除当前中毒",10),
        AFTERTASTE("回味","持续型药水每瓶多生效 1 间战斗房",10),
        FIRE("火焰免疫","免疫喷火带与火属性直伤",11),
        TRAP("机关免疫","免疫尖刺等物理机关",12),
        PICKER("拾遗","宝箱金币产出 +50%（向上取整）",12),
        CELL("大容量电池","能量上限与现有能量各 +100",13),
        HEART("强健","生命上限与当前生命各 +1",14),
        HARVEST("收割","每击杀 15 名敌人，恢复 1 格生命",14),
        RENEWAL("回春","进入新一层时恢复 1 格生命",14),
        LAST_STAND("不屈","每局首次受到致死伤害时保留 1 格生命，清除中毒并获得 2 秒无敌",14),
        SHIELD("加固护盾","护盾上限与当前护盾各 +1",15),
        TRICKLE("涓流","护盾回充等待缩短 1 秒（5 秒 → 4 秒）",15);
        final String title, effect;
        final int icon;
        Passive(String title,String effect,int icon) { this.title=title; this.effect=effect; this.icon=icon; }
        boolean immunity() { return this==ANTIDOTE || this==FIRE || this==TRAP; }
    }

    enum ChestKind { NORMAL, ELITE, BOSS }
    record HudDose(Potion potion, int battlesRemaining, boolean active) {}
    record RoomKey(int stage,int id) {}
    static final class Chest {
        final ChestKind kind;
        final List<String> receipts = new ArrayList<>();
        Potion waiting, lastTaken;
        WeaponState.Profile weapon;
        WeaponMod part;
        int coins, energy, tickets;
        boolean opened, weaponTaken;
        WeaponMod receivedPart;
        Chest(ChestKind kind) { this.kind=kind; }
    }
    enum OfferKind {
        POTION("药水"), PART("枪械配件"), TICKET("改枪券");
        final String title;
        OfferKind(String title) { this.title=title; }
    }
    record Offer(Potion potion, WeaponMod mod, int price) {
        int coinsDue(int credit) { return Math.max(0,price-credit); }
        boolean ticket() { return potion==null && mod==null; }
        OfferKind kind() { return potion!=null ? OfferKind.POTION : mod!=null ? OfferKind.PART : OfferKind.TICKET; }
        String title() { return potion!=null ? potion.title : mod!=null ? mod.name : "改枪券"; }
    }
    static final class Shop {
        private final List<Offer> stock = new ArrayList<>();
        final List<Offer> goods = Collections.unmodifiableList(stock);
        final RoomKey key;
        int freeRefreshes, refreshCount;
        private boolean creditLocked;
        private final int basicKitPrice;
        private int remainingCredit;
        private final Set<Integer> sold = new HashSet<>();
        private final Map<Integer,Potion> leftOnCounter = new HashMap<>();
        Shop(List<Offer> goods) {
            this(null, goods, 0);
        }
        private Shop(RoomKey key, List<Offer> goods, int freeRefreshes) {
            this.key = key;
            this.freeRefreshes = freeRefreshes;
            stock.addAll(goods);
            basicKitPrice=goods.stream()
                    .filter(o -> o.potion()==Potion.LIFE_SMALL || o.potion()==Potion.ENERGY_SMALL)
                    .mapToInt(Offer::price).sum();
        }
        boolean sold(int index) { return sold.contains(index); }
        Potion leftAt(int index) { return leftOnCounter.get(index); }
    }
    final PlayerVitals vitals;
    private final WeaponState weapons;
    private final IntConsumer tickets;
    private final Supplier<WeaponState.Profile> previousGuaranteedWeapon;
    private final Consumer<WeaponState.Profile> rememberGuaranteedWeapon;
    private final long seed;
    private final Map<RoomKey,Chest> chests = new HashMap<>();
    private final Map<RoomKey,Shop> shops = new HashMap<>();
    private final Map<Integer,List<Passive>> deals = new HashMap<>();
    private final Set<Integer> awarded = new HashSet<>();
    private boolean earlyWeaponGranted;
    private final EnumSet<Passive> acquired = EnumSet.noneOf(Passive.class);
    private final EnumSet<WeaponMod> codexMods = EnumSet.noneOf(WeaponMod.class);
    private final EnumSet<Passive> codexPassives = EnumSet.noneOf(Passive.class);
    private final EnumSet<WeaponState.Profile> codexWeapons = EnumSet.noneOf(WeaponState.Profile.class);
    private final EnumMap<WeaponMod,String> modDescriptionOverrides = new EnumMap<>(WeaponMod.class);
    private final EnumMap<Passive,String> passiveDescriptionOverrides = new EnumMap<>(Passive.class);
    private final EnumMap<WeaponState.Profile,String> weaponDescriptionOverrides = new EnumMap<>(WeaponState.Profile.class);
    private final Map<String,String> manualDescriptionOverrides = new HashMap<>();
    private int harvestKills;
    private Potion carried;
    private final EnumMap<Potion,Integer> doses=new EnumMap<>(Potion.class);
    private String doseReadout="";
    private List<HudDose> hudDoses=List.of();
    private boolean fighting, clearedOnFloor;
    private int loopNumber=1;

    RunEconomy(long seed,PlayerVitals vitals,WeaponState weapons,IntConsumer addTickets) {
        this(seed,vitals,weapons,addTickets,()->null,profile->{});
    }
    RunEconomy(long seed,PlayerVitals vitals,WeaponState weapons,IntConsumer addTickets,
               Supplier<WeaponState.Profile> previousGuaranteedWeapon,
               Consumer<WeaponState.Profile> rememberGuaranteedWeapon) {
        this.seed=seed; this.vitals=vitals; this.weapons=weapons; this.tickets=addTickets;
        this.previousGuaranteedWeapon=previousGuaranteedWeapon==null?()->null:previousGuaranteedWeapon;
        this.rememberGuaranteedWeapon=rememberGuaranteedWeapon==null?profile->{}:rememberGuaranteedWeapon;
        codexWeapons.add(WeaponState.Profile.PISTOL);
    }
    void discover(WeaponMod mod) { if(mod!=null) codexMods.add(mod); }
    void discover(Passive passive) { if(passive!=null) codexPassives.add(passive); }
    void discover(WeaponState.Profile profile) { if(profile!=null) codexWeapons.add(profile); }
    boolean codexUnlocked(WeaponMod mod) { return codexMods.contains(mod) || weapons.collectedMod(mod); }
    boolean codexUnlocked(Passive passive) { return codexPassives.contains(passive); }
    boolean codexUnlocked(WeaponState.Profile profile) { return codexWeapons.contains(profile) || weapons.collected(profile); }
    String codexDescription(WeaponMod mod) { return modDescriptionOverrides.getOrDefault(mod,mod.description); }
    String codexDescription(Passive passive) { return passiveDescriptionOverrides.getOrDefault(passive,passive.effect); }
    String codexDescription(WeaponState.Profile profile) {
        return weaponDescriptionOverrides.getOrDefault(profile, profileDescription(profile));
    }
    void setCodexDescription(WeaponMod mod,String text) { if(mod!=null) modDescriptionOverrides.put(mod,text==null?"":text); }
    void setCodexDescription(Passive passive,String text) { if(passive!=null) passiveDescriptionOverrides.put(passive,text==null?"":text); }
    void setCodexDescription(WeaponState.Profile profile,String text) { if(profile!=null) weaponDescriptionOverrides.put(profile,text==null?"":text); }
    String manualDescription(String key, String fallback) {
        return manualDescriptionOverrides.getOrDefault(key,fallback);
    }
    void setManualDescription(String key, String text) {
        manualDescriptionOverrides.put(key,text);
    }
    private static String profileDescription(WeaponState.Profile profile) {
        return switch(profile) {
            case PISTOL -> "单发手枪，射速稳定，适合精准点射。";
            case SHOTGUN -> "近距离霰弹枪，一次发射多枚弹丸。";
            case SMG -> "冲锋枪，射速较快，适合持续压制。";
            case SNIPER -> "狙击枪射程远，暴击伤害高。按住右键开镜，点左键射击。";
            case EMERGENCY -> "能量耗尽时使用的应急弹。";
        };
    }
    private Random stream(RoomKey key, long salt) {
        long loopSalt = (long)(loopNumber - 1) * 0x94d049bb133111ebL;
        return new Random(seed ^ loopSalt ^ ((long)key.stage * 0x9e3779b97f4a7c15L)
                ^ ((long)key.id * 0xbf58476d1ce4e5b9L) ^ salt);
    }
    private List<Potion> temporaries(Random r) {
        var types = new ArrayList<>(List.of(Potion.POWER,Potion.SAVING,Potion.STRIDE,Potion.DASH,Potion.ARMOR));
        Collections.shuffle(types,r);
        return types;
    }
    private WeaponMod randomPart(Random r) {
        var options = Arrays.stream(WeaponMod.values())
                .filter(part -> part.availableInDemo() && weapons.compatibleProfile(part) != null)
                .toList();
        return options.isEmpty() ? null : options.get(r.nextInt(options.size()));
    }
    private void weaponOrPart(Chest chest, Random rng) {
        var unowned = WeaponState.WEAPONS.stream().filter(profile -> !weapons.collected(profile)).toList();
        if (unowned.isEmpty()) {
            if (chest.part==null) chest.part = randomPart(rng);
        }
        else chest.weapon = unowned.get(rng.nextInt(unowned.size()));
    }
    private void guaranteedWeapon(Chest chest, Random rng) {
        var unowned=WeaponState.WEAPONS.stream().filter(profile -> !weapons.collected(profile)).toList();
        if (unowned.isEmpty()) {
            weaponOrPart(chest,rng);
            return;
        }
        var previous=previousGuaranteedWeapon.get();
        var candidates=unowned.size()>1 && previous!=null
                ? unowned.stream().filter(profile -> profile!=previous).toList()
                : unowned;
        chest.weapon=candidates.get(rng.nextInt(candidates.size()));
    }
    boolean guaranteedWeaponChestPending(int stage) {
        return (stage==1 || stage==2) && !earlyWeaponGranted;
    }
    Chest prepareChest(int stage,int id,ChestKind kind) {
        return chests.computeIfAbsent(new RoomKey(stage,id),key -> {
            Chest chest=new Chest(kind);
            var rng=stream(key,0x731cdc12L);
            if(kind==ChestKind.BOSS) {
                chest.waiting=restorative(rng);
                weaponOrPart(chest,rng);
            } else {
                boolean elite=kind==ChestKind.ELITE;
                chest.coins=elite?4:3;
                int roll=rng.nextInt(100);
                if (elite) {
                    if(roll<45) chest.tickets=2;
                    else if(roll<80) chest.waiting=restorative(rng);
                    else if(roll<90) chest.waiting=temporaries(rng).getFirst();
                    else if(roll<95) chest.part=randomPart(rng);
                    else weaponOrPart(chest,rng);
                } else {
                    if(roll<50) chest.tickets=1;
                    else if(roll<85) chest.waiting=restorative(rng);
                    else if(roll<95) chest.waiting=temporaries(rng).getFirst();
                    else if(rng.nextBoolean()) chest.part=randomPart(rng);
                    else weaponOrPart(chest,rng);
                }
            }
            if (chest.weapon == null && chest.part == null && chest.waiting == null && chest.tickets == 0) {
                chest.tickets = kind == ChestKind.ELITE ? 2 : 1;
            }
            return chest;
        });
    }
    Chest chest(int stage,int id,ChestKind kind) {
        RoomKey key=new RoomKey(stage,id);
        Chest chest=prepareChest(stage,id,kind);
        // A pending offer can become stale while the player visits another room.
        if (!chest.weaponTaken && chest.weapon != null && weapons.collected(chest.weapon)) {
            chest.weapon = null;
            weaponOrPart(chest,stream(key,0x6e4f3a91L));
        }
        if(!chest.opened) {
            if (chest.kind != ChestKind.BOSS && guaranteedWeaponChestPending(stage)) {
                var previous=previousGuaranteedWeapon.get();
                if (chest.weapon == null || chest.weapon==previous)
                    guaranteedWeapon(chest,stream(key,0x1a2b3c4dL));
                earlyWeaponGranted=true;
            }
            chest.opened=true;
            if(chest.coins>0) awardCoins(chest,chest.coins);
            if(chest.tickets>0) {
                tickets.accept(chest.tickets);
                chest.receipts.add("改枪券 +"+chest.tickets);
            }
            discover(chest.weapon);
            discover(chest.part);
            if(chest.weapon!=null && weapons.unlock(chest.weapon)) recordWeapon(chest);
        }
        if(carried==null) exchangeBottle(chest);
        return chest;
    }
    private void recordWeapon(Chest chest) {
        chest.weaponTaken=true;
        rememberGuaranteedWeapon.accept(chest.weapon);
        chest.receipts.add("获得武器 "+chest.weapon.displayName);
    }
    List<WeaponState.Profile> carriedWeapons() {
        return WeaponState.WEAPONS.stream().filter(weapons::unlocked).toList();
    }
    boolean declineWeapon(Chest chest) {
        if (!chest.opened || chest.weaponTaken || chest.weapon==null) return false;
        chest.receipts.add("已放弃 " + chest.weapon.displayName);
        chest.weapon = null;
        return true;
    }
    boolean replaceWeapon(Chest chest, WeaponState.Profile old) {
        if (!chest.opened || chest.weaponTaken || chest.weapon==null
                || !weapons.replaceWeapon(old,chest.weapon)) return false;
        recordWeapon(chest);
        return true;
    }
    private Potion restorative(Random rng) {
        boolean large=rng.nextInt(4)==0;
        if(rng.nextBoolean()) return large?Potion.LIFE_LARGE:Potion.LIFE_SMALL;
        return large?Potion.ENERGY_LARGE:Potion.ENERGY_SMALL;
    }
    private void awardCoins(Chest c,int n) {
        int amount=acquired.contains(Passive.PICKER)?(int)Math.ceil(n*1.5):n;
        vitals.addCoins(amount);
        c.receipts.add("金币 +"+amount);
    }
    boolean exchangeBottle(Chest c) {
        if(c.waiting==null) return false;
        c.waiting=putInBelt(c.waiting);
        c.lastTaken=carried;
        return true;
    }
    Potion putInBelt(Potion next) {
        Potion previous=carried;
        carried=next;
        return previous;
    }
    void resolvePart(Chest c,boolean install) {
        if(c.part==null) return;
        discover(c.part);
        boolean store=storeOnly(c.part);
        if(install && !weapons.receive(c.part)) return;
        if(install) c.receivedPart=c.part;
        c.receipts.add((!install?"已放弃 ":store?"已入库 ":"已安装 ")+c.part.name);
        c.part=null;
    }

    Shop shop(int stage,int id) {
        RoomKey key=new RoomKey(stage,id);
        return shops.computeIfAbsent(key, k -> new Shop(k, shelf(k, 0, List.of()),
                loopNumber >= 2 ? CampaignLoop.SECOND.shopFreeRefreshes() : 0));
    }

    private List<Offer> shelf(RoomKey key, int refreshCount, List<Offer> previous) {
        int stage = key.stage();
        Random rng = stream(key, 0xbbcb4aaaL ^ (refreshCount * 0x517cc1b727220a95L));
        var types = temporaries(rng);
        var goods = new ArrayList<>(List.of(new Offer(Potion.LIFE_SMALL,null,shopPrice(6,stage)),
                new Offer(Potion.ENERGY_SMALL,null,shopPrice(4,stage)),
                new Offer(types.get(0),null,shopPrice(6,stage)), new Offer(types.get(1),null,shopPrice(6,stage))));
        var slots = new ArrayList<>(Arrays.asList(WeaponMod.Slot.values()));
        Collections.shuffle(slots, rng);
        for (var slot : slots.subList(0, 2)) {
            var pool = Arrays.stream(WeaponMod.values()).filter(mod -> mod.slot == slot && mod.availableInDemo()
                    && weapons.compatibleProfile(mod) != null).toList();
            var fresh = pool.stream().filter(mod -> previous.stream().noneMatch(o -> o.mod() == mod)).toList();
            if (!fresh.isEmpty()) pool = fresh;
            if (pool.isEmpty()) goods.add(new Offer(null,null,shopPrice(6,stage)));
            else goods.add(new Offer(null,pool.get(rng.nextInt(pool.size())),
                    shopPrice(slot == WeaponMod.Slot.IMPACT ? 8 : 10, stage)));
        }
        return goods;
    }

    boolean canRefresh(Shop shop) {
        return shop.freeRefreshes > 0 && shops.get(shop.key) == shop;
    }

    boolean refreshShop(Shop shop) {
        if (!canRefresh(shop)) return false;
        var next = shelf(shop.key, shop.refreshCount + 1, shop.goods);
        for (int i = 0; i < next.size(); i++) {
            if (shop.leftAt(i) != null) continue;
            shop.stock.set(i, next.get(i));
            shop.sold.remove(i);
        }
        shop.freeRefreshes--;
        shop.refreshCount++;
        return true;
    }

    private static int shopPrice(int basePrice,int stage) {
        return basePrice + 2 * (stage - 1);
    }
    int shopCredit(Shop shop) {
        if (!clearedOnFloor) return 0;
        // Shops are stocked on floor entry. Only lock the shortfall on the first successful sale.
        if (!shop.creditLocked) return Math.max(0,shop.basicKitPrice-vitals.coins());
        return shop.remainingCredit;
    }
    boolean purchase(Shop shop,int index,boolean confirmed) {
        if(index<0 || index>=shop.goods.size() || shop.sold(index)) return false;
        Offer offer=shop.goods.get(index);
        discover(offer.mod);
        int credit=shopCredit(shop);
        int cost=offer.coinsDue(credit);
        if(vitals.coins()<cost || !confirmed && (offer.mod!=null || offer.potion!=null && carried!=null)) return false;
        if(offer.mod!=null && !weapons.receive(offer.mod)) return false;
        vitals.setCoins(vitals.coins() - cost);
        shop.remainingCredit=Math.max(0,credit-offer.price);
        shop.creditLocked = true;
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
    boolean storeOnly(WeaponMod part) {
        return weapons.compatibleProfile(part)==null || replacedBy(part)==part;
    }
    String partDetails(WeaponMod part) { return part.detailsFor(weapons.compatibleProfile(part)); }
    String partDescription(WeaponMod part) { return part.descriptionFor(weapons.compatibleProfile(part)); }
    WeaponState.Profile switchFor(WeaponMod part) {
        var target = weapons.compatibleProfile(part);
        return target == weapons.equipped() ? null : target;
    }
    WeaponMod replacedBy(WeaponMod part) { return weapons.installed(weapons.compatibleProfile(part),part.slot); }
    Potion carried() { return carried; }
    boolean inBattle() { return fighting; }
    String slotText() { return carried==null ? "空" : carried.title; }
    String effectText() { return doseReadout; }
    List<HudDose> hudDoses() { return hudDoses; }
    private void refreshDoses() {
        var text=new StringBuilder();
        var readout=new ArrayList<HudDose>(doses.size());
        int count=0;
        for(var entry:doses.entrySet()) {
            if(count==0) text.append(fighting ? "生效中" : "下一战");
            if(count==3) text.append('\n');
            text.append("  ").append(entry.getKey().title).append(' ').append(entry.getValue()).append("战");
            readout.add(new HudDose(entry.getKey(),entry.getValue(),fighting));
            count++;
        }
        doseReadout=text.toString();
        hudDoses=List.copyOf(readout);
    }
    List<String> passiveNames() { return acquired.stream().map(passive -> passive.title).toList(); }
    String passiveText() { return String.join("  ", passiveNames()); }
    String drink() {
        if(carried==null) return "药槽为空";
        var used=carried;
        if(used.life()) {
            if(vitals.health()==vitals.maxHealth() && vitals.poison()<0) return "生命已满，药水保留";
            vitals.setHealth(Math.min(vitals.health()+used.restore,vitals.maxHealth()));
            vitals.clearPoison();
        } else if(used.rooms==0) {
            if(weapons.energy()==weapons.capacity()) return "能量已满，药水保留";
            weapons.restore(used.restore);
        } else {
            int duration=used.rooms+(acquired.contains(Passive.AFTERTASTE)?1:0);
            doses.merge(used,duration,Integer::sum);
            refreshDoses();
            if(used==Potion.ARMOR) {
                vitals.setShield(Math.min(vitals.shield()+3,vitals.shieldCapacity()));
                if(fighting) vitals.shortenRechargeDelay(shieldRechargeDelay(2));
            }
        }
        carried=null;
        if(used.rooms==0) return "已饮用"+used.title+"："+used.effect;
        return used.title+"（"+(fighting?"生效中":"下一战生效")+"，剩余 "+doses.get(used)+" 场）";
    }
    void beginBattle() {
        fighting=true;
        refreshDoses();
        vitals.setRegenDelay(active(Potion.ARMOR)?shieldRechargeDelay(2):shieldRechargeDelay(5));
    }
    void enterFreshFloor(int stage) {
        enterFreshFloor(stage,1);
    }
    void enterFreshFloor(int stage,int loopNumber) {
        this.loopNumber=Math.max(1,loopNumber);
        fighting = false;
        clearedOnFloor = false;
        refreshDoses();
        vitals.setRegenDelay(shieldRechargeDelay(5));
        if(acquired.contains(Passive.RENEWAL)) vitals.setHealth(Math.min(vitals.maxHealth(),vitals.health()+1));
        chests.keySet().removeIf(key -> key.stage() == stage);
        shops.keySet().removeIf(key -> key.stage() == stage);
    }
    void clearBattle() {
        if(!fighting) return;
        fighting=false;
        clearedOnFloor=true;
        doses.replaceAll((p,rooms)->rooms-1);
        doses.values().removeIf(rooms -> rooms<=0);
        refreshDoses();
        vitals.setRegenDelay(shieldRechargeDelay(5));
    }
    private boolean active(Potion p) { return fighting && doses.containsKey(p); }
    boolean power() { return active(Potion.POWER); }
    boolean saving() { return active(Potion.SAVING); }
    double walkMultiplier() { return active(Potion.STRIDE)?1.3:1; }
    double dashCooldownMultiplier() {
        return (active(Potion.DASH)?.55:1)*(acquired.contains(Passive.SHADOW_STEP)?.75:1);
    }
    double dashDistanceMultiplier() { return acquired.contains(Passive.STRIDE)?1.3:1; }
    double shieldHalfAngle() { return acquired.contains(Passive.ARC)?180:60; }
    private double shieldRechargeDelay(double base) {
        return Math.max(0,base-(acquired.contains(Passive.TRICKLE)?1:0));
    }
    void enemyDefeated() {
        if(!acquired.contains(Passive.HARVEST)) return;
        if(++harvestKills%15==0) vitals.setHealth(Math.min(vitals.maxHealth(),vitals.health()+1));
    }
    void bossDefeated() { enemyDefeated(); }
    boolean trapImmune() { return acquired.contains(Passive.TRAP); }
    boolean fireImmune() { return acquired.contains(Passive.FIRE); }
    boolean poisonImmune() { return acquired.contains(Passive.ANTIDOTE); }
    int resonanceCount(WeaponMod.Theme theme) { return weapons.resonanceCount(theme); }
    boolean resonance(WeaponMod.Theme theme) { return weapons.hasResonance(theme); }
    EnumMap<WeaponMod.Theme,Integer> resonanceCounts() {
        var counts=new EnumMap<WeaponMod.Theme,Integer>(WeaponMod.Theme.class);
        for (var theme:WeaponMod.Theme.values()) counts.put(theme,resonanceCount(theme));
        return counts;
    }
    Set<WeaponMod.Theme> resonances() {
        var themes=EnumSet.noneOf(WeaponMod.Theme.class);
        for (var theme:WeaponMod.Theme.values()) if(resonance(theme)) themes.add(theme);
        return themes;
    }
    boolean passivePending(int stage) { return (stage==4 || stage==5) && !awarded.contains(stage); }
    List<Passive> passives(int stage) {
        if(!passivePending(stage)) return List.of();
        return deals.computeIfAbsent(stage,k -> {
            var pool=new ArrayList<>(List.of(Passive.values())); pool.removeAll(acquired);
            if(vitals.maxHealth()>=10) pool.remove(Passive.HEART);
            if(vitals.maxShield()>=10) pool.remove(Passive.SHIELD);
            Collections.shuffle(pool,stream(new RoomKey(k,0),0x3daed018L));
            var options=new ArrayList<Passive>();
            boolean immune=false;
            for(var p:pool) {
                if(p.immunity() && immune) continue;
                options.add(p);
                immune|=p.immunity();
                if(options.size()==3) break;
            }
            options.forEach(this::discover);
            return List.copyOf(options);
        });
    }
    boolean choose(int stage, Passive passive) {
        if(passive == null || acquired.contains(passive) || !passives(stage).contains(passive)) return false;
        discover(passive);
        awarded.add(stage); acquired.add(passive);
        deals.values().removeIf(offers -> offers.contains(passive));
        weapons.setPassives(acquired);
        switch(passive) {
            case CELL -> weapons.increaseCapacity();
            case HEART -> { vitals.setMaxHealth(vitals.maxHealth() + 1); vitals.setHealth(vitals.health() + 1); }
            case SHIELD -> { vitals.setMaxShield(vitals.maxShield() + 1); vitals.setShield(vitals.shield() + 1); }
            case ANTIDOTE -> vitals.clearPoison();
            case LAST_STAND -> vitals.enableLastStand();
            case TRICKLE -> {
                double delay=shieldRechargeDelay(5);
                vitals.shortenRechargeDelay(delay);
            }
            default -> { }
        }
        return true;
    }

    record ChestState(RoomKey key, ChestKind kind, List<String> receipts, Potion waiting, Potion lastTaken,
                      WeaponState.Profile weapon, WeaponMod part, int coins, int energy, int tickets,
                      boolean opened, boolean weaponTaken, WeaponMod receivedPart) {
        ChestState {
            Objects.requireNonNull(key);
            Objects.requireNonNull(kind);
        }

        ChestState(RoomKey key, Chest c) {
            this(key, c.kind, List.copyOf(c.receipts), c.waiting, c.lastTaken, c.weapon, c.part, c.coins,
                    c.energy, c.tickets, c.opened, c.weaponTaken, c.receivedPart);
        }

        Chest restore() {
            var chest = new Chest(kind);
            chest.receipts.addAll(receipts);
            chest.waiting = waiting;
            chest.lastTaken = lastTaken;
            chest.weapon = weapon;
            chest.part = part;
            chest.coins = coins;
            chest.energy = energy;
            chest.tickets = tickets;
            chest.opened = opened;
            chest.weaponTaken = weaponTaken;
            chest.receivedPart = receivedPart;
            return chest;
        }
    }

    record ShopState(RoomKey key, List<Offer> goods, int remainingCredit, Set<Integer> sold,
                     Map<Integer,Potion> leftOnCounter, int freeRefreshes, int refreshCount, boolean creditLocked) {
        ShopState {
            Objects.requireNonNull(key);
            goods = List.copyOf(goods);
            if (freeRefreshes < 0 || refreshCount < 0 || freeRefreshes > 1 || refreshCount > 1
                    || freeRefreshes + refreshCount > 1 || freeRefreshes > 0 && goods.size() != 6)
                throw new IllegalArgumentException("Invalid shelf refresh state");
        }

        ShopState(RoomKey key, Shop shop) {
            this(key, shop.goods, shop.remainingCredit, Set.copyOf(shop.sold), Map.copyOf(shop.leftOnCounter),
                    shop.freeRefreshes, shop.refreshCount, shop.creditLocked);
        }

        Shop restore() {
            var shop = new Shop(key, goods, freeRefreshes);
            shop.refreshCount = refreshCount;
            shop.creditLocked = creditLocked;
            shop.remainingCredit = remainingCredit;
            shop.sold.addAll(sold);
            shop.leftOnCounter.putAll(leftOnCounter);
            return shop;
        }
    }

    record State(int loopNumber, boolean earlyWeaponGranted, boolean clearedOnFloor, int harvestKills,
                 Set<Passive> acquired, Set<Integer> awarded, Map<Integer,List<Passive>> deals,
                 Potion carried, Map<Potion,Integer> doses, List<ChestState> chests, List<ShopState> shops) {
        State {
            if (loopNumber < 1 || doses.values().stream().anyMatch(count -> count <= 0))
                throw new IllegalArgumentException("Invalid loop number or potion duration");
        }
    }

    State save(int stage) {
        return new State(loopNumber, earlyWeaponGranted, clearedOnFloor, harvestKills, Set.copyOf(acquired),
                Set.copyOf(awarded), Map.copyOf(deals), carried, Map.copyOf(doses),
                chests.entrySet().stream().filter(e -> e.getKey().stage == stage)
                        .map(e -> new ChestState(e.getKey(), e.getValue())).toList(),
                shops.entrySet().stream().filter(e -> e.getKey().stage == stage)
                        .map(e -> new ShopState(e.getKey(), e.getValue())).toList());
    }

    void restore(State s) {
        loopNumber = s.loopNumber;
        earlyWeaponGranted = s.earlyWeaponGranted;
        clearedOnFloor = s.clearedOnFloor;
        harvestKills = s.harvestKills;
        acquired.clear();
        acquired.addAll(s.acquired);
        weapons.setPassives(acquired);
        awarded.clear();
        awarded.addAll(s.awarded);
        deals.clear();
        deals.putAll(s.deals);
        carried = s.carried;
        doses.clear();
        doses.putAll(s.doses);
        fighting = false;
        refreshDoses();
        chests.clear();
        s.chests.forEach(c -> chests.put(c.key, c.restore()));
        shops.clear();
        s.shops.forEach(shop -> shops.put(shop.key, shop.restore()));
    }

    boolean opened(int stage, int roomId) {
        Chest chest = chests.get(new RoomKey(stage, roomId));
        return chest != null && chest.opened;
    }
}
