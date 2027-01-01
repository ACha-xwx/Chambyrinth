package com.chambyrinth;

import com.chambyrinth.map.*;
import com.almasb.fxgl.entity.Entity;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Circle;
import java.util.*;

final class GrassBattle {
    interface World {
        Entity place(Node node, Point2D at, int depth);
        void remove(Entity e);
        void hurt(int damage);
        default void explosiveHit() { hurt(2, "EXPLOSIVE"); }
        default void fireBarrelHit(int damage) { hurt(damage); }
        default void hurt(int damage, String source) { hurt(damage); }
        default void encountered(GrassEnemy enemy) {}
        default boolean bladeHit(Point2D push) { hurt(1); return true; }
        default void sound(GameSound cue) {}
        default void absorbed(Point2D at) {}
        default void reflected(Point2D at, ReflectShield.ContactResult result) {}
        default void enemyHit(VolleyBudget volley, boolean critical, boolean majorImpact) {}
        default double flashStrength() { return 1; }
        default void slamImpact() {}
        default void freeze(double duration) {}
        default void freezePlayerFromSeed() {}
        default void enemyDefeated() {}
        default void enemyDefeated(Point2D at, boolean burning) { enemyDefeated(); }
        default void enemyDefeated(Point2D at, boolean burning, boolean environmental) {
            enemyDefeated(at, burning);
        }
        default void poisonPlayer(double duration) {}
        default void poisonPlayer(double duration,double damageMultiplier) { poisonPlayer(duration); }
        default void millSurge(Point2D push) { hurt(1); }
        default void bossZoneDamage(SlimeEncounter.ZoneElement element) { hurt(1); }
        default void bindPlayer(double duration) {}
        default void vortexPull(Point2D displacement) {}
        default void knockback(Point2D direction,double distance) {}
        default double particleStrength() { return 1; }
        ReflectShield reflector();
        void hazard(FloorHazard.Type type);
        void reward(int coins, int energy);
        default void chargeBattleSlot(int amount) {}
        default void healPlayer(int amount) {}
        void cleared(int roomId, Point2D chest);
        default void trialExpired() { }
        default void trialFinished(int roomId, boolean success) { }
    }
    record TrialProgress(int kills, int total, double remaining) { }
    private record Actor(GrassEnemy mob, Entity entity, ImageView sprite, ImageView buffMarker,
                         Rectangle cue, Rectangle health, VineWhip whip, Node mirrorRing,
                         ImageView cannonGlint, Circle burrowRing, TwinTether.ReviveGauge reviveGauge, BombFuseVisual bombFuse,
                         ImageView chargeLine, javafx.scene.shape.Ellipse weakpoint) {}
    private record TwinLink(TwinTether tether, Entity entity) {}
    private static final class BombFuseVisual {
        final Group floor = new Group();
        final Circle ring = new Circle(GrassEnemy.BOMB_ORC_BLAST_RADIUS, Color.web("#FF4A281A"));
        final Circle fill = new Circle(1, Color.web("#FF683834"));
        final javafx.scene.text.Text label = new javafx.scene.text.Text("3");
        final Entity floorEntity;

        BombFuseVisual(Point2D at, World world) {
            ring.setStroke(Color.web("#FF5A36"));
            ring.setStrokeWidth(2);
            ring.getStrokeDashArray().addAll(6.0, 4.0);
            ring.setMouseTransparent(true);
            fill.setMouseTransparent(true);
            floor.getChildren().addAll(ring, fill);
            floor.setMouseTransparent(true);
            floor.setVisible(false);
            floorEntity = world.place(floor, at, 4);

            label.setFont(javafx.scene.text.Font.font(ChambyrinthApp.pixelFontFamily, 14));
            label.setFill(Color.web("#FFE47A"));
            label.setStroke(Color.web("#2B110B"));
            label.setStrokeWidth(1.2);
            label.setMouseTransparent(true);
            label.setVisible(false);
            label.setX(-5);
            label.setY(-90);
        }
    }
    private record Missile(SeedBolt bolt, Entity entity, ImageView sprite, GrassEnemy owner) {}
    private record AxeMissile(AxeFlight flight, GrassEnemy owner, Entity entity, ThrownAxeSprite sprite) {}
    private record CrescentMissile(CrescentBlade blade, GrassEnemy owner, Entity entity, CrescentBlade.Sprite sprite) {}
    private record CannonMissile(CannonOrb orb, GrassEnemy owner, Entity entity, ImageView sprite) {}
    private record BombMissile(ThrownBomb bomb, GrassEnemy owner, Entity bombEntity, ImageView sprite,
                               Entity shadowEntity, Circle shadow, Entity warningEntity,
                               Circle outerRing, Circle fillRing) {}
    private static final class Drop {
        Point2D at;
        final Entity entity;
        final ImageView coinView;
        final int coins, energy;
        double spinAge;
        boolean attracted;
        Drop(Point2D at, Entity entity, ImageView coinView, int coins, int energy) {
            this.at=at;this.entity=entity;this.coinView=coinView;this.coins=coins;this.energy=energy;
        }
    }

    private final CampaignLoop loop;
    private final World world;
    private final ShotField shots;
    private final List<SolidBounds> solids;

    private final EnemyArt art=new EnemyArt();
    private final Image hostileSeed=seedImage(false,false), frozenSeed=seedImage(false,true), returnedSeed=seedImage(true,false);
    private final Map<Integer,Room> rooms=new HashMap<>();
    private static final class Remnant {
        final Entity entity; final GrassEnemy mob; final ImageView sprite;
        double age;
        Remnant(Actor a){entity=a.entity;mob=a.mob;sprite=a.sprite;}
    }
    private record SporePool(Room room, AcidPool pool) {}
    private final List<Remnant> remnants=new ArrayList<>();
    private final List<SporePool> spores=new ArrayList<>();
    private final List<ThunderStrike> thunderStrikes=new ArrayList<>();
    private final List<GravityVortex> vortices=new ArrayList<>();
    private final List<Missile> missiles=new ArrayList<>();
    private final List<AxeMissile> axeMissiles=new ArrayList<>();
    private final List<CrescentMissile> crescentMissiles=new ArrayList<>();
    private final List<CannonMissile> cannonMissiles=new ArrayList<>();
    private final List<BombMissile> bombMissiles=new ArrayList<>();
    private final List<Drop> drops=new ArrayList<>();
    private final BattleDoors doors;
    private static final double WARNING_START = 1;
    private static final double NEXT_WAVE_AT = 3;
    private static final double EMERGENCE_SECONDS = .30;
    static final double SUPPORT_AURA_RANGE = EnemyKind.RED_BUD.reach;
    static final double SHIELD_SUPPORT_PAIR_CHANCE = .05;
    private static final String SUMMON_FX = "spawn/summon-rise";
    private final List<Entity> marks=new ArrayList<>();
    private Room active;
    private Point2D lastPlayer = Point2D.ZERO;

    enum CountUnit { PER_WAVE, PER_ROOM }
    interface WaveSizes { int size(int wave); }
    record StageWaves(int twoWaveWeight, int threeWaveWeight, CountUnit unit, int min, int max) {
        // All campaign layouts have safe spawn positions for up to twelve enemies at once.
        private static final int MAX_PER_WAVE = 12;

        int rollBound(boolean allowFour) { return allowFour ? 100 : twoWaveWeight + threeWaveWeight; }
        int waves(int roll) {
            if (roll < twoWaveWeight) return 2;
            return roll < twoWaveWeight + threeWaveWeight ? 3 : 4;
        }
        WaveSizes plan(int waves, Random random) {
            if (unit == CountUnit.PER_WAVE) {
                // Keep early floors' random draws interleaved with spawning as before.
                return wave -> min == max ? min : min + random.nextInt(max - min + 1);
            }
            int count = random.nextInt(min, Math.min(max, waves * MAX_PER_WAVE) + 1);
            int base = count / waves;
            int extra = count % waves;
            // Wave numbers start at one. Give any remainder to the last waves.
            return wave -> wave > waves - extra ? base + 1 : base;
        }
    }
    static final List<StageWaves> STAGES = List.of(
            new StageWaves(80,18,CountUnit.PER_WAVE,6,6),
            new StageWaves(65,30,CountUnit.PER_WAVE,7,8),
            new StageWaves(45,55,CountUnit.PER_ROOM,18,21),
            new StageWaves(30,70,CountUnit.PER_ROOM,20,24),
            new StageWaves(20,80,CountUnit.PER_ROOM,22,26));
    static int eliteGroupSize(int stage) { return stage+1; }
    static int coins(boolean elite,double roll) { return (elite?3:0)+(roll<.18?2:0); }
    static int coins(boolean elite,double roll,boolean trapKill) {
        return coins(elite,roll)+(trapKill?2:0);
    }
    static int energy(double roll) { return roll<.50?4:0; }

    private static final class SpikeGroup {
        final List<FloorHazard> spikes;
        final Set<GrassEnemy> victims = new HashSet<>();
        final double delay;
        boolean playerHit;
        long cycle;

        SpikeGroup(List<ArenaGrid.SpikeSite> sites,int group) {
            spikes = sites.stream().map(site -> new FloorHazard(FloorHazard.Type.SPIKE,site.at())).toList();
            var spike = spikes.getFirst();
            delay = group*(FloorHazard.REST+spike.wind+spike.live)/2;
        }

        void advance(double time) {
            var spike = spikes.getFirst();
            double period = FloorHazard.REST+spike.wind+spike.live;
            double clock = time+FloorHazard.REST-FloorHazard.INITIAL_REST-delay;
            long currentCycle = clock<0 ? 0 : (long)(clock/period);
            if (currentCycle!=cycle) {
                cycle=currentCycle;
                clearHits();
            }
            double phase = clock-currentCycle*period-FloorHazard.REST;
            for (var tile : spikes) tile.showPhase(phase);
        }

        void clearHits() {
            playerHit=false;
            victims.clear();
        }
    }

    private static class Room {
        ArenaGrid grid;
        final Random spawn,loot;
        final Random attackRolls;
        final List<Actor> actors=new ArrayList<>();
        final List<TwinLink> tethers=new ArrayList<>();
        final List<SpikeGroup> spikeGroups;
        double spikeTime;
        final int total,stage;
        final WaveSizes sizes;
        final boolean eliteRoom, trialRoom;
        int wave=1;
        double intermission=-1;
        List<Point2D> sites;
        boolean cleared;
        double trialLeft;
        Room(ArenaGrid grid,long seed,int limit,int stage) {
            this.stage=stage;
            this.grid=grid;
            var groups = new TreeMap<Integer,List<ArenaGrid.SpikeSite>>();
            for (var site : grid.spikeSites) groups.computeIfAbsent(site.group(),key -> new ArrayList<>()).add(site);
            spikeGroups = groups.entrySet().stream().map(group -> new SpikeGroup(group.getValue(),group.getKey())).toList();
            spawn=new Random(seed);
            loot=new Random(~seed);
            attackRolls=new Random(seed ^ 0x4f1bbcdc6762c1a9L);
            var tuning = STAGES.get(stage-1);
            trialRoom = isTrialRoom(grid.room);
            eliteRoom = grid.room.kind() == RoomKind.ELITE || trialRoom;
            total = trialRoom || limit==1 ? 1 : eliteRoom ? spawn.nextInt(1, 4) : tuning.waves(spawn.nextInt(tuning.rollBound(limit==4)));
            sizes = trialRoom ? wave -> EventRoom.TRIAL_ELITES
                    : eliteRoom ? wave -> eliteGroupSize(stage) : tuning.plan(total,spawn);
        }
        int groupSize() {
            return sizes.size(wave);
        }
    }

    GrassBattle(GameMap map,List<SolidBounds> solids,ShotField shots,World world,int stage,BattleDoors doors) {
        this(map, solids, shots, world, stage, doors, CampaignLoop.FIRST);
    }

    GrassBattle(GameMap map, List<SolidBounds> solids, ShotField shots, World world, int stage,
                BattleDoors doors, CampaignLoop loop) {
        this.loop = loop;
        this.world=world;this.shots=shots;
        this.solids=solids;
        this.doors=doors;
        Set<Integer> longRooms=new HashSet<>();
        for (var node:map.rooms()) if (node.kind()==RoomKind.COMBAT || node.kind()==RoomKind.ELITE || isTrialRoom(node)) {
            int limit=longRooms.size()>=2 || node.doors().values().stream().anyMatch(longRooms::contains)?3:4;
            Room room=new Room(new ArenaGrid(node,solids),map.seed()^((node.id()+1L)*0x9e3779b97f4a7c15L),limit,stage);
            if (room.total==4) longRooms.add(node.id());
            rooms.put(node.id(),room);
            for (var group : room.spikeGroups) {
                for (var spike : group.spikes) world.place(spike.view,spike.at.add(-28,-28),4);
            }
            if (!room.trialRoom) {
                room.sites=room.grid.spawnPoints(room.spawn,null,room.groupSize());
                spawnWave(room,null);
            }
        }
    }

    private static boolean isTrialRoom(RoomNode node) {
        return node.kind() == RoomKind.EVENT && node.template().interactions().stream()
                .anyMatch(fixture -> EventRoom.Type.TRIAL.fixtureId.equals(fixture.id()));
    }
    GrassBattle(RoomNode yard, List<SolidBounds> solids, ShotField shots, World world, BattleDoors doors) {
        this.loop = CampaignLoop.FIRST;
        this.world=world;
        this.shots=shots;
        this.solids=solids;
        this.doors=doors;
        rooms.put(yard.id(),new Room(new ArenaGrid(yard,solids),0,1,1));
    }

    void startTrainingFight(int id, EnemyKind kind, List<Point2D> sites, Point2D player, int health) {
        active=rooms.get(id);
        active.cleared=false;
        lastPlayer=player;
        for (Point2D site : sites) {
            var enemy=new GrassEnemy(kind,false,site);
            enemy.hp=health;
            placeEnemy(active,enemy,player);
        }
    }

    void startTwinFight(int id, Point2D crimsonAt, Point2D azureAt, Point2D player) {
        active = rooms.get(id);
        active.cleared = false;
        var crimson = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.TWIN_HEART, crimsonAt, active.attackRolls,
                loop.enemyHealthMultiplier(), GrassEnemy.Affix.NONE);
        var azure = new GrassEnemy(EnemyKind.SCOUT, GrassEnemy.EliteType.TWIN_HEART, azureAt, active.attackRolls,
                loop.enemyHealthMultiplier(), GrassEnemy.Affix.NONE);
        GrassEnemy.bindTwins(crimson, azure);
        placeEnemy(active, crimson, player);
        placeEnemy(active, azure, player);
        addTwinTether(active, crimson, azure);
    }

    List<GrassEnemy> activeEnemies() {
        return active == null ? List.of() : active.actors.stream().map(Actor::mob).toList();
    }

    int activeTetherCount() {
        return active == null ? 0 : active.tethers.size();
    }

    void spawnTestEnemy(int id, GrassEnemy enemy, Point2D player) {
        active=rooms.get(id);
        active.cleared=false;
        placeEnemy(active,enemy,player);
        enemy.arrival=0;
    }

    void addTrainingEnemy(int id, GrassEnemy enemy, Point2D player) {
        active = rooms.get(id);
        active.cleared = false;
        lastPlayer = player;
        placeEnemy(active, enemy, player);
    }

    void launchTrainingSeed(Point2D start, double speed) {
        placeSeed(new SeedBolt(start,new Point2D(-1,0),0,1,false,speed),null);
    }

    double trainingSeedTimeToShield(Point2D feet) {
        if (missiles.isEmpty()) return Double.POSITIVE_INFINITY;
        SeedBolt bolt=missiles.getFirst().bolt;
        double offsetY=bolt.position.getY()-(feet.getY()-10);
        if (bolt.reflected || Math.abs(offsetY)>=ReflectShield.RADIUS) return Double.POSITIVE_INFINITY;
        double shieldEdge=Math.sqrt(ReflectShield.RADIUS*ReflectShield.RADIUS-offsetY*offsetY);
        double distance=bolt.position.getX()-feet.getX()-shieldEdge;
        return distance>=0 ? distance/bolt.speed : Double.POSITIVE_INFINITY;
    }

    boolean updateTrainingSeeds(int id, double dt, Point2D feet) {
        updateSeeds(rooms.get(id),dt,feet.add(0,-10));
        return !missiles.isEmpty();
    }

    private static Rectangle rect(double x,double y,double w,double h,String color) {
        var r=new Rectangle(x,y,w,h);r.setFill(Color.web(color));return r;
    }
    record WaveRoll(List<EnemyKind> kinds, GrassEnemy.EliteType[] elites) {}

    static WaveRoll rollWave(int stage, int count, boolean eliteRoom, Random random) {
        return rollWave(stage, count, eliteRoom, 1, random);
    }

    static WaveRoll rollWave(int stage, int count, boolean eliteRoom, int waveNumber, Random random) {
        return rollWave(stage, count, eliteRoom, waveNumber, false, random);
    }

    static WaveRoll rollWave(int stage, int count, boolean eliteRoom, int waveNumber, boolean rotor, Random random) {
        int guaranteedBoars = !eliteRoom && (stage == 3 || stage == 4 && rotor) ? (rotor ? 2 : 1) : -1;
        boolean shieldSupportPair = !eliteRoom && stage >= 2 && count >= 2
                && random.nextDouble() < SHIELD_SUPPORT_PAIR_CHANCE;
        int guaranteedShields = shieldSupportPair ? 1 : (!eliteRoom && stage == 2 ? 1 : -1);
        List<EnemyKind> kinds = GrassRoster.wave(stage, count, eliteRoom, waveNumber, guaranteedBoars, guaranteedShields, random);
        GrassEnemy.EliteType[] elites = rollEliteTypes(eliteRoom, kinds, shieldSupportPair, random);
        return new WaveRoll(kinds, elites);
    }

    private void spawnWave(Room r,Point2D player) {
        var layout = r.wave==1 ? MeadowStudyLayout.forRoom(r.grid.room) : null;
        boolean preview = layout!=null && r.grid.room.template().meadow()==null;
        List<EnemyKind> kinds;
        GrassEnemy.EliteType[] eliteTypes;
        if (preview) {
            kinds = GrassRoster.studyOpening(r.sites.size(), r.spawn);
            eliteTypes = rollEliteTypes(r.eliteRoom, kinds, false, r.spawn);
        } else {
            var rolled = rollWave(r.stage, r.sites.size(), r.eliteRoom, r.wave, layout == MeadowStudyLayout.ROTOR_YARD, r.spawn);
            kinds = rolled.kinds();
            eliteTypes = rolled.elites();
        }
        if (layout!=null) r.sites = layout.opening(r.grid,kinds,r.sites,r.spawn,preview);
        r.sites = pairShieldNearSupport(kinds, eliteTypes, r.sites);
        GrassEnemy pendingTwin = null;
        for (int i=0;i<r.sites.size();i++) {
            var affix = GrassEnemy.Affix.roll(loop, eliteTypes[i], r.spawn);
            GrassEnemy m = new GrassEnemy(kinds.get(i), eliteTypes[i], r.sites.get(i), r.attackRolls,
                    loop.enemyHealthMultiplier(), affix);
            if (m.isTwinElite()) {
                if (pendingTwin == null) {
                    pendingTwin = m;
                    placeEnemy(r, m, player);
                } else {
                    GrassEnemy.bindTwins(pendingTwin, m);
                    placeEnemy(r, m, player);
                    addTwinTether(r, pendingTwin, m);
                    pendingTwin = null;
                }
            } else {
                placeEnemy(r,m,player);
            }
        }
    }

    private void addTwinTether(Room r, GrassEnemy crimson, GrassEnemy azure) {
        var tether = new TwinTether(crimson, azure);
        boolean visible = crimson.arrival <= 0 && azure.arrival <= 0;
        tether.updateVisual(0, crimson.heartAnchor(), azure.heartAnchor(), visible, false, 0);
        int z = Math.min(depth(crimson.feet), depth(azure.feet)) - 1;
        Entity entity = world.place(tether.view, Point2D.ZERO, z);
        r.tethers.add(new TwinLink(tether, entity));
    }

    private void clearTethers(Room r) {
        for (var link : r.tethers) world.remove(link.entity);
        r.tethers.clear();
    }

    private void pruneDeadTethers(Room r) {
        r.tethers.removeIf(link -> {
            boolean hasCrimson = findActor(r, link.tether.crimson) != null;
            boolean hasAzure = findActor(r, link.tether.azure) != null;
            if (!hasCrimson || !hasAzure) {
                world.remove(link.entity);
                return true;
            }
            return false;
        });
    }

    private static List<Point2D> pairShieldNearSupport(List<EnemyKind> kinds, GrassEnemy.EliteType[] elites,
                                                       List<Point2D> sites) {
        int supportIndex = -1, shieldIndex = -1;
        for (int i = 0; i < kinds.size(); i++) {
            if (elites[i] == GrassEnemy.EliteType.LILY_ACOLYTE) supportIndex = i;
            if (kinds.get(i) == EnemyKind.SHIELD_ORC) shieldIndex = i;
        }
        if (supportIndex < 0 || shieldIndex < 0) return sites;
        Point2D supportSite = sites.get(supportIndex);
        int nearest = shieldIndex;
        double bestDist = sites.get(shieldIndex).distance(supportSite);
        for (int i = 0; i < sites.size(); i++) {
            if (i == supportIndex) continue;
            double d = sites.get(i).distance(supportSite);
            if (d < bestDist) {
                bestDist = d;
                nearest = i;
            }
        }
        if (nearest == shieldIndex) return sites;
        var mutable = new ArrayList<>(sites);
        Collections.swap(mutable, shieldIndex, nearest);
        return mutable;
    }

    private void placeEnemy(Room r, GrassEnemy m, Point2D player) {
        var sprite=art.createSprite(m);
        var buffMarker=art.createSupportMarker(m,sprite);
        Circle burrowRing = m.isScavenger() ? new Circle(14, Color.web("#FFD85928")) : null;
        if (burrowRing != null) {
            burrowRing.setStroke(Color.web("#FFD859"));
            burrowRing.setStrokeWidth(1.5);
            burrowRing.setMouseTransparent(true);
            burrowRing.setVisible(false);
        }
        var chargeLine=m.isBoar() ? art.createBoarChargeLine() : null;
        var weakpoint=m.isBoar() ? new javafx.scene.shape.Ellipse(0,-19,15,7) : null;
        if(weakpoint!=null) {
            weakpoint.setFill(Color.TRANSPARENT);
            weakpoint.setStroke(Color.web("#fff08b"));
            weakpoint.setStrokeWidth(2);
            weakpoint.setVisible(false);
        }
        var group=new Group();
        if (burrowRing != null) group.getChildren().add(burrowRing);
        if(chargeLine!=null) group.getChildren().add(chargeLine);
        group.getChildren().addAll(sprite,buffMarker);
        if(weakpoint!=null) group.getChildren().add(weakpoint);
        var whip=m.vineElite ? new VineWhip() : null;
        if(whip!=null) group.getChildren().add(whip);
        var cannonGlint=m.isThornCannon() ? art.createCannonGlint() : null;
        if(cannonGlint!=null) group.getChildren().add(cannonGlint);
        var reviveGauge = m.isTwinElite() ? new TwinTether.ReviveGauge(m.isTwinAzure()) : null;
        var cue=rect(m.isScavenger()?-8:-5,m.isScavenger()?-33:(m.elite?-78:-37),
                m.isScavenger()?16:10,2,m.isScavenger()?"#ffd859":"#ffac66");
        cue.setVisible(false);
        var hp=rect(-8,m.isScavenger()?-29:(m.isBoar()?-40:(m.elite?-84:-33)),16,2,
                m.isScavenger()?"#74e888":(m.elite?"#ffd067":"#a9d28d"));
        hp.setVisible(m.elite);
        Node mirrorRing = m.affix == GrassEnemy.Affix.MIRROR ? EnemyArt.mirrorRing() : null;
        if (mirrorRing != null) group.getChildren().add(mirrorRing);
        if (m.affix != GrassEnemy.Affix.NONE)
            group.getChildren().add(EnemyArt.affixBadge(m.affix, buffMarker.getY()));
        BombFuseVisual bombFuse = m.isBombElite() ? new BombFuseVisual(m.feet, world) : null;
        if (bombFuse != null) group.getChildren().add(bombFuse.label);
        group.getChildren().addAll(hp,cue);
        if (reviveGauge != null) group.getChildren().add(reviveGauge);
        Entity e=world.place(group,m.feet,depth(m.feet));
        Actor a=new Actor(m,e,sprite,buffMarker,cue,hp,whip,mirrorRing,cannonGlint,burrowRing,reviveGauge,bombFuse,chargeLine,weakpoint);
        r.actors.add(a);
        if(player!=null) {
            m.arrival=EMERGENCE_SECONDS;
            updateEmergence(a);
            wake(a,r,player);
        }
    }

    private static boolean canBeElite(EnemyKind kind) {
        return kind != EnemyKind.THORN_CANNON && kind != EnemyKind.SCAVENGER
                && kind != EnemyKind.BOAR && kind != EnemyKind.SHIELD_ORC
                && kind != EnemyKind.MOLE_GOBLIN;
    }

    static GrassEnemy.EliteType[] selectEliteTypes(boolean eliteRoom, List<EnemyKind> kinds, Random spawn) {
        return rollEliteTypes(eliteRoom, kinds, false, spawn);
    }

    private static GrassEnemy.EliteType[] rollEliteTypes(boolean eliteRoom, List<EnemyKind> kinds,
                                                         boolean forceSupportPair, Random spawn) {
        var types = GrassEnemy.EliteType.values();
        var selected = new GrassEnemy.EliteType[kinds.size()];
        if (eliteRoom) {
            var soloTypes = Arrays.stream(types)
                    .filter(t -> t != GrassEnemy.EliteType.NONE && t != GrassEnemy.EliteType.TWIN_HEART)
                    .toArray(GrassEnemy.EliteType[]::new);
            var nonLilySoloTypes = Arrays.stream(soloTypes)
                    .filter(t -> t != GrassEnemy.EliteType.LILY_ACOLYTE)
                    .toArray(GrassEnemy.EliteType[]::new);
            boolean twinPlaced = false;
            boolean lilyPlaced = false;
            for (int i = 0; i < selected.length; i++) {
                if (selected[i] != null) continue;
                if (!canBeElite(kinds.get(i))) {
                    selected[i] = GrassEnemy.EliteType.NONE;
                    continue;
                }
                var pick = types[1 + spawn.nextInt(types.length - 1)];
                if (pick == GrassEnemy.EliteType.TWIN_HEART) {
                    int partner = -1;
                    if (!twinPlaced) {
                        for (int j = i + 1; j < selected.length; j++) {
                            if (selected[j] == null && canBeElite(kinds.get(j))) {
                                partner = j;
                                break;
                            }
                        }
                    }
                    if (partner >= 0) {
                        selected[i] = GrassEnemy.EliteType.TWIN_HEART;
                        selected[partner] = GrassEnemy.EliteType.TWIN_HEART;
                        twinPlaced = true;
                    } else {
                        var pool = lilyPlaced ? nonLilySoloTypes : soloTypes;
                        var fallback = pool[spawn.nextInt(pool.length)];
                        if (fallback == GrassEnemy.EliteType.LILY_ACOLYTE) lilyPlaced = true;
                        selected[i] = fallback;
                    }
                } else if (pick == GrassEnemy.EliteType.LILY_ACOLYTE) {
                    if (!lilyPlaced) {
                        selected[i] = GrassEnemy.EliteType.LILY_ACOLYTE;
                        lilyPlaced = true;
                    } else {
                        selected[i] = nonLilySoloTypes[spawn.nextInt(nonLilySoloTypes.length)];
                    }
                } else {
                    selected[i] = pick;
                }
            }
            return selected;
        }

        boolean hasShieldOrc = kinds.contains(EnemyKind.SHIELD_ORC);
        if (forceSupportPair && hasShieldOrc) {
            placeEliteType(selected, kinds, GrassEnemy.EliteType.LILY_ACOLYTE, spawn);
        }
        for (int typeIndex = 1; typeIndex < types.length; typeIndex++) {
            if (hasShieldOrc && types[typeIndex] == GrassEnemy.EliteType.LILY_ACOLYTE) continue;
            if (spawn.nextDouble() >= .03) continue;
            if (selected.length == 0) continue;
            int start = spawn.nextInt(selected.length);
            if (types[typeIndex] == GrassEnemy.EliteType.TWIN_HEART) {
                int first = -1, second = -1;
                for (int offset = 0; offset < selected.length; offset++) {
                    int index = (start + offset) % selected.length;
                    if (selected[index] == null && canBeElite(kinds.get(index))) {
                        if (first < 0) first = index;
                        else { second = index; break; }
                    }
                }
                if (first >= 0 && second >= 0) {
                    selected[first] = GrassEnemy.EliteType.TWIN_HEART;
                    selected[second] = GrassEnemy.EliteType.TWIN_HEART;
                }
                continue;
            }
            for (int offset = 0; offset < selected.length; offset++) {
                int index = (start + offset) % selected.length;
                if (selected[index] == null && canBeElite(kinds.get(index))) {
                    selected[index] = types[typeIndex];
                    break;
                }
            }
        }
        for (int i = 0; i < selected.length; i++) if (selected[i] == null) selected[i] = GrassEnemy.EliteType.NONE;
        return selected;
    }

    private static void placeEliteType(GrassEnemy.EliteType[] selected, List<EnemyKind> kinds,
                                       GrassEnemy.EliteType type, Random random) {
        int start = random.nextInt(selected.length);
        for (int offset = 0; offset < selected.length; offset++) {
            int index = (start + offset) % selected.length;
            if (selected[index] == null && canBeElite(kinds.get(index))) {
                selected[index] = type;
                return;
            }
        }
    }
    private static int depth(Point2D p) { return 20000+(int)Math.round(p.getY()); }

    static void refreshSupportBuffs(List<GrassEnemy> enemies) {
        List<GrassEnemy> supports=enemies.stream().filter(GrassEnemy::isSupportElite).toList();
        for(GrassEnemy enemy:enemies) {
            boolean buffed=!enemy.isSupportElite() && !enemy.isScavenger() && !enemy.isTwinDowned()
                    && !enemy.isMoleUnderground() && supports.stream()
                    .anyMatch(support->support.feet.distance(enemy.feet)<=SUPPORT_AURA_RANGE);
            enemy.setSupportBuffed(buffed);
        }
        for(GrassEnemy support:supports) {
            boolean hasAlly=enemies.stream().anyMatch(enemy->!enemy.isSupportElite() && !enemy.isScavenger()
                    && !enemy.isTwinDowned() && !enemy.isMoleUnderground()
                    && support.feet.distance(enemy.feet)<=SUPPORT_AURA_RANGE);
            support.setSupportingAllies(hasAlly);
        }
    }

    private static Point2D supportAllyCenter(List<GrassEnemy> enemies) {
        double x=0,y=0;
        int count=0;
        for(GrassEnemy enemy:enemies) if(!enemy.isSupportElite() && !enemy.isScavenger()
                && !enemy.isTwinDowned() && !enemy.isMoleUnderground()) {
            x+=enemy.feet.getX();
            y+=enemy.feet.getY();
            count++;
        }
        return count==0 ? null : new Point2D(x/count,y/count);
    }

    private static Point2D nearestSupportAlly(GrassEnemy mob, List<GrassEnemy> enemies) {
        if (!mob.isShieldOrc() || !mob.shieldIntact()) return null;
        Point2D best = null;
        double bestDist = Double.POSITIVE_INFINITY;
        for (GrassEnemy other : enemies) {
            if (!other.isSupportElite() || other.hp <= 0) continue;
            double d = mob.feet.distance(other.feet);
            if (d < bestDist) {
                bestDist = d;
                best = other.feet;
            }
        }
        return best;
    }

    private static void updateEmergence(Actor actor) {
        Group body = (Group)actor.sprite.getParent();
        if (actor.mob.arrival <= 0) {
            actor.sprite.setTranslateY(0);
            body.setTranslateY(0);
            return;
        }
        double remaining = actor.mob.arrival / EMERGENCE_SECONDS;
        double offset = Math.rint(actor.sprite.getFitHeight() * .78 * remaining * remaining);
        body.setTranslateY(offset);
    }

    private void updateSummonMarks(Room room) {
        var strip = PixelFxLayer.strip(SUMMON_FX);
        if (marks.isEmpty()) {
            world.sound(GameSound.WARNING);
            for (var site : room.sites) {
                var circle = PixelFxLayer.sprite(SUMMON_FX);
                // The fixed 2x camera puts each source pixel on one screen pixel.
                circle.setFitWidth(circle.getViewport().getWidth() * .5);
                circle.setFitHeight(circle.getViewport().getHeight() * .5);
                circle.setX(-strip.originX() * .5);
                circle.setY(-strip.originY() * .5);
                marks.add(world.place(circle,site,depth(site)-1));
            }
        }
        double progress = (room.intermission - WARNING_START) / (NEXT_WAVE_AT - WARNING_START);
        int index = Math.clamp((int)(progress * strip.frames().length), 0, strip.frames().length-1);
        for (var mark : marks) {
            var circle = (ImageView)mark.getViewComponent().getChildren().getFirst();
            circle.setViewport(strip.frames()[index]);
        }
    }

    private void clearSummonMarks() {
        marks.forEach(world::remove);
        marks.clear();
    }

    private static String source(GrassEnemy enemy) {
        return enemy.elite ? enemy.eliteType.name() : enemy.kind.name();
    }

    static boolean breaksWoodenShield(VolleyBudget volley) {
        if (volley == null) return false;
        var spec = volley.spec;
        return volley.scoped
                || spec.penetrations() > 0
                || spec.trajectory() == WeaponMod.FIRE_BURST
                || spec.uses(SwitchCombo.Skill.RIPOSTE);
    }

    private void shatterOrcShield(GrassEnemy mob) {
        if (!mob.breakShield()) return;
        world.sound(GameSound.SHIELD_BREAK);
        world.sound(GameSound.CRATE_BREAK);
        Point2D front = mob.feet.add(mob.facing.multiply(10)).add(0, -12);
        shots.effects.play("impacts/wood-crate-break", front.getX(), front.getY(), 52, .45);
    }

    private void blockOrcShield(GrassEnemy mob) {
        mob.onShieldBlock();
        world.sound(GameSound.SHIELD_BLOCK);
        Point2D front = mob.feet.add(mob.facing.multiply(12)).add(0, -12);
        shots.effects.play("impacts/bullet-impact", front.getX(), front.getY(), 28, .22);
    }

    private void wake(Actor a,Room r,Point2D p) {
        world.encountered(a.mob);
        a.mob.wake(p,r.spawn.nextDouble()*.24);
        trackActor(a, r);
    }

    private void trackActor(Actor a, Room r) {
        shots.trackVolleyHit(a.mob,a.mob::hurtbox,()->a.mob.hp>=a.mob.maxHp(),
                (direction, volley) -> {
                    if (a.mob.consumeMirrorShield()) {
                        a.mirrorRing.setVisible(false);
                        var at = a.mob.feet.add(0, -10);
                        world.sound(GameSound.REFLECT);
                        shots.effects.play("impacts/parry", at.getX(), at.getY(), 42, .28);
                        placeSeed(new SeedBolt(at, direction.multiply(-1), 0, 1, false, 340), a.mob);
                        return true;
                    }
                    if (a.mob.blocksFrontHit(direction)) {
                        if (breaksWoodenShield(volley)) {
                            shatterOrcShield(a.mob);
                            return false;
                        }
                        blockOrcShield(a.mob);
                        return true;
                    }
                    return false;
                }, () -> shatterOrcShield(a.mob), (damage,direction,critical,volley)->{
            if (a.mob.isTwinDowned() || a.mob.isMoleUnderground()) return 0;
            boolean backstab = a.mob.isBackstabHit(direction);
            double effectiveDamage = backstab ? damage * 2 : damage;
            if (backstab && volley != null && volley.spec.impact() == WeaponMod.BACKSTAB) {
                effectiveDamage += volley.spec.baseDamage() * .15;
            }
            effectiveDamage *= a.mob.vulnerabilityMultiplier();
            double lost=Math.min(a.mob.hp,effectiveDamage);
            a.mob.pushFromHit(direction,critical || backstab);
            if (effectiveDamage > 0) world.sound(a.mob.isScavenger() ? GameSound.BOSS_PULSE
                    : (a.mob.kind.ranged() && !a.mob.isTwinElite() ? GameSound.PLANT_HURT : GameSound.ORC_HURT));
            a.mob.hp=Math.max(0,a.mob.hp-effectiveDamage);
            if (lost > 0) {
                a.mob.hitFlash=GrassEnemy.HIT_FLASH_SECONDS;
                a.mob.triggerScavengerHurt();
                art.hitFlash(a.sprite,world.flashStrength());
                if (a.mob.hp > 0) a.mob.triggerHurtVisual();
                if (backstab) {
                    shots.effects.play("impacts/crit-hit", a.mob.feet.getX(), a.mob.feet.getY() - 12, 34, .24);
                }
            }
            a.health.setVisible(true);
            a.health.setWidth(16.0*a.mob.hp/a.mob.maxHp());
            if (a.mob.hp > 0 && a.mob.igniteBombFuseIfLow()) {
                world.sound(GameSound.WARNING);
                shots.effects.play("impacts/hit-spark", a.mob.feet.getX(), a.mob.feet.getY() - 28, 42, .35);
                updateBombFuseVisual(a);
            }
            boolean roomCleared=false;
            boolean twinEnteredDowned = false;
            if (a.mob.hp == 0) {
                if (a.mob.isTwinElite() && a.mob.hasLivingTwinPartner()) {
                    // Partner is still standing: drop into 4-second crystal stasis instead of dying!
                    a.mob.enterTwinDowned();
                    shots.untrack(a.mob);
                    a.health.setVisible(false);
                    a.cue.setVisible(false);
                    a.buffMarker.setVisible(false);
                    if (a.reviveGauge != null) a.reviveGauge.update(a.mob);
                    art.draw(a.sprite, a.mob);
                    world.sound(GameSound.TWIN_DOWNED);
                    shots.effects.play("impacts/parry", a.mob.feet.getX(), a.mob.feet.getY() - 14, 48, .34);
                    twinEnteredDowned = true;
                } else {
                    boolean trapKill = shots.damageSource(a.mob) == ShotField.DamageSource.TRAP;
                    boolean burning = shots.burning(a.mob);
                    Actor downedPartner = a.mob.isTwinElite() ? findActor(r, a.mob.twinPartner()) : null;
                    if (killActor(r, a, trapKill, burning)) {
                        if (downedPartner != null && downedPartner.mob.isTwinDowned()) {
                            killActor(r, downedPartner, trapKill, false);
                        }
                        roomCleared = r.wave == r.total && r.actors.isEmpty();
                    }
                }
            }
            if (lost > 0) {
                boolean majorImpact = twinEnteredDowned
                        || (a.mob.hp == 0 && (a.mob.elite || a.mob.isScavengerStuffed() || roomCleared));
                world.enemyHit(volley,critical || backstab,majorImpact);
            }
            return lost;
        });
        shots.healthFraction(a.mob, () -> a.mob.hp / a.mob.maxHp());
    }

    private Actor findActor(Room r, GrassEnemy mob) {
        if (mob == null) return null;
        for (Actor actor : r.actors) if (actor.mob == mob) return actor;
        return null;
    }

    private boolean killActor(Room r, Actor a, boolean trapKill, boolean burning) {
        if (!a.mob.claimDefeatSettlement()) return false;
        boolean explode = a.mob.isBombElite() && a.mob.isFuseLit();
        if (!explode) world.sound(a.mob.isTwinElite() ? GameSound.TWIN_SHATTER
                : a.mob.isScavenger()
                ? (a.mob.isScavengerStuffed() ? GameSound.SLOT_JACKPOT : GameSound.CHEST)
                : (a.mob.kind.ranged() ? GameSound.PLANT_DEATH : GameSound.ORC_DEATH));
        shots.untrack(a.mob);
        r.actors.remove(a);
        if (a.mob.isTwinElite()) pruneDeadTethers(r);
        if (a.bombFuse != null) world.remove(a.bombFuse.floorEntity);
        world.enemyDefeated(a.mob.feet, burning, trapKill);
        ((Group) a.sprite.getParent()).getChildren().setAll(a.sprite);
        a.mob.arrival = 0;
        updateEmergence(a);
        remnants.add(new Remnant(a));
        if (a.mob.isTwinElite()) {
            shots.effects.play("impacts/crit-hit", a.mob.feet.getX(), a.mob.feet.getY() - 14, 52, .36);
        }
        if (!a.mob.isSupportElite() && !a.mob.isTwinElite() && !a.mob.vortexElite && a.mob.kind.leavesPoisonTrap()) {
            spores.add(new SporePool(r, new AcidPool(a.mob.feet, world)));
        }
        if (a.mob.isScavenger()) {
            int totalCoins = a.mob.scavengerRewardCoins() + (trapKill ? 2 : 0);
            int totalEnergy = a.mob.scavengerRewardEnergy();
            shots.effects.play("pickups/collect-burst", a.mob.feet.getX(), a.mob.feet.getY() - 8, 56, .65);
            if (trapKill) shots.trapKillReward(a.mob.feet);
            dropScavengerPinata(r, a.mob.feet, totalCoins, totalEnergy);
        } else {
            int gold = coins(a.mob.elite, r.loot.nextDouble(), trapKill), en = energy(r.loot.nextDouble());
            if (a.mob.affix == GrassEnemy.Affix.EXPLOSIVE) warnBlast(a.mob.feet);
            if (a.mob.affix == GrassEnemy.Affix.FRENZIED) {
                gold += 4;
                en += 12;
                shots.effects.play("pickups/collect-burst", a.mob.feet.getX(), a.mob.feet.getY(), 48, .65);
            }
            if (trapKill) shots.trapKillReward(a.mob.feet);
            if (gold > 0 || en > 0) drop(a.mob.feet, gold, en);
        }
        if (explode && a.mob.claimBombDetonation()) detonateBombOrc(r, a.mob, lastPlayer);
        return true;
    }

    private void detonateBombOrc(Room r, GrassEnemy mob, Point2D player) {
        Point2D at = mob.feet;
        double radius = GrassEnemy.BOMB_ORC_BLAST_RADIUS;
        world.sound(GameSound.EXPLOSION);
        world.slamImpact();
        shots.effects.play("fire/crate-burst", at.getX(), at.getY(), radius * 2.2, .95);
        shots.effects.play("fire/fire-ring", at.getX(), at.getY(), radius * 2.1, .65);
        shots.effects.play("impacts/heavy-landing", at.getX(), at.getY(), radius * 1.8, .55);
        damageNearby(r.grid.room.id(), at, radius, GrassEnemy.BOMB_ORC_BLAST_ENEMY_DAMAGE);
        if (player != null && at.distance(player) <= radius && r.grid.sight(at, player)) {
            world.hurt(GrassEnemy.BOMB_ORC_BLAST_PLAYER_DAMAGE, "BOMB_ORC");
        }
        if (shots.triggerBlastProps(at, radius)) {
            refreshRoomWalls(r.grid.room.id(), solids);
        }
    }

    private void updateBombFuseVisual(Actor a) {
        if (a.bombFuse == null) return;
        GrassEnemy mob = a.mob;
        boolean lit = mob.isFuseLit();
        a.bombFuse.floor.setVisible(lit);
        a.bombFuse.label.setVisible(lit);
        if (!lit) return;
        a.bombFuse.floorEntity.setPosition(mob.feet);
        double progress = mob.fuseProgress();
        a.bombFuse.fill.setRadius(Math.max(1, GrassEnemy.BOMB_ORC_BLAST_RADIUS * progress));
        double pulse = .55 + .45 * Math.abs(Math.sin(mob.time * (8 + 18 * progress)));
        a.bombFuse.ring.setOpacity(pulse);
        a.bombFuse.ring.setStroke(mob.fuseRemaining() <= 1.0 && pulse > .80
                ? Color.web("#FFE47A") : Color.web("#FF5A36"));
        int secs = Math.max(1, (int) Math.ceil(mob.fuseRemaining()));
        a.bombFuse.label.setText(Integer.toString(secs));
        a.bombFuse.label.setFill(secs == 1 ? Color.web("#FF5A36") : Color.web("#FFE47A"));
        a.cue.setVisible(true);
        a.cue.setFill(Color.web("#FF5A36"));
        a.cue.setWidth(Math.max(2, 16 * (1.0 - progress)));
    }
    private static final int COIN_CROP_X = 16, COIN_CROP_Y = 19, COIN_CROP_SIZE = 24;
    private static final double COIN_DRAW_SIZE = 18;
    private static Rectangle2D[] coinSpinFrames;

    private static Rectangle2D[] coinSpinFrames() {
        if (coinSpinFrames != null) return coinSpinFrames;
        var strip = PixelFxLayer.strip("pickups/coin-spin");
        var frames = new Rectangle2D[strip.frames().length];
        for (int i = 0; i < frames.length; i++) {
            var f = strip.frames()[i];
            frames[i] = new Rectangle2D(f.getMinX() + COIN_CROP_X, f.getMinY() + COIN_CROP_Y,
                    COIN_CROP_SIZE, COIN_CROP_SIZE);
        }
        return coinSpinFrames = frames;
    }

    record Pickup(double x, double y, int coins, int energy) {}

    List<Pickup> pickups() {
        return drops.stream().map(d -> new Pickup(d.at.getX(), d.at.getY(), d.coins, d.energy)).toList();
    }

    void restorePickups(List<Pickup> pickups) {
        for (var item : pickups) drop(new Point2D(item.x, item.y), item.coins, item.energy, false);
    }

    private void drop(Point2D p,int gold,int energy) { drop(p, gold, energy, true); }

    private void drop(Point2D p,int gold,int energy,boolean animate) {
        Group g=new Group();
        boolean combined=gold>0 && energy>0;
        ImageView coinView = null;
        if(gold>0) {
            if (animate) shots.coinDrop(p);
            coinView = coinDropIcon(combined ? -17 : -9);
            g.getChildren().add(coinView);
        }
        if(energy>0) g.getChildren().add(pickupIcon("/art/mod-icons/Icon8_1.png",combined?1:-8));
        drops.add(new Drop(p,world.place(g,p,depth(p)),coinView,gold,energy));
    }
    private static ImageView coinDropIcon(double x) {
        var strip = PixelFxLayer.strip("pickups/coin-spin");
        var icon = new ImageView(strip.image());
        icon.setViewport(coinSpinFrames()[1]);
        icon.setFitWidth(COIN_DRAW_SIZE);
        icon.setFitHeight(COIN_DRAW_SIZE);
        icon.setSmooth(false);
        icon.setX(x);
        icon.setY(-17);
        return icon;
    }
    private static ImageView pickupIcon(String path,double x) {
        var icon=new ImageView(new Image(GrassBattle.class.getResource(path).toExternalForm()));
        icon.setFitWidth(16);icon.setFitHeight(16);icon.setSmooth(false);
        icon.setX(x);icon.setY(-16);
        return icon;
    }
    void refreshRoomWalls(int id, List<SolidBounds> solids) {
        Room room = rooms.get(id);
        if (room == null) return;
        var dust = room.grid.flourClouds;
        room.grid = new ArenaGrid(room.grid.room, solids);
        room.grid.flourClouds.addAll(dust);
    }
    void flourScreen(int roomId,Point2D center,boolean active) {
        var clouds = rooms.get(roomId).grid.flourClouds;
        if (active) clouds.add(center); else clouds.remove(center);
    }
    void dropEnergy(Point2D point) { drop(point, 0, 12); }
    void dropLoot(Point2D point, int coins, int energy) { if (coins > 0 || energy > 0) drop(point, coins, energy); }

    private void dropScavengerPinata(Room r, Point2D origin, int totalCoins, int totalEnergy) {
        // Burst loot outward in 3-5 clean piles around the pop site so it feels like smashing a pinata.
        int coinPiles = totalCoins <= 0 ? 0 : totalCoins >= 6 ? 3 : 2;
        int energyPiles = totalEnergy <= 0 ? 0 : totalEnergy >= 12 ? 2 : 1;
        int totalPiles = Math.max(1, coinPiles + energyPiles);
        int coinsLeft = totalCoins, energyLeft = totalEnergy;
        int pileIndex = 0;
        for (int i = 0; i < coinPiles; i++) {
            int share = i == coinPiles - 1 ? coinsLeft : Math.max(1, coinsLeft / (coinPiles - i));
            coinsLeft -= share;
            drop(scatterPoint(r, origin, pileIndex++, totalPiles), share, 0);
        }
        for (int i = 0; i < energyPiles; i++) {
            int share = i == energyPiles - 1 ? energyLeft : Math.max(1, energyLeft / (energyPiles - i));
            energyLeft -= share;
            drop(scatterPoint(r, origin, pileIndex++, totalPiles), 0, share);
        }
    }

    private Point2D scatterPoint(Room r, Point2D origin, int index, int total) {
        double angle = (Math.PI * 2 * index / Math.max(1, total)) + .35;
        Point2D dir = new Point2D(Math.cos(angle), Math.sin(angle));
        for (double dist : new double[]{20, 13, 7}) {
            Point2D candidate = origin.add(dir.multiply(dist));
            if (r.grid.walkable(candidate) && r.grid.sight(origin, candidate)) return candidate;
        }
        return origin;
    }

    private Drop nearestScavengerDrop(Room r, Point2D from) {
        Drop best = null;
        double bestDist = Double.POSITIVE_INFINITY;
        for (Drop d : drops) {
            if (d.attracted || (d.coins <= 0 && d.energy <= 0)) continue;
            if (!r.grid.walkable(d.at)) continue;
            double dist = d.at.distance(from);
            if (dist < bestDist) {
                bestDist = dist;
                best = d;
            }
        }
        return best;
    }

    boolean startEventTrial(int id,Point2D player) {
        Room room=rooms.get(id);
        if (active != null || room == null || !room.trialRoom || room.cleared) return false;
        lastPlayer = player;
        room.sites=room.grid.spawnPoints(room.spawn,player,room.groupSize());
        room.trialLeft = EventRoom.TRIAL_SECONDS;
        active=room;
        doors.close(room.grid.room);
        spawnWave(room,player);
        return true;
    }

    TrialProgress eventTrialProgress() {
        if (active == null || !active.trialRoom || active.trialLeft <= 0) return null;
        int total = active.groupSize();
        return new TrialProgress(total - active.actors.size(), total, active.trialLeft);
    }

    boolean fightingIn(int roomId) { return active!=null && active.grid.room.id()==roomId; }

    void bladeStrike(Point2D center,double distance,Map<GrassEnemy,Double> damageReadyAt,double time) {
        for (Actor actor : List.copyOf(active.actors)) {
            var mob = actor.mob;
            if (mob.isTwinDowned() || mob.isMoleUnderground() || mob.hp <= 0) continue;
            Point2D delta = mob.feet.subtract(center);
            if (mob.arrival>0 || delta.magnitude()>MeadowStudyRoom.BLADE_RADIUS
                    || !active.grid.sight(center,mob.feet)) continue;
            if (delta.equals(Point2D.ZERO)) delta=mob.facing.multiply(-1);
            if (damageReadyAt.putIfAbsent(mob,time+.60)!=null) continue;
            shatterOrcShield(mob);
            mob.pushFromBlade(delta,distance);
            shots.damageOwner(mob,3,ShotField.DamageSource.TRAP);
        }
    }
    void explodeNearby(int roomId, Point2D center, double radius, double amount) {
        if (active == null || active.grid.room.id()!=roomId) return;
        for (Actor actor : List.copyOf(active.actors)) {
            if (actor.mob.isTwinDowned() || actor.mob.isMoleUnderground() || actor.mob.hp <= 0) continue;
            if (actor.mob.feet.distance(center) <= radius && active.grid.sight(center, actor.mob.feet)) {
                shatterOrcShield(actor.mob);
                shots.damageOwner(actor.mob,amount,ShotField.DamageSource.TRAP);
            }
        }
    }
    void damageNearby(int roomId, Point2D center, double radius, double amount) {
        damageNearby(roomId,center,radius,amount,null);
    }

    void damageNearby(int roomId, Point2D center, double radius, double amount,java.util.Set<GrassEnemy> alreadyHit) {
        if (active == null || active.grid.room.id()!=roomId) return;
        for (Actor actor : List.copyOf(active.actors)) {
            if (actor.mob.isTwinDowned() || actor.mob.isMoleUnderground() || actor.mob.hp <= 0) continue;
            if (actor.mob.feet.distance(center) <= radius && active.grid.sight(center, actor.mob.feet)
                    && (alreadyHit==null || alreadyHit.add(actor.mob)))
                shots.damageOwner(actor.mob,amount,ShotField.DamageSource.TRAP);
        }
    }
    void deflectEnemySeeds(int roomId,Point2D center,Point2D player) {
        if(active==null || active.grid.room.id()!=roomId) return;
        for(var missile:missiles) {
            SeedBolt bolt=missile.bolt;
            if(bolt.reflected || bolt.position.distance(center)>MeadowStudyRoom.BLADE_RADIUS+5) continue;
            Point2D away=bolt.position.subtract(player);
            if(away.magnitude()<1e-6) away=bolt.position.subtract(center);
            if(away.magnitude()<1e-6) away=new Point2D(1,0);
            bolt.reflect(away);
            shots.effects.play("impacts/parry",bolt.position.getX(),bolt.position.getY(),28,.26);
            missile.sprite.setImage(returnedSeed);
        }
        for (var missile : crescentMissiles) {
            CrescentBlade blade = missile.blade;
            if (blade.reflected || blade.position.distance(center) > MeadowStudyRoom.BLADE_RADIUS + 5) continue;
            Point2D away = blade.position.subtract(player);
            if (away.magnitude() < 1e-6) away = blade.position.subtract(center);
            if (away.magnitude() < 1e-6) away = new Point2D(1, 0);
            blade.reflect(away);
            shots.effects.play("impacts/parry", blade.position.getX(), blade.position.getY(), 30, .26);
        }
        for (int i = cannonMissiles.size() - 1; i >= 0; i--) {
            var missile = cannonMissiles.get(i);
            CannonOrb orb = missile.orb;
            if (!orb.hostileToPlayer() || orb.waitingAtFlower()
                    || orb.position.distance(center) > MeadowStudyRoom.BLADE_RADIUS + 5) continue;
            if (!orb.canReflect(false)) {
                shots.effects.play("impacts/parry", orb.position.getX(), orb.position.getY(), 34, .28);
                world.remove(missile.entity);
                cannonMissiles.remove(i);
                continue;
            }
            Point2D away = orb.position.subtract(player);
            if (away.magnitude() < 1e-6) away = orb.position.subtract(center);
            if (away.magnitude() < 1e-6) away = new Point2D(1, 0);
            Point2D ownerCenter = missile.owner != null && missile.owner.hp > 0
                    ? missile.owner.feet.add(0, -14) : null;
            orb.parry(false, away, ownerCenter);
            art.setCannonOrbStage(missile.sprite, orb.stage);
            shots.effects.play("impacts/parry", orb.position.getX(), orb.position.getY(), 34, .28);
        }
    }
    boolean locked() { return active!=null; }
    List<Point2D> enemyFeet() {
        return rooms.values().stream().flatMap(room -> room.actors.stream())
                .map(actor -> actor.mob.feet).toList();
    }

    private static final int BLAST_RADIUS = 64;
    private static final class Blast {
        final Point2D center;
        final Circle ring = new Circle(BLAST_RADIUS, Color.web("#FF57222E"));
        final Entity entity;
        double elapsed;

        Blast(Point2D center, World world) {
            this.center = center;
            ring.setStroke(Color.web(GrassEnemy.Affix.EXPLOSIVE.color));
            ring.setStrokeWidth(2);
            ring.setMouseTransparent(true);
            entity = world.place(ring, center, 39000);
        }
    }
    private final List<Blast> blasts = new ArrayList<>();

    private void warnBlast(Point2D center) {
        world.sound(GameSound.WARNING);
        blasts.add(new Blast(center, world));
    }

    private void updateBlasts(Room room, double dt, Point2D player) {
        // A blast can kill another explosive elite. Start its own clock next tick.
        for (int i = blasts.size()-1; i >= 0; i--) {
            var blast = blasts.get(i);
            blast.elapsed += dt;
            blast.ring.setOpacity(.75 + .25 * Math.cos(24 * blast.elapsed));
            if (blast.elapsed + 1e-9 < 1) continue;
            blasts.remove(i);
            world.remove(blast.entity);
            var at = blast.center;
            world.sound(GameSound.EXPLOSION);
            shots.effects.play("fire/crate-burst", at.getX(), at.getY(), BLAST_RADIUS*2, .9);
            explodeNearby(room.grid.room.id(), at, BLAST_RADIUS, 10);
            if (at.distance(player) <= BLAST_RADIUS && room.grid.sight(at, player))
                world.explosiveHit();
        }
    }

    private void clearBlasts() {
        for (var blast : blasts) world.remove(blast.entity);
        blasts.clear();
    }

    private void clearVortices() {
        for (var vortex : vortices) world.remove(vortex.entity);
        vortices.clear();
    }

    int activeVortexCount() { return vortices.size(); }

    private void clearBombs() {
        for (var m : bombMissiles) {
            world.remove(m.bombEntity);
            world.remove(m.shadowEntity);
            world.remove(m.warningEntity);
        }
        bombMissiles.clear();
    }

    void dispose() {
        clearBlasts();
        clearBombs();
        clearVortices();
        for (Room room : rooms.values()) {
            clearTethers(room);
            for (Actor actor : room.actors) {
                if (actor.bombFuse != null) world.remove(actor.bombFuse.floorEntity);
            }
        }
    }

    void completeRoom(Point2D player) {
        clearBlasts();
        clearVortices();
        Room room = active;
        if (room == null) return;
        clearTethers(room);
        for (Actor actor : room.actors) {
            shots.untrack(actor.mob);
            world.remove(actor.entity);
            if (actor.bombFuse != null) world.remove(actor.bombFuse.floorEntity);
        }
        room.actors.clear();
        spores.forEach(spore -> world.remove(spore.pool.entity));
        spores.clear();
        if (room.trialRoom) room.trialLeft = 0;
        clearSummonMarks();
        clearWaveShots();
        finishRoom(room, player);
    }

    void clearSeeds() {
        missiles.forEach(m -> world.remove(m.entity));
        missiles.clear();
        cannonMissiles.forEach(m -> world.remove(m.entity));
        cannonMissiles.clear();
    }

    void clearHostileShots() {
        missiles.removeIf(m -> {
            if (m.bolt.reflected) return false;
            world.remove(m.entity);
            return true;
        });
        axeMissiles.removeIf(m -> {
            if (m.flight.reflected) return false;
            world.remove(m.entity);
            return true;
        });
        crescentMissiles.removeIf(m -> {
            if (m.blade.reflected) return false;
            world.remove(m.entity);
            return true;
        });
        cannonMissiles.removeIf(m -> {
            if (m.orb.friendlyToPlayer()) return false;
            world.remove(m.entity);
            return true;
        });
        clearBombs();
    }

    private void clearWaveHazards() {
        clearSeeds();
        axeMissiles.forEach(m -> world.remove(m.entity));
        axeMissiles.clear();
        crescentMissiles.forEach(m -> world.remove(m.entity));
        crescentMissiles.clear();
        clearBombs();
        thunderStrikes.clear();
        clearVortices();
    }

    private void clearWaveShots() {
        clearWaveHazards();
        shots.clearPellets();
    }

    private void finishRoom(Room room, Point2D player) {
        // Callbacks refresh the HUD, but reward placement still needs the door footprints.
        room.cleared = true;
        active = null;
        var node = room.grid.room;
        if (room.trialRoom) {
            world.trialFinished(node.id(), room.trialLeft > 0);
        } else {
            Point2D center = new Point2D(node.centerX()*16, node.centerY()*16);
            Point2D chest = room.grid.cells.stream().map(room.grid::point).filter(q -> q.distance(player)>36)
                    .min(Comparator.comparingDouble(q -> q.distance(center))).orElse(center);
            world.cleared(node.id(), chest);
        }
        doors.open();
    }

    void markRestoredCleared(Set<Integer> clearedIds) {
        for (int id : clearedIds) {
            Room room = rooms.get(id);
            if (room == null || room.cleared) continue;
            clearTethers(room);
            for (Actor actor : room.actors) {
                shots.untrack(actor.mob);
                world.remove(actor.entity);
                if (actor.bombFuse != null) world.remove(actor.bombFuse.floorEntity);
            }
            room.actors.clear();
            room.cleared = true;
        }
    }

    void enter(int id, Point2D p) {
        Room r=rooms.get(id);
        if(active!=null || r==null || r.cleared) return;
        if (r.trialRoom) return;
        lastPlayer = p;
        active=r;
        doors.close(r.grid.room);
        for(var actor:r.actors) wake(actor,r,p);
    }
    void update(double dt,Point2D p,int currentRoomId) {
        lastPlayer = p;
        drops.removeIf(d->{
            var step=PickupMagnet.advance(d.at,p,dt,d.attracted);
            d.at=step.position();d.attracted=step.attracted();
            d.entity.setPosition(d.at);d.entity.setZIndex(depth(d.at));
            if(!step.collected()) {
                if(d.coinView!=null && dt>0) {
                    var strip=PixelFxLayer.strip("pickups/coin-spin");
                    var frames=coinSpinFrames();
                    d.spinAge+=dt;
                    d.coinView.setViewport(frames[Math.floorMod(1+(int)(d.spinAge*strip.fps()),frames.length)]);
                }
                return false;
            }
            if(d.coins>0) shots.effects.play("pickups/coin-spin",d.at.getX(),d.at.getY()-8,32,1.65);
            if(d.energy>0) shots.effects.play("pickups/collect-burst",d.at.getX(),d.at.getY()-8,40,.78);
            world.sound(d.coins > 0 ? GameSound.PICKUP : GameSound.PICKUP_ENERGY);
            world.reward(d.coins,d.energy);world.remove(d.entity);return true;
        });
        remnants.removeIf(remnant->{
            remnant.age+=dt;
            if(!art.death(remnant.sprite,remnant.mob,remnant.age)) return false;
            remnant.entity.setZIndex(3);
            return true;
        });
        spores.removeIf(spore -> {
            var pool = spore.pool;
            if (pool.advance(dt) && pool.reaches(p, spore.room.grid::sight))
                world.hazard(FloorHazard.Type.SPORE);
            if (!pool.expired()) return false;
            world.remove(pool.entity);
            return true;
        });
        Room playerRoom = rooms.get(currentRoomId);
        if (playerRoom != null && !playerRoom.spikeGroups.isEmpty()) updateSpikes(playerRoom,dt,p);
        Room r=active;
        if(r==null) return;
        updateBlasts(r, dt, p);
        if (r.trialRoom && r.trialLeft > 0 && !r.actors.isEmpty()) {
            r.trialLeft = Math.max(0, r.trialLeft - dt);
            if (r.trialLeft == 0) world.trialExpired();
        }
        if(r.intermission>=0) {
            r.intermission+=dt;
            if(r.intermission+1e-8>=NEXT_WAVE_AT) {
                clearSummonMarks();r.intermission=-1;spawnWave(r,p);
            } else if (r.intermission>=WARNING_START) {
                updateSummonMarks(r);
            }
            return;
        }
        if(r.actors.isEmpty()) {
            clearTethers(r);
            if (!blasts.isEmpty()) {
                clearWaveHazards();
                return;
            }
            clearWaveShots();
            if(r.wave==r.total) {
                finishRoom(r, p);
            } else {
                r.wave++;r.intermission=0;int count=r.groupSize();
                r.sites=r.grid.spawnPoints(r.spawn,p,count);
            }
            return;
        }
        thunderStrikes.removeIf(strike->{
            if(!strike.advance(dt)) return false;
            world.sound(GameSound.THUNDER_STRIKE);
            shots.bodyCues.anchored("lightning/lightning-strike",strike.target,96,.45,.88);
            if(strike.hits(p)) world.hurt(1, "THUNDER_WIZARD");
            return true;
        });
        updateVortices(r,dt,p);
        List<GrassEnemy> enemies=r.actors.stream().map(Actor::mob).toList();
        refreshSupportBuffs(enemies);
        Point2D allyCenter=supportAllyCenter(enemies);
        // Breaking a prop can remove actors immediately, even mid-turn.
        for(Actor a:List.copyOf(r.actors)) {
            GrassEnemy mob=a.mob;
            if (mob.isTwinDowned()) {
                if (!mob.hasLivingTwinPartner()) {
                    killActor(r, a, false, false);
                    continue;
                }
                if (mob.advanceTwinDowned(dt)) {
                    mob.reviveFromTwinDowned();
                    trackActor(a, r);
                    a.health.setVisible(true);
                    a.health.setWidth(16.0 * mob.hp / mob.maxHp());
                    world.sound(GameSound.TWIN_REVIVE);
                    shots.effects.playRing(mob.feet.getX(), mob.feet.getY() - 12, 34, .35);
                    shots.effects.play("pickups/collect-burst", mob.feet.getX(), mob.feet.getY() - 14, 48, .55);
                }
                art.draw(a.sprite, mob);
                if (a.reviveGauge != null) a.reviveGauge.update(mob);
                a.buffMarker.setVisible(false);
                a.cue.setVisible(false);
                a.entity.setPosition(mob.feet);
                a.entity.setZIndex(depth(mob.feet));
                continue;
            }
            if (mob.hp<=0) continue;
            Point2D push=Point2D.ZERO;
            List<SolidBounds> occupied=new ArrayList<>();
            for(Actor other:r.actors) if(other!=a && !other.mob.isTwinDowned() && !other.mob.isMoleUnderground()){
                Point2D delta=mob.feet.subtract(other.mob.feet);
                if(delta.magnitude()<19) push=push.add(delta.normalize().multiply(1-delta.magnitude()/19));
                occupied.add(other.mob.collisionbox());
            }
            if (mob.isScavenger()) {
                Drop targetDrop = nearestScavengerDrop(r, mob.feet);
                boolean aloneInWave = r.actors.stream()
                        .noneMatch(other -> other != a && other.mob.hp > 0 && !other.mob.isScavenger());
                boolean wasBurrowing = mob.action == GrassEnemy.Action.BURROW;
                boolean escaped = mob.updateScavenger(dt, r.grid, p,
                        targetDrop == null ? null : targetDrop.at, aloneInWave, push, occupied);
                if (!wasBurrowing && mob.action == GrassEnemy.Action.BURROW) {
                    world.sound(GameSound.WARNING);
                    shots.effects.play("impacts/wood-crate-break", mob.feet.getX(), mob.feet.getY() - 4, 24, .25);
                }
                if (escaped) {
                    world.sound(GameSound.FLOUR_PUFF);
                    shots.effects.play("impacts/wood-crate-break", mob.feet.getX(), mob.feet.getY() - 4, 30, .28);
                    shots.untrack(mob);
                    world.remove(a.entity);
                    r.actors.remove(a);
                    continue;
                }
                if (mob.canScavengerEat() && targetDrop != null && drops.contains(targetDrop)
                        && !targetDrop.attracted && targetDrop.at.distance(mob.feet) <= GrassEnemy.SCAVENGER_PICKUP_RANGE) {
                    drops.remove(targetDrop);
                    world.remove(targetDrop.entity);
                    mob.consumeLoot(targetDrop.coins, targetDrop.energy);
                    world.sound(GameSound.BOSS_PULSE);
                    shots.effects.play("pickups/collect-burst", targetDrop.at.getX(), targetDrop.at.getY() - 6, 26, .35);
                }
                art.draw(a.sprite, mob);
                a.buffMarker.setVisible(false);
                updateEmergence(a);
                boolean burrowing = mob.action == GrassEnemy.Action.BURROW;
                a.cue.setVisible(burrowing);
                if (burrowing) {
                    double rem = Math.max(0, 1.0 - mob.scavengerBurrowProgress());
                    a.cue.setWidth(Math.max(2, 16 * rem));
                }
                if (a.burrowRing != null) {
                    a.burrowRing.setVisible(burrowing);
                    if (burrowing) {
                        double pulse = .65 + .35 * Math.abs(Math.sin(mob.time * 18));
                        a.burrowRing.setOpacity(pulse);
                        double s = 1.05 - .30 * mob.scavengerBurrowProgress();
                        a.burrowRing.setScaleX(s);
                        a.burrowRing.setScaleY(s * .55);
                    }
                }
                a.entity.setPosition(mob.feet);
                a.entity.setZIndex(depth(mob.feet));
                continue;
            }
            if (mob.isBombElite() && mob.isFuseLit()) {
                boolean explode = mob.updateBombFuse(dt, r.grid, p, push, occupied);
                if (explode) {
                    mob.hp = 0;
                    killActor(r, a, false, shots.burning(mob));
                    continue;
                }
                if (mob.consumeFuseSecondTick()) {
                    world.sound(GameSound.WARNING);
                }
                art.draw(a.sprite, mob);
                if (a.mirrorRing != null && a.mirrorRing.isVisible())
                    a.mirrorRing.setOpacity(.75 + .25 * Math.sin(mob.time * 8));
                a.buffMarker.setVisible(mob.isSupportBuffed());
                a.buffMarker.setOpacity(.65 + .35 * (.5 + .5 * Math.sin(mob.time * 8)));
                updateEmergence(a);
                updateBombFuseVisual(a);
                a.entity.setPosition(mob.feet);
                a.entity.setZIndex(depth(mob.feet));
                continue;
            }
            if (mob.isBoar() && mob.action == GrassEnemy.Action.CHARGE) {
                smashBoarChargeProps(r, mob, dt);
            }
            Point2D escortTarget = nearestSupportAlly(mob, enemies);
            boolean wasMoleDive = mob.action == GrassEnemy.Action.MOLE_DIVE;
            boolean wasMoleUnderground = mob.isMoleUnderground();
            boolean wasMoleWarn = mob.isMoleWarning();
            boolean strike=mob.isSupportElite()
                    ? mob.updateSupport(dt,r.grid,allyCenter,push,occupied)
                    : mob.update(dt,r.grid,p,push,occupied,escortTarget);
            if (mob.isMoleGoblin()) {
                boolean nowDive = mob.action == GrassEnemy.Action.MOLE_DIVE;
                boolean nowUnderground = mob.isMoleUnderground();
                boolean nowWarn = mob.isMoleWarning();
                if (!wasMoleDive && nowDive) {
                    world.sound(GameSound.MOLE_DIG);
                    shots.effects.play("impacts/wood-crate-break", mob.feet.getX(), mob.feet.getY() - 2, 24, .24);
                }
                if (!wasMoleUnderground && nowUnderground) {
                    shots.untrack(mob);
                    a.health.setVisible(false);
                    a.buffMarker.setVisible(false);
                    a.cue.setVisible(false);
                }
                if (!wasMoleWarn && nowWarn) {
                    world.sound(GameSound.MOLE_DIG);
                    shots.effects.play("impacts/wood-crate-break", mob.feet.getX(), mob.feet.getY() - 2, 28, .22);
                }
                if (wasMoleUnderground && !nowUnderground) {
                    trackActor(a, r);
                    a.health.setVisible(mob.hp < mob.maxHp());
                    a.health.setWidth(16.0 * mob.hp / mob.maxHp());
                    world.sound(GameSound.MOLE_POP);
                    shots.effects.play("impacts/wood-crate-break", mob.feet.getX(), mob.feet.getY() - 4, 36, .30);
                }
            }
            if (mob.isThornCannon() && mob.consumeCannonGlint()) {
                world.sound(GameSound.CANNON_GLINT);
            }
            if (mob.isBoar() && mob.action == GrassEnemy.Action.CHARGE) {
                shots.triggerPlateAt(mob.collisionbox());
                ramBoarAllies(r, mob);
            }
            boolean boarEvent=mob.isBoar() && (mob.chargeHitPlayer() || mob.chargeHitWall());
            if (mob.isBoar() && mob.chargeHitPlayer()) {
                var shieldContact=new ReflectShield.ContactResult(ReflectShield.Interception.MISS,0,0);
                if (world.reflector().raised() && world.reflector().direction.dotProduct(mob.facing)<-.35)
                    shieldContact=world.reflector().intercept(0,true);
                var shieldResult=shieldContact.type();
                mob.resolveChargePlayer(shieldResult);
                if (shieldResult==ReflectShield.Interception.PARRIED || shieldResult==ReflectShield.Interception.PERFECT) {
                    world.reflected(p,shieldContact.from(mob));
                    shots.effects.play("impacts/parry",p.getX(),p.getY()-10,32,.28);
                } else if (shieldResult==ReflectShield.Interception.ABSORBED) {
                    world.absorbed(p);
                    shots.effects.play("impacts/parry",p.getX(),p.getY()-10,32,.28);
                } else {
                    world.hurt(1, source(mob));
                    world.knockback(mob.facing,26);
                    shots.effects.play("impacts/hit-spark",p.getX(),p.getY()-10,30,.22);
                }
                mob.clearChargeEvents();
            } else if (mob.isBoar() && mob.chargeHitWall()) {
                world.sound(GameSound.ORC_HURT);
                world.slamImpact();
                shots.effects.play("impacts/wood-crate-break",mob.feet.getX(),mob.feet.getY()-8,40,.35);
                mob.clearChargeEvents();
            }
            if(mob.vineElite) {
                updateVineAttack(a,p,r.grid,strike);
            } else if(strike && mob.vortexElite) {
                launchVortex(r,mob,p);
            } else if(strike && mob.thunderElite) {
                thunderStrike(mob,p);
            } else if(strike && mob.rangedAttack()) {
                if(mob.throwsBomb()) launchBomb(mob,p);
                else if(mob.isThornCannon()) launchCannonOrb(mob);
                else if(mob.throwsCrescent()) launchCrescent(mob);
                else if(mob.throwsAxe()) launchAxe(mob);
                else launch(mob);
            }
            if(strike && !mob.rangedAttack() && !mob.vineElite && !mob.vortexElite && !boarEvent) {
                if(!mob.thunderElite && (mob.elite || !mob.kind.ranged())) {
                    world.sound(GameSound.ENEMY_SLASH);
                    Point2D blade=mob.feet.add(mob.facing.multiply(mob.kind.reach*.55)).add(0,-9);
                    double angle=Math.toDegrees(Math.atan2(mob.facing.getY(),mob.facing.getX()));
                    shots.effects.play("melee/sword-slash",blade.getX(),blade.getY(),30,.22,angle);
                }
                boolean hitsPlayer = mob.action == GrassEnemy.Action.MOLE_POP
                        ? mob.feet.distance(p) <= GrassEnemy.MOLE_POP_REACH && r.grid.sight(mob.feet, p)
                        : mob.meleeConnects(r.grid, p);
                if(hitsPlayer) world.hurt(mob.attackDamage(), source(mob));
                else breakCrate(r,firstBarrier(r,mob.feet,mob.facing.multiply(mob.meleeAttackRange())));
            }
            art.draw(a.sprite,mob);
            if (a.cannonGlint != null) updateCannonGlint(a.cannonGlint, mob);
            if (a.reviveGauge != null) a.reviveGauge.update(mob);
            if (a.mirrorRing != null && a.mirrorRing.isVisible())
                a.mirrorRing.setOpacity(.75 + .25 * Math.sin(mob.time * 8));
            a.buffMarker.setVisible(mob.isSupportBuffed());
            a.buffMarker.setOpacity(.65+.35*(.5+.5*Math.sin(mob.time*8)));
            updateEmergence(a);
            if (mob.isMoleWarning()) {
                a.cue.setVisible(true);
                a.cue.setWidth(2 + 12 * mob.moleWarnProgress());
            } else {
                a.cue.setVisible(!mob.isBoar() && mob.action==GrassEnemy.Action.WINDUP);
                a.cue.setWidth(2+12*Math.min(1,mob.time/mob.attackWindup(mob.rangedAttack())));
            }
            if(a.chargeLine!=null) {
                boolean warning=mob.action==GrassEnemy.Action.WINDUP;
                a.chargeLine.setVisible(warning);
                if (warning) {
                    double length=boarChargePreviewLength(r,mob);
                    boolean locked=mob.time>=GrassEnemy.BOAR_LOCK_TIME;
                    a.chargeLine.setFitWidth(length);
                    a.chargeLine.setFitHeight(locked ? 10 : 8);
                    a.chargeLine.setY(locked ? -5 : -4);
                    double angle=Math.toDegrees(Math.atan2(mob.facing.getY(),mob.facing.getX()));
                    a.chargeLine.getTransforms().setAll(new javafx.scene.transform.Rotate(angle,0,0));
                    a.chargeLine.setOpacity(locked ? .96 : .62+.22*Math.min(1,mob.time/GrassEnemy.BOAR_LOCK_TIME));
                } else {
                    a.chargeLine.setOpacity(0);
                }
            }
            if(a.weakpoint!=null) {
                a.weakpoint.setVisible(mob.isVulnerable());
                a.weakpoint.setOpacity(.7+.3*Math.abs(Math.sin(mob.time*8)));
            }
            a.entity.setPosition(mob.feet);
            a.entity.setZIndex(mob.isMoleUnderground() ? depth(mob.feet) - 2 : depth(mob.feet));
        }
        updateTwinTethers(r, dt, p);
        Point2D chest=p.add(0,-10);
        updateSeeds(r,dt,chest);
        updateCannonOrbs(r,dt,chest);
        updateBombs(r,dt,p);
        axeMissiles.removeIf(m->advanceAxe(m,dt,chest,r));
        crescentMissiles.removeIf(m->advanceCrescent(m,dt,chest,r));
    }

    private void updateTwinTethers(Room r, double dt, Point2D player) {
        r.tethers.removeIf(link -> {
            TwinTether tether = link.tether;
            boolean hasCrimson = findActor(r, tether.crimson) != null;
            boolean hasAzure = findActor(r, tether.azure) != null;
            if (!hasCrimson || !hasAzure) {
                world.remove(link.entity);
                return true;
            }
            boolean live = tether.crimson.arrival <= 0 && tether.azure.arrival <= 0;
            boolean urgent = tether.crimson.isTwinDowned() || tether.azure.isTwinDowned();
            int channelDir = tether.azure.isTwinDowned() ? 1 : tether.crimson.isTwinDowned() ? -1 : 0;
            Point2D a = tether.crimson.heartAnchor();
            Point2D b = tether.azure.heartAnchor();
            tether.updateVisual(dt, a, b, live, urgent, channelDir);
            link.entity.setZIndex(Math.min(depth(tether.crimson.feet), depth(tether.azure.feet)) - 1);
            tether.cooldown = Math.max(0, tether.cooldown - dt);
            if (live && tether.cooldown <= 0 && TwinTether.touchesPlayer(player, a, b)) {
                tether.cooldown = GrassEnemy.TWIN_TETHER_COOLDOWN;
                world.sound(GameSound.TWIN_TETHER);
                shots.effects.play("lightning/zap-hit", player.getX(), player.getY() - 12, 44, .28);
                world.hurt(GrassEnemy.TWIN_TETHER_DAMAGE, "TWIN_HEART");
            }
            return false;
        });
    }

    void advanceHitFlashes(double elapsed) {
        if (elapsed <= 0) return;
        for (Room room : rooms.values())
            for (Actor actor : room.actors) advanceHitFlash(actor.mob, actor.sprite, elapsed);
        for (Remnant remnant : remnants) advanceHitFlash(remnant.mob, remnant.sprite, elapsed);
    }

    private void advanceHitFlash(GrassEnemy mob, ImageView sprite, double elapsed) {
        if (mob.hitFlash <= 0) return;
        mob.hitFlash=Math.max(0,mob.hitFlash-elapsed);
        if (mob.hitFlash == 0) art.clearHitFlash(sprite);
    }

    private void updateSeeds(Room r,double dt,Point2D chest) {
        missiles.removeIf(m->{
            SeedBolt b=m.bolt;
            Point2D step=b.step(dt,chest,!b.reflected && r.grid.sight(b.position,chest));
            var barrier=firstBarrier(r,b.position,step);
            double wall=barrier.fraction();
            double hit=new SolidBounds(chest.getX()-8,chest.getY()-10,16,20).hit(b.position.getX(),b.position.getY(),step.getX(),step.getY());
            if (!b.reflected) {
                var shield = world.reflector();
                double t=shield.contact(b.position.subtract(chest),step);
                if (t<=1 && t<wall && t<=hit) {
                    var result = shield.intercept(dt*t,true);
                    if (result.type() == ReflectShield.Interception.ABSORBED) {
                        world.absorbed(b.position.add(step.multiply(t)));
                        world.remove(m.entity);
                        return true;
                    }
                    if (result.reflected()) {
                        b.reflected=true;
                        b.position=b.position.add(step.multiply(t));
                        world.reflected(b.position,result.from(m.owner));
                        m.entity.setPosition(b.position);
                        Point2D dir=shield.returnDirection(step);
                        b.angle=Math.atan2(dir.getY(),dir.getX());
                        b.life=1.2;
                        m.sprite.setImage(returnedSeed);
                        return false;
                    }
                }
            }
            if (!b.reflected) {
                if (shots.mods.intercept(b,chest,step,wall,hit,null)) {
                    world.remove(m.entity);
                    return true;
                }
                if (b.reflected) {
                    m.sprite.setImage(returnedSeed);
                    return false;
                }
            }
            if (b.reflected) {
                hit=Double.POSITIVE_INFINITY;
                Actor target=null;
                for (var a:r.actors) {
                    if (a.mob.isTwinDowned() || a.mob.isMoleUnderground() || a.mob.hp <= 0) continue;
                    double t=a.mob.hurtbox().hit(b.position.getX(),b.position.getY(),step.getX(),step.getY());
                    if(t<hit && t<wall) {hit=t;target=a;}
                }
                if(target!=null) {
                    if (target.mob.blocksFrontHit(step)) {
                        blockOrcShield(target.mob);
                    } else {
                        shots.mods.reflectedHit(b.nest,target.mob,null);
                        shots.damageOwner(target.mob,ReflectShield.returnedDamage(b.damage),step.normalize());
                    }
                }
            } else if(hit<wall && hit<=1) {
                world.hurt(b.damage, m.owner == null ? "SEED" : source(m.owner));
                if(b.freezes) world.freezePlayerFromSeed();
            }
            if(wall<=1 && wall<=hit) breakCrate(r,barrier);
            if(hit<=1 || wall<=1 || b.life<=0){world.remove(m.entity);return true;}
            b.position=b.position.add(step);m.entity.setPosition(b.position);return false;
        });
    }

    private void updateSpikes(Room room,double dt,Point2D player) {
        room.spikeTime+=dt;
        for (var group : room.spikeGroups) {
            boolean wasActive=group.spikes.getFirst().active();
            if (room.spikeGroups.size()>1) {
                group.advance(room.spikeTime);
            } else {
                boolean nextCycle=false;
                for (var spike : group.spikes) nextCycle |= spike.advance(dt);
                if (nextCycle) group.clearHits();
            }
            if (!group.spikes.getFirst().active()) continue;
            if (!wasActive) world.sound(GameSound.SPIKE_TRAP);
            if (!group.playerHit && group.spikes.stream().anyMatch(spike -> spike.hits(player))) {
                group.playerHit=true;
                world.hazard(FloorHazard.Type.SPIKE);
            }
            if (room != active) continue;
            for (var actor : List.copyOf(room.actors)) {
                if (actor.mob.arrival<=0 && !actor.mob.isTwinDowned() && !actor.mob.isMoleUnderground() && actor.mob.hp > 0
                        && group.spikes.stream().anyMatch(spike -> spike.hits(actor.mob.feet))
                        && group.victims.add(actor.mob))
                    shots.damageOwner(actor.mob,4,ShotField.DamageSource.TRAP);
            }
        }
    }

    private record Barrier(SolidBounds bounds, double fraction) {}

    private Barrier firstBarrier(Room room,Point2D from,Point2D step) {
        SolidBounds closest=null;
        double fraction=Double.POSITIVE_INFINITY;
        for (var bounds : room.grid.walls) {
            double hit=bounds.hit(from.getX(),from.getY(),step.getX(),step.getY());
            if (hit<fraction) {
                closest=bounds;
                fraction=hit;
            }
        }
        for (var gate : doors.bars) {
            double hit=gate.hit(from.getX(),from.getY(),step.getX(),step.getY());
            if (hit<=fraction && hit<=1) {
                closest=gate;
                fraction=hit;
            }
        }
        return new Barrier(closest,fraction);
    }

    private void breakCrate(Room room,Barrier barrier) {
        if (shots.breakEnemyHitCrate(barrier.bounds())) refreshRoomWalls(room.grid.room.id(),solids);
    }

    private void smashBoarChargeProps(Room room, GrassEnemy mob, double dt) {
        double reach = GrassEnemy.BOAR_CHARGE_SPEED * dt + 6;
        int steps = Math.max(1, (int) Math.ceil(reach / 6));
        boolean refreshed = false;
        for (int i = 1; i <= steps; i++) {
            Point2D probe = mob.feet.add(mob.facing.multiply(reach * i / steps));
            for (SolidBounds wall : room.grid.wallsBlocking(probe)) {
                if (shots.triggerReactiveWall(wall)) refreshed = true;
            }
        }
        if (refreshed) refreshRoomWalls(room.grid.room.id(), solids);
    }

    private void ramBoarAllies(Room room, GrassEnemy boar) {
        for (Actor other : List.copyOf(room.actors)) {
            if (boar.hp <= 0) break;
            GrassEnemy victim = other.mob;
            if (victim == boar || victim.hp <= 0 || victim.arrival > 0 || victim.isTwinDowned() || victim.isMoleUnderground()) continue;
            if (victim.feet.distance(boar.feet) > 22) continue;
            if (!boar.claimChargeAllyHit(victim)) continue;
            Point2D side = victim.feet.subtract(boar.feet);
            Point2D knockDir = side.magnitude() > .001
                    ? side.normalize().add(boar.facing.multiply(.65)).normalize()
                    : boar.facing;
            victim.pushFromBlade(knockDir, 44);
            world.sound(victim.kind.ranged() ? GameSound.PLANT_HURT : GameSound.ORC_HURT);
            shots.effects.play("impacts/hit-spark", victim.feet.getX(), victim.feet.getY() - 10, 30, .24);
            shots.damageOwner(victim, 4, boar.facing, ShotField.DamageSource.TRAP);
        }
    }

    private double boarChargePreviewLength(Room room, GrassEnemy mob) {
        Point2D step = mob.facing.multiply(GrassEnemy.BOAR_MAX_CHARGE);
        double best = room.grid.roomBoundaryDistance(mob.feet, mob.facing, GrassEnemy.BOAR_MAX_CHARGE);
        for (SolidBounds wall : room.grid.walls) {
            if (shots.isReactiveWall(wall)) continue;
            double hit = wall.hit(mob.feet.getX(), mob.feet.getY(), step.getX(), step.getY());
            if (hit <= 1) best = Math.min(best, Math.max(0, hit * GrassEnemy.BOAR_MAX_CHARGE - 7));
        }
        for (SolidBounds gate : doors.bars) {
            double hit = gate.hit(mob.feet.getX(), mob.feet.getY(), step.getX(), step.getY());
            if (hit <= 1) best = Math.min(best, Math.max(0, hit * GrassEnemy.BOAR_MAX_CHARGE - 7));
        }
        return Math.clamp(best, 16, GrassEnemy.BOAR_MAX_CHARGE);
    }

    private void thunderStrike(GrassEnemy mob,Point2D player) {
        if(mob.rangedAttack()) {
            shots.effects.play("lightning/zap-hit",player.getX(),player.getY()-10,72,.38);
            thunderStrikes.add(new ThunderStrike(player));
            return;
        }
        double radius=mob.meleeAttackRange();
        world.sound(GameSound.THUNDER_STRIKE);
        shots.effects.playRing(mob.feet.getX(),mob.feet.getY()-10,radius,.42);
        for(int i=0;i<8;i++) {
            double angle=Math.PI*2*i/8;
            double x=mob.feet.getX()+Math.cos(angle)*radius;
            double y=mob.feet.getY()-10+Math.sin(angle)*radius;
            shots.effects.play("lightning/zap-hit",x,y,54,.36);
        }
        shots.bodyCues.anchored("lightning/lightning-strike",mob.feet,96,.45,.88);
        if(mob.feet.distance(player)<=radius) world.hurt(mob.attackDamage(), source(mob));
    }

    private void launchVortex(Room room,GrassEnemy mob,Point2D player) {
        vortices.removeIf(existing -> {
            if(existing.owner!=mob) return false;
            world.remove(existing.entity);
            return true;
        });
        Point2D center=GravityVortex.chooseCenter(mob.feet,player,room.grid);
        vortices.add(new GravityVortex(mob,center,art.vortexOverlaySheet(),world));
        world.sound(GameSound.MAGNET_PULSE);
    }

    private void updateVortices(Room room,double dt,Point2D player) {
        vortices.removeIf(vortex -> {
            Point2D playerStep=vortex.playerPull(player,dt);
            if(playerStep.magnitude()>1e-9 && room.grid.sight(vortex.center,player))
                world.vortexPull(playerStep);
            for(Actor actor:room.actors) {
                GrassEnemy mob=actor.mob;
                if(mob==vortex.owner || mob.hp<=0 || mob.arrival>0 || mob.isTwinDowned() || mob.isMoleUnderground()) continue;
                Point2D mobStep=vortex.enemyPull(mob.feet,mob.elite,dt);
                if(mobStep.magnitude()>1e-9 && room.grid.sight(vortex.center,mob.feet))
                    mob.pushMagnetic(mobStep);
            }
            shots.pullPelletsToward(vortex.center,vortex.radius,GravityVortex.BULLET_TURN_RATE,dt);
            for(Missile missile:missiles) vortex.curveSeed(missile.bolt,dt);
            if(!vortex.advance(dt)) return false;
            world.remove(vortex.entity);
            return true;
        });
    }

    private void updateVineAttack(Actor actor,Point2D player,ArenaGrid grid,boolean strike) {
        GrassEnemy mob=actor.mob;
        Point2D reach=player.subtract(mob.feet);
        double distance=reach.magnitude();
        if(!mob.rangedAttack()) {
            actor.whip.cancel();
            if(strike && distance<=mob.meleeAttackRange() && grid.sight(mob.feet,player)) world.bindPlayer(1.5);
        } else if(strike) {
            if(distance<=mob.attackRange() && grid.sight(mob.feet,player)) {
                actor.whip.strike(reach);
                world.sound(GameSound.ENEMY_SLASH);
                world.poisonPlayer(2,mob.damageMultiplier());
            } else actor.whip.cancel();
        } else if(mob.action==GrassEnemy.Action.WINDUP) {
            if(distance>mob.attackRange()) reach=reach.normalize().multiply(mob.attackRange());
            actor.whip.windUp(reach,mob.time/mob.attackWindup(true));
        } else if(mob.action==GrassEnemy.Action.RECOVER) {
            actor.whip.recover(mob.time/GrassEnemy.CASTER_RECOVERY);
        } else actor.whip.cancel();
    }

    private boolean advanceAxe(AxeMissile missile,double dt,Point2D chest,Room room) {
        AxeFlight axe=missile.flight;
        boolean returningAtStart=axe.returning;
        Point2D owner=missile.owner.feet;
        Point2D step=axe.step(dt,owner,chest);
        var barrier=firstBarrier(room,axe.position,step);
        double wall=barrier.fraction();
        double playerHit=new SolidBounds(chest.getX()-8,chest.getY()-10,16,20)
                .hit(axe.position.getX(),axe.position.getY(),step.getX(),step.getY());

        if(!axe.returning && !axe.reflected && !axe.hitPlayer) {
            var shield = world.reflector();
            double contact=shield.contact(axe.position.subtract(chest),step);
            if(contact<=1 && contact<wall && contact<=playerHit) {
                var result = shield.intercept(dt*contact,true);
                if (result.type() == ReflectShield.Interception.ABSORBED) {
                    world.absorbed(axe.position.add(step.multiply(contact)));
                    world.remove(missile.entity);
                    return true;
                }
                if (result.reflected()) {
                    axe.position=axe.position.add(step.multiply(contact));
                    axe.reflect(shield.returnDirection(step));
                    world.reflected(axe.position,result.from(missile.owner));
                    step=axe.step(dt*(1-contact),owner,chest);
                    barrier=firstBarrier(room,axe.position,step);
                    wall=barrier.fraction();
                }
            }
        }

        if(axe.reflected && !axe.returning) {
            for(Actor target:room.actors) {
                if (target.mob.isTwinDowned() || target.mob.isMoleUnderground() || target.mob.hp <= 0) continue;
                double hit=target.mob.hurtbox().hit(axe.position.getX(),axe.position.getY(),step.getX(),step.getY());
                if(hit<=1 && hit<wall) {
                    if (target.mob.blocksFrontHit(step)) blockOrcShield(target.mob);
                    else shots.damageOwner(target.mob,ReflectShield.returnedDamage(axe.damage),step.normalize());
                    axe.returnToOwner();
                    break;
                }
            }
        } else if(!axe.returning && !axe.hitPlayer && playerHit<=1 && playerHit<wall) {
            axe.hitPlayer=true;
            world.hurt(axe.damage, source(missile.owner));
        }

        missile.sprite.advance(dt);
        if(wall<=1) {
            breakCrate(room,barrier);
            axe.position=axe.position.add(step.multiply(wall));
            axe.returnToOwner();
            if(returningAtStart) {
                world.remove(missile.entity);
                return true;
            }
            missile.entity.setPosition(axe.position);
            return false;
        }
        if(axe.caughtBy(missile.owner.feet) || axe.life<=0) {
            world.remove(missile.entity);
            return true;
        }
        axe.position=axe.position.add(step);
        missile.entity.setPosition(axe.position);
        missile.entity.setZIndex(39000+(int)axe.position.getY());
        return false;
    }

    private void launchAxe(GrassEnemy owner) {
        Point2D start=owner.feet.add(0,-12).add(owner.facing.multiply(7));
        var flight=new AxeFlight(start,owner.facing,EnemyKind.RED_BUD.reach,owner.attackDamage());
        var sprite=new ThrownAxeSprite();
        var entity=world.place(sprite,start,39000+(int)start.getY());
        axeMissiles.add(new AxeMissile(flight,owner,entity,sprite));
        world.sound(GameSound.AXE_THROW);
    }

    private void launchCrescent(GrassEnemy owner) {
        Point2D start = owner.feet.add(0, -14).add(owner.facing.multiply(9));
        var blade = new CrescentBlade(start, owner.facing, owner.attackDamage());
        var sprite = new CrescentBlade.Sprite();
        var entity = world.place(sprite, start, 39000 + (int) start.getY());
        crescentMissiles.add(new CrescentMissile(blade, owner, entity, sprite));
        world.sound(GameSound.AXE_THROW);
    }

    int crescentBladeCount() { return crescentMissiles.size(); }

    Point2D firstCrescentPosition() {
        return crescentMissiles.isEmpty() ? null : crescentMissiles.getFirst().blade.position;
    }

    private boolean advanceCrescent(CrescentMissile missile, double dt, Point2D chest, Room room) {
        CrescentBlade blade = missile.blade;
        Point2D step = blade.step(dt);
        var barrier = firstBarrier(room, blade.position, step);
        double wall = barrier.fraction();
        double playerHit = new SolidBounds(chest.getX() - 8, chest.getY() - 10, 16, 20)
                .hit(blade.position.getX(), blade.position.getY(), step.getX(), step.getY());

        if (!blade.reflected) {
            var shield = world.reflector();
            double contact = shield.contact(blade.position.subtract(chest), step);
            if (contact <= 1 && contact < wall && contact <= playerHit) {
                var result = shield.intercept(dt * contact, true);
                if (result.type() == ReflectShield.Interception.ABSORBED) {
                    world.absorbed(blade.position.add(step.multiply(contact)));
                    world.remove(missile.entity);
                    return true;
                }
                if (result.reflected()) {
                    blade.position = blade.position.add(step.multiply(contact));
                    blade.reflect(shield.returnDirection(step));
                    world.reflected(blade.position, result.from(missile.owner));
                    missile.entity.setPosition(blade.position);
                    missile.sprite.advance(dt);
                    return false;
                }
            }
        }

        if (blade.reflected) {
            double hit = Double.POSITIVE_INFINITY;
            Actor target = null;
            for (Actor actor : room.actors) {
                if (actor.mob.isTwinDowned() || actor.mob.isMoleUnderground() || actor.mob.hp <= 0) continue;
                double t = actor.mob.hurtbox().hit(blade.position.getX(), blade.position.getY(), step.getX(), step.getY());
                if (t < hit && t < wall) {
                    hit = t;
                    target = actor;
                }
            }
            if (target != null && hit <= 1) {
                Point2D impact = blade.position.add(step.multiply(hit));
                Point2D dir = step.magnitude() > 1e-6 ? step.normalize() : new Point2D(1, 0);
                shots.effects.play("impacts/hit-spark", impact.getX(), impact.getY(), 32, .24);
                shots.damageOwner(target.mob, ReflectShield.returnedDamage(blade.damage), dir);
                world.remove(missile.entity);
                return true;
            }
        } else if (playerHit < wall && playerHit <= 1) {
            Point2D impact = blade.position.add(step.multiply(playerHit));
            shots.effects.play("impacts/hit-spark", impact.getX(), impact.getY(), 32, .24);
            world.hurt(blade.damage, missile.owner == null ? "TWIN_HEART" : source(missile.owner));
            world.remove(missile.entity);
            return true;
        }

        if (wall <= 1) {
            breakCrate(room, barrier);
            world.remove(missile.entity);
            return true;
        }
        if (blade.life <= 0) {
            world.remove(missile.entity);
            return true;
        }
        blade.position = blade.position.add(step);
        missile.sprite.advance(dt);
        missile.entity.setPosition(blade.position);
        missile.entity.setZIndex(39000 + (int) blade.position.getY());
        return false;
    }

    private void launchBomb(GrassEnemy owner, Point2D player) {
        Point2D start = owner.feet.add(0, -18).add(owner.facing.multiply(8));
        Point2D delta = player.subtract(owner.feet);
        double maxThrow = GrassEnemy.BOMB_ORC_THROW_RANGE + 24;
        Point2D target = delta.magnitude() > maxThrow
                ? owner.feet.add(delta.normalize().multiply(maxThrow)) : player;
        var bomb = new ThrownBomb(start, target);

        var outerRing = new Circle(bomb.radius, Color.web("#FF57221E"));
        outerRing.setStroke(Color.web("#FF7043"));
        outerRing.setStrokeWidth(1.5);
        outerRing.getStrokeDashArray().addAll(4.0, 3.0);
        outerRing.setMouseTransparent(true);
        var fillRing = new Circle(1, Color.web("#FF784044"));
        fillRing.setMouseTransparent(true);
        var warningGroup = new Group(outerRing, fillRing);
        warningGroup.setMouseTransparent(true);
        var warningEntity = world.place(warningGroup, target, 4);

        var shadow = new Circle(6, Color.web("#00000048"));
        shadow.setScaleY(.55);
        shadow.setMouseTransparent(true);
        var shadowEntity = world.place(shadow, bomb.groundPosition(), 5);

        var sprite = art.createThrownBombSprite();
        var bombEntity = world.place(sprite, bomb.visualPosition(), 39200);
        bombMissiles.add(new BombMissile(bomb, owner, bombEntity, sprite, shadowEntity, shadow,
                warningEntity, outerRing, fillRing));
        world.sound(GameSound.AXE_THROW);
    }

    int bombMissileCount() { return bombMissiles.size(); }

    private void updateBombs(Room r, double dt, Point2D player) {
        for (int i = bombMissiles.size() - 1; i >= 0; i--) {
            BombMissile m = bombMissiles.get(i);
            boolean landed = m.bomb.advance(dt);
            art.setThrownBombFrame(m.sprite, m.bomb.sparkFrame());
            m.sprite.setRotate(m.bomb.elapsed * 420);
            m.bombEntity.setPosition(m.bomb.visualPosition());
            m.shadowEntity.setPosition(m.bomb.groundPosition());
            double shadowScale = 1.0 - .35 * (m.bomb.liftHeight() / Math.max(1, m.bomb.peakHeight));
            m.shadow.setScaleX(shadowScale);
            m.shadow.setScaleY(shadowScale * .55);
            m.fillRing.setRadius(Math.max(1, m.bomb.radius * m.bomb.progress()));
            m.outerRing.setOpacity(.65 + .35 * Math.abs(Math.sin(m.bomb.elapsed * 14)));
            if (!landed) continue;

            bombMissiles.remove(i);
            world.remove(m.bombEntity);
            world.remove(m.shadowEntity);
            world.remove(m.warningEntity);

            Point2D at = m.bomb.target;
            world.sound(GameSound.FIRE_BURST);
            shots.effects.play("fire/crate-burst", at.getX(), at.getY(), m.bomb.radius * 2.2, .56);
            if (m.bomb.hits(player) && r.grid.sight(at, player)) {
                world.hurt(m.bomb.damage, "BOMB_ORC");
            }
            if (shots.triggerBlastProps(at, m.bomb.radius)) {
                refreshRoomWalls(r.grid.room.id(), solids);
            }
        }
    }

    private static Point2D cannonMuzzleOffset(GrassEnemy mob) {
        return switch (mob.row()) {
            case 0 -> new Point2D(0, -15);
            case 1 -> new Point2D(0, -29);
            case 2 -> new Point2D(-13, -16.5);
            default -> new Point2D(13, -16.5);
        };
    }

    private static Point2D cannonMuzzle(GrassEnemy mob) {
        return mob.feet.add(cannonMuzzleOffset(mob));
    }

    private static void updateCannonGlint(ImageView glint, GrassEnemy mob) {
        boolean active = mob.cannonGlintActive();
        glint.setVisible(active);
        if (!active) return;
        Point2D offset = cannonMuzzleOffset(mob);
        double progress = mob.cannonGlintProgress();
        double pulse = Math.sin(progress * Math.PI);
        double scale = .70 + .65 * pulse;
        glint.setTranslateX(offset.getX());
        glint.setTranslateY(offset.getY());
        glint.setScaleX(scale);
        glint.setScaleY(scale);
        glint.setRotate(progress * 45);
        glint.setOpacity(.55 + .45 * pulse);
    }

    private void launchCannonOrb(GrassEnemy owner) {
        Point2D start = cannonMuzzle(owner);
        var orb = new CannonOrb(start, owner.facing, owner.cannonOrbDamage());
        var sprite = art.createCannonOrbSprite(orb.stage);
        var entity = world.place(sprite, start, 39100);
        cannonMissiles.add(new CannonMissile(orb, owner, entity, sprite));
        world.sound(GameSound.BOSS_PULSE);
    }

    int cannonOrbCount() { return cannonMissiles.size(); }

    CannonOrb.Stage firstCannonOrbStage() {
        return cannonMissiles.isEmpty() ? null : cannonMissiles.getFirst().orb.stage;
    }

    Point2D firstCannonOrbPosition() {
        return cannonMissiles.isEmpty() ? null : cannonMissiles.getFirst().orb.position;
    }

    private void updateCannonOrbs(Room r, double dt, Point2D chest) {
        for (int i = cannonMissiles.size() - 1; i >= 0; i--) {
            CannonMissile m = cannonMissiles.get(i);
            CannonOrb orb = m.orb;
            boolean ownerAlive = m.owner != null && m.owner.hp > 0
                    && r.actors.stream().anyMatch(a -> a.mob == m.owner);

            if (orb.waitingAtFlower()) {
                if (!ownerAlive) {
                    world.remove(m.entity);
                    cannonMissiles.remove(i);
                    continue;
                }
                Point2D muzzle = cannonMuzzle(m.owner);
                boolean launched = orb.advanceReturnHold(dt, muzzle, chest);
                m.entity.setPosition(orb.position);
                if (launched) {
                    world.sound(GameSound.CANNON_RETURN);
                    shots.effects.play("impacts/parry", muzzle.getX(), muzzle.getY(), 38, .26);
                }
                continue;
            }

            Point2D ownerCenter = ownerAlive ? m.owner.feet.add(0, -14) : null;
            Point2D step = orb.step(dt, ownerCenter);
            var barrier = firstBarrier(r, orb.position, step);
            double wall = barrier.fraction();
            double playerHit = new SolidBounds(chest.getX() - 10, chest.getY() - 12, 20, 24)
                    .hit(orb.position.getX(), orb.position.getY(), step.getX(), step.getY());

            if (orb.hostileToPlayer()) {
                var shield = world.reflector();
                double t = shield.contact(orb.position.subtract(chest), step);
                if (t <= 1 && t < wall && t <= playerHit) {
                    var result = shield.intercept(dt * t, true);
                    if (result.type() == ReflectShield.Interception.ABSORBED || result.reflected()) {
                        Point2D impact = orb.position.add(step.multiply(t));
                        if (!orb.canReflect(result.perfect())) {
                            world.absorbed(impact);
                            world.remove(m.entity);
                            cannonMissiles.remove(i);
                            continue;
                        }
                        orb.position = impact;
                        if (result.reflected()) {
                            world.reflected(orb.position, result.from(m.owner));
                        } else {
                            world.absorbed(orb.position);
                            world.sound(GameSound.REFLECT);
                        }
                        orb.parry(result.perfect(), shield.returnDirection(step), ownerCenter);
                        art.setCannonOrbStage(m.sprite, orb.stage);
                        m.entity.setPosition(orb.position);
                        if (orb.stage == CannonOrb.Stage.OVERLOAD) {
                            shots.effects.play("impacts/crit-hit", orb.position.getX(), orb.position.getY(), 46, .34);
                        }
                        continue;
                    }
                }
            }

            if (orb.friendlyToPlayer()) {
                double hit = Double.POSITIVE_INFINITY;
                Actor target = null;
                for (Actor a : List.copyOf(r.actors)) {
                    if (a.mob.isTwinDowned() || a.mob.hp <= 0 || a.mob.isMoleUnderground()) continue;
                    SolidBounds box = a.mob.hurtbox();
                    SolidBounds padded = new SolidBounds(
                            box.x() - CannonOrb.HIT_PADDING, box.y() - CannonOrb.HIT_PADDING,
                            box.width() + 2 * CannonOrb.HIT_PADDING, box.height() + 2 * CannonOrb.HIT_PADDING);
                    double t = padded.hit(orb.position.getX(), orb.position.getY(), step.getX(), step.getY());
                    if (t < hit && t < wall) {
                        hit = t;
                        target = a;
                    }
                }
                if (target != null && hit <= 1) {
                    if (orb.canBeSmashedBack(target.mob, m.owner)) {
                        target.mob.beginCannonReturn(chest.subtract(target.mob.feet));
                        orb.catchForSmashBack(cannonMuzzle(target.mob), chest);
                        art.setCannonOrbStage(m.sprite, orb.stage);
                        m.entity.setPosition(orb.position);
                        world.sound(GameSound.CANNON_GLINT);
                        shots.effects.play("impacts/parry", orb.position.getX(), orb.position.getY(), 38, .28);
                        continue;
                    }
                    Point2D impact = orb.position.add(step.multiply(hit));
                    Point2D dir = step.magnitude() > 1e-6 ? step.normalize() : new Point2D(1, 0);
                    if (orb.stage == CannonOrb.Stage.OVERLOAD) {
                        detonateCannonOrb(r, orb, target.mob, m.owner, impact, dir);
                    } else {
                        shots.effects.play("impacts/hit-spark", impact.getX(), impact.getY(), 36, .26);
                        shots.damageOwner(target.mob, 4, dir);
                    }
                    world.remove(m.entity);
                    cannonMissiles.remove(i);
                    continue;
                }
            } else if (playerHit < wall && playerHit <= 1) {
                Point2D impact = orb.position.add(step.multiply(playerHit));
                shots.effects.play("impacts/hit-spark", impact.getX(), impact.getY(), 36, .26);
                world.hurt(orb.playerDamage(), m.owner == null ? "THORN_CANNON" : source(m.owner));
                world.remove(m.entity);
                cannonMissiles.remove(i);
                continue;
            }

            if (wall <= 1) {
                breakCrate(r, barrier);
                if (orb.stage == CannonOrb.Stage.OVERLOAD) {
                    Point2D impact = orb.position.add(step.multiply(wall));
                    shots.effects.play("impacts/crit-hit", impact.getX(), impact.getY(), 44, .32);
                }
                world.remove(m.entity);
                cannonMissiles.remove(i);
                continue;
            }
            if (orb.life <= 0) {
                world.remove(m.entity);
                cannonMissiles.remove(i);
                continue;
            }
            orb.position = orb.position.add(step);
            m.entity.setPosition(orb.position);
        }
    }

    private void detonateCannonOrb(Room r, CannonOrb orb, GrassEnemy directTarget, GrassEnemy owner,
                                   Point2D center, Point2D impactDir) {
        double radius = orb.blastRadius();
        double splashDamage = orb.blastDamage();
        double directDamage = directTarget == owner
                ? Math.max(directTarget.maxHp(), directTarget.hp) + 10
                : Math.max(12, splashDamage);
        shots.damageOwner(directTarget, directDamage, impactDir);
        for (Actor other : List.copyOf(r.actors)) {
            GrassEnemy mob = other.mob;
            if (mob == directTarget || mob.hp <= 0 || mob.arrival > 0 || mob.isTwinDowned() || mob.isMoleUnderground()) continue;
            if (mob.feet.distance(center) > radius || !r.grid.sight(center, mob.feet)) continue;
            Point2D outward = mob.feet.subtract(center);
            Point2D dir = outward.magnitude() > 1e-6 ? outward.normalize() : impactDir;
            mob.pushFromHit(dir, true);
            if (orb.superOverload) mob.pushFromBlade(dir, 36);
            shots.damageOwner(mob, splashDamage, dir);
        }
        world.sound(GameSound.EXPLOSION);
        world.slamImpact();
        shots.effects.play("fire/crate-burst", center.getX(), center.getY(),
                orb.superOverload ? 160 : 104, orb.superOverload ? .85 : .60);
        shots.effects.playRing(center.getX(), center.getY(), radius, orb.superOverload ? .46 : .34);
        if (orb.superOverload) {
            shots.effects.play("pickups/collect-burst", center.getX(), center.getY(), 68, .72);
            Point2D origin = r.grid.walkable(center) ? center
                    : owner != null && r.grid.walkable(owner.feet) ? owner.feet : directTarget.feet;
            for (int k = 0; k < CannonOrb.SUPER_ENERGY_DROPS; k++) {
                double angle = Math.PI * 2 * k / CannonOrb.SUPER_ENERGY_DROPS + .35;
                Point2D scattered = origin.add(Math.cos(angle) * 22, Math.sin(angle) * 18);
                Point2D site = r.grid.walkable(scattered) && r.grid.sight(origin, scattered) ? scattered : origin;
                drop(site, 0, CannonOrb.SUPER_ENERGY_PER_DROP);
            }
        }
    }
    private void launch(GrassEnemy m) {
        Point2D p=m.feet.add(0,-12).add(m.facing.multiply(7));
        int count=m.kind.volley();
        for(int i=0;i<count;i++) {
            double spread=Math.toRadians(9)*(i-(count-1)/2.0);
            double angle=Math.atan2(m.facing.getY(),m.facing.getX())+spread;
            Point2D direction=new Point2D(Math.cos(angle),Math.sin(angle));
            var bolt=new SeedBolt(p,direction,m.kind.turnRate,m.attackDamage(),m.freezesRangedAttack());
            placeSeed(bolt,m);
        }
    }

    private void placeSeed(SeedBolt bolt, GrassEnemy owner) {
        ImageView seed=new ImageView(bolt.freezes?frozenSeed:hostileSeed);
        seed.setSmooth(false);
        seed.setX(-5);seed.setY(-5);
        missiles.add(new Missile(bolt,world.place(seed,bolt.position,39000),seed,owner));
    }

    private static Image seedImage(boolean reflected,boolean freezing) {
        var image = new WritableImage(11,11);
        int outline = reflected ? 0xff265264 : freezing ? 0xff245b9a : 0xff672d45;
        int fill = reflected ? 0xff6fe2d5 : freezing ? 0xff62bfff : 0xffff9865;
        int glint = reflected || freezing ? 0xffeffff5 : 0xfffff2c3;
        for(int y=0;y<11;y++) for(int x=0;x<11;x++) {
            int radius = Math.abs(x-5) + Math.abs(y-5);
            if(radius<=5) image.getPixelWriter().setArgb(x,y,radius==5 ? outline : radius<=2 ? glint : fill);
        }
        return image;
    }
}
