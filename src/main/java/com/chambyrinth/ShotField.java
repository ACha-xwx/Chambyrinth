package com.chambyrinth;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;

import java.util.*;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

import static com.chambyrinth.WeaponState.Profile;

/** One world layer per floor. Each volley owns its snapshot, budget and single impact proc. */
final class ShotField {
    enum DamageSource { WEAPON, TRAP, OTHER }
    interface PenetrationGroup { Object penetrationGroup(); }
    static final SolidBounds RANGE=new SolidBounds(-24,-128,200,98);
    private static final double EPS=.001;
    private static final int SNIPER_HEAD_PIXELS_BEHIND = 12;
    private static final Color SNIPER_SILVER = Color.web("#c9e8ff");
    private static final Color SNIPER_VIOLET = Color.web("#a687ff", .88);
    private static final Color SNIPER_BLUE = Color.web("#638bd1", .88);
    private static final int TILE=RoomLandscape.TILE;
    private static final double TRACKING_RADIUS=2*TILE;
    final Group layer=new Group();
    final PixelFxLayer effects;
    // Render below actors, hostile shots, and damage numbers.
    final Group cueLayer = new Group();
    final PixelFxLayer cues = new PixelFxLayer(cueLayer);
    // Only these floor effects advance while the reels or result hold freeze combat.
    final PixelFxLayer slotCues = new PixelFxLayer(cueLayer);
    final Group bodyCueLayer = new Group();
    final PixelFxLayer bodyCues = new PixelFxLayer(bodyCueLayer);
    private final List<AltarAscensionFx> altarRituals = new ArrayList<>();
    private final List<TrialBellTollFx> trialTolls = new ArrayList<>();
    private final List<ForgeAnvilFx> forgeRituals = new ArrayList<>();

    void playAltarAscension(Point2D startPlayer, Supplier<Point2D> livePlayer,
                            Point2D altarCenter, WeaponMod mod, VisualOptions options, Runnable onAscend) {
        altarRituals.add(new AltarAscensionFx(bodyCueLayer, startPlayer, livePlayer, altarCenter, mod, options, onAscend));
    }

    void playTrialBellToll(Point2D bellBase, Group fixtureGroup, VisualOptions options,
                           Runnable onImpact, Runnable onComplete, Consumer<Boolean> onOverlayProps) {
        trialTolls.add(new TrialBellTollFx(cueLayer, fixtureGroup, bodyCueLayer, bellBase, options,
                onImpact, onComplete, onOverlayProps));
    }

    void playForgeAnvil(Point2D startPlayer, Supplier<Point2D> livePlayer, Point2D forgeBase,
                        WeaponMod first, WeaponMod second, WeaponMod result, VisualOptions options,
                        DoubleConsumer onStrike, Runnable onQuench, Consumer<Boolean> onOverlayProps) {
        forgeRituals.add(new ForgeAnvilFx(bodyCueLayer, startPlayer, livePlayer, forgeBase,
                first, second, result, options, onStrike, onQuench, onOverlayProps));
    }

    BattleSlot.Result advanceSlot(double dt) {
        slotCues.update(dt);
        return battleSlot.spin(dt);
    }

    void clearCues() {
        cues.clear();
        slotCues.clear();
        bodyCues.clear();
        var rituals = List.copyOf(altarRituals);
        altarRituals.clear();
        for (var ritual : rituals) ritual.dispose();
        var tolls = List.copyOf(trialTolls);
        trialTolls.clear();
        for (var toll : tolls) toll.dispose();
        var forges = List.copyOf(forgeRituals);
        forgeRituals.clear();
        for (var forge : forges) forge.dispose();
    }
    final CombatFeedbackHud feedback;
    private final RandomGenerator rolls;
    private VisualOptions visuals;
    private BiConsumer<Double, Double> shake;
    private java.util.function.DoubleConsumer sniperHitEnergy = amount -> {};
    private boolean oneHitKill;
    boolean oneHitKill() { return oneHitKill; }
    void setOneHitKill(boolean enabled) { oneHitKill=enabled; }
    @FunctionalInterface
    interface HitReceiver {
        double hit(double amount, Point2D direction, boolean critical);
    }
    @FunctionalInterface
    interface VolleyHitReceiver {
        double hit(double amount, Point2D direction, boolean critical, VolleyBudget volley);
    }
    private final DamageNumbers numbers = new DamageNumbers(layer);
    void showDamage(Point2D topOfBody, double amount, boolean critical) {
        numbers.emit(topOfBody, amount, critical);
    }
    void showPlayerDamage(Point2D topOfBody,int shieldLost,int healthLost) {
        numbers.emitPlayer(topOfBody,shieldLost,healthLost);
    }
    private final Random decor=new Random(3086);
    void visuals(VisualOptions options,BiConsumer<Double, Double> shake) {
        this.visuals=options;
        mods.fx.visuals(options);
        effects.visuals(options);
        cues.visuals(options);
        bodyCues.visuals(options);
        slotCues.visuals(options);
        this.shake=shake;
    }
    void onSniperHit(java.util.function.DoubleConsumer refund) {
        sniperHitEnergy = refund == null ? amount -> {} : refund;
    }
    private final List<SolidBounds> walls;
    private final Map<SolidBounds,Runnable> reactiveWalls = new HashMap<>();
    void onWallHit(SolidBounds wall, Runnable action) { reactiveWalls.put(wall, action); }
    private final Set<SolidBounds> ordinaryCrates = new HashSet<>();
    void onCrateHit(SolidBounds wall, Runnable action) {
        onWallHit(wall, action);
        ordinaryCrates.add(wall);
    }
    boolean breakEnemyHitCrate(SolidBounds wall) {
        if (!ordinaryCrates.contains(wall)) return false;
        reactiveWalls.get(wall).run();
        return true;
    }
    boolean isReactiveWall(SolidBounds wall) {
        return wall != null && reactiveWalls.containsKey(wall);
    }
    boolean triggerReactiveWall(SolidBounds wall) {
        Runnable action = wall == null ? null : reactiveWalls.get(wall);
        if (action == null) return false;
        action.run();
        return true;
    }
    boolean triggerPlateAt(SolidBounds box) {
        boolean triggered = false;
        for (var entry : List.copyOf(shootablePlates.entrySet())) {
            if (!box.overlaps(entry.getKey())) continue;
            entry.getValue().accept(Profile.PISTOL);
            triggered = true;
        }
        return triggered;
    }
    void forgetWall(SolidBounds wall) {
        ordinaryCrates.remove(wall);
        reactiveWalls.remove(wall);
    }
    private final Map<SolidBounds,Consumer<Profile>> shootablePlates = new LinkedHashMap<>();
    private final Set<SolidBounds> blastPlates = new HashSet<>();
    void onPlateHit(SolidBounds plate, Runnable action) { onPlateHit(plate, shot -> action.run()); }
    void onBlastPlateHit(SolidBounds plate, Runnable action) {
        onPlateHit(plate, action);
        blastPlates.add(plate);
    }
    void onPlateHit(SolidBounds plate, Consumer<Profile> action) {
        shootablePlates.put(plate, action);
    }
    void forgetPlate(SolidBounds plate) {
        shootablePlates.remove(plate);
        blastPlates.remove(plate);
    }
    /** Triggers destructible room props (crates, fire barrels, acid pots, flour sacks) and blastable plates (mushrooms). */
    boolean triggerBlastProps(Point2D center, double radius) {
        boolean brokeWall = false;
        for (SolidBounds wall : List.copyOf(reactiveWalls.keySet())) {
            Runnable action = reactiveWalls.get(wall);
            if (action != null && withinRadius(wall, center, radius)) {
                action.run();
                brokeWall = true;
            }
        }
        for (SolidBounds plate : List.copyOf(blastPlates)) {
            if (!blastPlates.contains(plate)) continue;
            Consumer<Profile> action = shootablePlates.get(plate);
            if (action != null && withinRadius(plate, center, radius)) {
                action.accept(null);
            }
        }
        return brokeWall;
    }
    private static boolean withinRadius(SolidBounds box, Point2D center, double radius) {
        double cx = Math.clamp(center.getX(), box.x(), box.x() + box.width());
        double cy = Math.clamp(center.getY(), box.y(), box.y() + box.height());
        double dx = center.getX() - cx, dy = center.getY() - cy;
        return dx * dx + dy * dy <= radius * radius;
    }
    private final List<Target> targets=new ArrayList<>();
    private final List<Pellet> pellets=new ArrayList<>();
    private final List<Pellet> spawned=new ArrayList<>();
    private Point2D launchVelocity=Point2D.ZERO;
    private final Queue<BurstRound> burstRounds = new PriorityQueue<>(
            Comparator.comparingDouble(BurstRound::at).thenComparing(r -> r.volley.isEcho()));
    private final Deque<Defeat> defeats=new ArrayDeque<>();
    private final List<SniperTrail> sniperTrails = new ArrayList<>();
    private final List<FirePatch> firePatches = new ArrayList<>();
    private static final int MAX_FLASHES = 96;
    private final ArrayDeque<Flash> flashes = new ArrayDeque<>(MAX_FLASHES);

    private void addFlash(Flash flash) {
        if (flashes.size() == MAX_FLASHES) layer.getChildren().remove(flashes.removeFirst().node);
        flashes.addLast(flash);
    }
    private double time;
    private final AttachmentField attachments = new AttachmentField(this,targets);
    final CombatMods mods=new CombatMods(this,targets,attachments);
    private DashEcho echo;
    private Point2D playerCenter, aimPoint;

    void playerPose(Point2D feet, Point2D aim, Profile profile) {
        playerCenter = feet.add(0,-10);
        aimPoint = aim;
        if (echo != null) echo.pose(aim,profile);
    }

    void dashAction(WeaponMod action, Profile profile, boolean practice, Point2D feet, Point2D direction, Image idle) {
        if (action == WeaponMod.AFTERIMAGE) {
            clearEcho();
            echo = new DashEcho(feet,idle,practice);
            echo.pose(aimPoint == null ? feet.add(direction.multiply(100)) : aimPoint,profile);
            layer.getChildren().addFirst(echo);
        } else if (action == WeaponMod.SWARM_CHARGE) {
            var start = feet.add(0,-10);
            var spec = ShotSpec.plain(profile);
            var volley = budget(spec,spec.baseDamage()*2.5,practice);
            volley.suppressRefund();
            GameSound.HIVE_BEE.play();
            double angle = Math.atan2(direction.getY(),direction.getX());
            for (int i=-2;i<=2;i++) {
                var bee = createPellet(volley,practice,false,spec.baseDamage()*.25,-1,start,
                        angle+Math.toRadians(i*5),Projectile.CHARGE,6*TILE,false);
                bee.useSprite(AttachmentIcons.BEE);
                pellets.add(bee);
            }
        }
    }

    private void clearEcho() {
        if (echo != null) layer.getChildren().remove(echo);
        echo = null;
    }


    private static final class FirePatch {
        final Point2D point;
        final Polygon view;
        double remaining = 1.5, nextDamage = .5;
        FirePatch(Point2D point, Polygon view) { this.point = point; this.view = view; }
    }

    void fireTrail(Point2D point) {
        if (point == null) return;
        var flame = new Polygon(0,-8, 3,-1, 5,-4, 6,2, 0,7, -6,2, -4,-3, -3,0);
        flame.setFill(Color.web("#ff784b",.55));
        place(flame,point);
        layer.getChildren().add(flame);
        firePatches.add(new FirePatch(point, flame));
    }

    void fireBurst(Point2D point, double radius, int damage, SolidBounds door) {
        if (point == null) return;
        GameSound.FIRE_BURST.play();
        fireRing(point,radius,.55);
        for (Target target : List.copyOf(targets)) {
            Point2D center = target.center();
            if (target.enemy && center.distance(point) <= radius && visible(point, center, door)) {
                target.shieldBreak.run();
                target.apply(damage, center.subtract(point), false, null, DamageSource.TRAP);
            }
        }
    }
    private Target markedTarget, heatTarget;
    private double markedUntil, magneticClock;
    private int heatStreak;
    private Group magneticRing;
    private Predicate<WeaponMod.Theme> resonance = theme -> false;
    private final EnumSet<WeaponMod.Theme> resonances=EnumSet.noneOf(WeaponMod.Theme.class);
    private boolean mirrorResonance;
    private DoubleConsumer resonanceEnergy = amount -> {};
    private double dashResonanceCooldown;
    private BattleSlot battleSlot;
    void useBattleSlot(BattleSlot slot) { battleSlot = slot; }
    private Runnable burstFire = () -> {};
    private final Set<Object> dashTargets=Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean dashRefunded;
    private final PixelFxLayer.Strip tracer=PixelFxLayer.strip("projectiles/bullet-tracer");
    private final PixelFxLayer.Strip coinBurst=PixelFxLayer.strip("spawn/coin-drop");
    private final PixelFxLayer.Strip hitSpark=PixelFxLayer.strip("impacts/hit-spark");
    private final PixelFxLayer.Strip critSpark=PixelFxLayer.strip("impacts/crit-hit");
    private final PixelFxLayer.Strip wallSpark=PixelFxLayer.strip("impacts/bullet-impact");
    private static final Map<WeaponMod.Theme,Image> TINTED_TRACERS=new EnumMap<>(WeaponMod.Theme.class);
    private static Image sniperHeadImage;
    private Image tracerImage(WeaponMod trajectory) {
        if(trajectory==null) return tracer.image();
        Image cached = TINTED_TRACERS.get(trajectory.theme);
        if (cached != null) return cached;
        var source = tracer.image();
        var tinted = switch(trajectory.theme) {
            case MIRROR -> tintTracer(source,Color.WHITE);
            case ARC -> tintTracer(source,Color.web("#5ca8ff"));
            case MAGNET -> tintTracer(source,ModFx.GOLD);
            case FIRE -> tintTracer(source,Color.web("#ff6b60"));
            case HIVE -> tintTracer(source,Color.web("#68e782"));
            case PRISM -> tintTracer(source,ModFx.JADE);
        };
        for (var frame : tracer.frames()) {
            ModArt.motif(trajectory.theme).bake(tinted.getPixelWriter(),
                    (int)(frame.getMinX()+tracer.originX()-12),(int)(frame.getMinY()+tracer.originY()));
        }
        TINTED_TRACERS.put(trajectory.theme,tinted);
        return tinted;
    }
    private Image sniperTracer() {
        if (sniperHeadImage == null) sniperHeadImage = tintTracer(tracer.image(), SNIPER_SILVER);
        return sniperHeadImage;
    }
    private static WritableImage tintTracer(Image source,Color tint) {
        var result=new WritableImage((int)source.getWidth(),(int)source.getHeight());
        var read=source.getPixelReader();
        var write=result.getPixelWriter();
        for(int y=0;y<result.getHeight();y++) for(int x=0;x<result.getWidth();x++) {
            Color pixel=read.getColor(x,y);
            double light=pixel.getBrightness();
            write.setColor(x,y,Color.color(light*tint.getRed(),light*tint.getGreen(),light*tint.getBlue(),pixel.getOpacity()));
        }
        return result;
    }
    private double overflowRetention = CampaignLoop.FIRST.damageOverflowRetention();
    void setLoop(CampaignLoop loop) { overflowRetention = loop.damageOverflowRetention(); }

    private VolleyBudget budget(ShotSpec spec, double basis, boolean practice) {
        return new VolleyBudget(spec, basis, practice, false, Point2D.ZERO, overflowRetention);
    }

    ShotField(List<SolidBounds> walls) { this(walls,RandomGenerator.getDefault(),null); }
    ShotField(List<SolidBounds> walls,RandomGenerator rolls) { this(walls,rolls,null); }
    ShotField(List<SolidBounds> walls,RandomGenerator rolls,javafx.scene.layout.Pane ui) {
        this.walls=walls;this.rolls=rolls;effects=new PixelFxLayer(layer,ui);
        feedback=new CombatFeedbackHud(ui);
    }

    final class Target {
        final Object owner;
        final Supplier<SolidBounds> box;
        final VolleyHitReceiver receiver;
        BiPredicate<Point2D, VolleyBudget> deflects = (direction, volley) -> false;
        Runnable shieldBreak = () -> {};
        final boolean enemy;
        boolean boss;
        Point2D defeatedAt;
        final BooleanSupplier fullHealth;
        DoubleSupplier healthFraction = () -> 1;
        VolleyBudget burn;
        double burnAt,burnRatio;
        boolean overheated;
        DamageSource lastDamageSource=DamageSource.OTHER;
        Point2D lastHitDirection=Point2D.ZERO;
        Target(Object owner,Supplier<SolidBounds> box,VolleyHitReceiver receiver,boolean enemy,BooleanSupplier fullHealth) {
            this.owner=owner; this.box=box; this.receiver=receiver; this.enemy=enemy; this.fullHealth=fullHealth;
        }
        double apply(double value, Point2D direction, boolean critical, VolleyBudget volley,
                     DamageSource source) {
            if(value<=0) return 0;
            SolidBounds bounds=box.get();
            lastDamageSource=source;
            lastHitDirection=direction;
            boolean effectiveCritical = critical || (owner instanceof GrassEnemy mob && mob.isBackstabHit(direction));
            double actual=receiver.hit(oneHitKill?1_000_000:value,direction,effectiveCritical,volley);
            if (actual>0 && (!targets.contains(this) || healthFraction.getAsDouble()<=0)) {
                defeatedAt = new Point2D(bounds.x()+bounds.width()/2,bounds.y()+bounds.height()/2);
                attachments.death(this,defeatedAt);
            }
            if(enemy && actual>0) {
                feedback.hit(actual,effectiveCritical);
                if(effectiveCritical) GameSound.CRIT_HIT.play();
            }
            if (enemy && actual > 0 && volley != null && !volley.practice
                    && volley.spec.profile() == Profile.SNIPER && volley.claimSniperRefund()) {
                sniperHitEnergy.accept(10);
                GameSound.SNIPER_REFUND.play();
            }
            if (actual > 0) showDamage(new Point2D(bounds.x()+bounds.width()/2,bounds.y()),actual,effectiveCritical);
            return actual;
        }
        Point2D center() {
            SolidBounds b=box.get();
            return new Point2D(b.x()+b.width()/2,b.y()+b.height()/2);
        }
    }
    void target(SolidBounds box,IntConsumer damage) { track(box,()->box,damage); }
    void track(Object owner,Supplier<SolidBounds> box,IntConsumer damage) {
        trackHit(owner,box,new HitReceiver() {
            double remainder;
            public double hit(double amount, Point2D direction, boolean critical) {
                remainder+=amount;
                int whole=(int)Math.floor(remainder+1e-9);
                if(whole>0) { remainder-=whole; damage.accept(whole); }
                return whole;
            }
        });
    }
    void trackPrecise(Object owner,Supplier<SolidBounds> box,DoubleConsumer damage) {
        trackHit(owner,box,(amount,direction,critical)->{damage.accept(amount);return amount;});
    }
    void trackHit(Object owner,Supplier<SolidBounds> box,HitReceiver receiver) {
        trackHit(owner,box,()->true,receiver);
    }
    void trackHit(Object owner,Supplier<SolidBounds> box,BooleanSupplier fullHealth,HitReceiver receiver) {
        trackVolleyHit(owner,box,fullHealth,(amount,direction,critical,volley)->receiver.hit(amount,direction,critical));
    }
    void trackVolleyHit(Object owner,Supplier<SolidBounds> box,BooleanSupplier fullHealth,VolleyHitReceiver receiver) {
        targets.add(new Target(owner,box,receiver,true,fullHealth));
    }
    void trackVolleyHit(Object owner, Supplier<SolidBounds> box, BooleanSupplier fullHealth,
                        Predicate<Point2D> deflects, VolleyHitReceiver receiver) {
        trackVolleyHit(owner, box, fullHealth, (direction, volley) -> deflects.test(direction), () -> {}, receiver);
    }
    void trackVolleyHit(Object owner, Supplier<SolidBounds> box, BooleanSupplier fullHealth,
                        BiPredicate<Point2D, VolleyBudget> deflects, Runnable shieldBreak,
                        VolleyHitReceiver receiver) {
        var target = new Target(owner, box, receiver, true, fullHealth);
        target.deflects = deflects;
        target.shieldBreak = shieldBreak == null ? () -> {} : shieldBreak;
        targets.add(target);
    }
    void trackPracticeHit(Object owner,Supplier<SolidBounds> box,HitReceiver receiver) {
        targets.add(new Target(owner,box,(amount,direction,critical,volley)->receiver.hit(amount,direction,critical),false,()->true));
    }
    void trackBossHealth(Object owner, DoubleSupplier fraction) {
        var target = Objects.requireNonNull(findTarget(owner));
        target.boss = true;
        target.healthFraction = fraction;
    }
    void healthFraction(Object owner, DoubleSupplier fraction) {
        Target target = findTarget(owner);
        if (target != null) target.healthFraction = fraction;
    }
    private Target findTarget(Object owner) {
        if (owner != null) for (Target target : targets) if (target.owner == owner) return target;
        return null;
    }
    void untrack(Object owner) {
        targets.removeIf(t->t.owner==owner);
        if(markedTarget!=null && markedTarget.owner==owner) markedTarget=null;
        if(heatTarget!=null && heatTarget.owner==owner) { heatTarget=null; heatStreak=0; }
    }
    void defeat(Object owner,Point2D at) {
        Target defeated=null;
        for(Target target:targets) {
            if(target.owner==owner) { defeated=target; break; }
        }
        if(defeated==null) return;
        attachments.death(defeated,at);
        untrack(owner);
        if(!defeated.enemy) return;
        boolean fire=resonance.test(WeaponMod.Theme.FIRE) && defeated.burn!=null;
        boolean hive=resonance.test(WeaponMod.Theme.HIVE);
        if(fire || hive) defeats.addLast(new Defeat(at,defeated.lastHitDirection,fire,hive));
    }
    void damageOwner(Object owner,double amount) {
        damageOwner(owner,amount,Point2D.ZERO,DamageSource.OTHER);
    }
    void damageOwner(Object owner,double amount,Point2D direction) {
        damageOwner(owner,amount,direction,DamageSource.OTHER);
    }
    void damageOwner(Object owner,double amount,DamageSource source) {
        damageOwner(owner,amount,Point2D.ZERO,source);
    }
    void damageOwner(Object owner,double amount,Point2D direction,DamageSource source) {
        for(Target target:targets) if(target.owner==owner) {
            target.apply(amount,direction,false,null,source==null?DamageSource.OTHER:source);
            return;
        }
    }
    DamageSource damageSource(Object owner) {
        for(Target target:targets) if(target.owner==owner) return target.lastDamageSource;
        return DamageSource.OTHER;
    }
    void clearPellets() {
        clearEcho();
        attachments.clear();
        mods.clear();
        for(Pellet p:pellets) layer.getChildren().remove(p.sprite);
        for(Pellet p:spawned) layer.getChildren().remove(p.sprite);
        pellets.clear();
        spawned.clear();
        burstRounds.clear();
        defeats.clear();
        layer.getChildren().removeAll(sniperTrails);
        sniperTrails.clear();
        for(Target target:targets) { target.burn=null; target.overheated=false; }
        markedTarget=heatTarget=null;
        heatStreak=0;
    }
    private enum Projectile { SATELLITE, NEEDLE, MAIN, BEE, SHRAPNEL, RICOCHET, SPLIT, RESONANCE_BEE, MIRROR, SEEKER, CHARGE }
    private static final class Pellet {
        final VolleyBudget volley;
        final boolean practice,critical;
        final Projectile kind;
        final boolean homing;
        boolean refraction;
        final ImageView sprite;
        final SniperTrail sniperTrail;
        final Rectangle clip=new Rectangle();
        final Set<Object> struck=Collections.newSetFromMap(new IdentityHashMap<>());
        final Point2D origin;
        Point2D point,direction;
        double remaining,age,damage,straightDistance;
        final double speed;
        final int pelletIndex;
        int bounces, penetrations;
        boolean delayedSplit, returning, customSprite;
        boolean returns() {
            return kind == Projectile.CHARGE || kind == Projectile.MAIN && volley.spec.trajectory()==WeaponMod.RETURN_PRISM;
        }
        AttachmentField.Trail trail;
        Target pursuit;
        WeaponMod source;
        double orbitUntil, splitDistance;
        Point2D orbitDirection;
        Set<Object> needleHits;
        SwitchCombo.Move impactMove;
        Pellet(VolleyBudget volley,boolean practice,boolean critical,double damage,ImageView sprite,
               Point2D origin,Point2D direction,int pelletIndex,Projectile kind,double range,boolean homing,
               double flightTime) {
            this.volley=volley; this.practice=practice; this.critical=critical;
            this.damage=damage;this.sprite=sprite;
            this.pelletIndex=pelletIndex;this.kind=kind;
            this.homing=homing || (kind!=Projectile.BEE && volley.spec.trajectory()==WeaponMod.MAGNET_STORM);
            this.refraction=volley.mirrorRefraction;
            this.origin=origin;this.point=origin;
            double projectileScale=kind==Projectile.SHRAPNEL?.50:1;
            Point2D combinedVelocity=direction.multiply(volley.spec.speed()*projectileScale)
                    .add(volley.launchVelocity);
            this.speed=combinedVelocity.magnitude();
            this.direction=this.speed<EPS?direction:combinedVelocity.normalize();
            ((Rotate)sprite.getTransforms().getFirst()).setAngle(
                    Math.toDegrees(Math.atan2(this.direction.getY(),this.direction.getX())));
            double lifetime=Double.isFinite(flightTime)
                    ? flightTime
                    : range/(volley.spec.speed()*projectileScale);
            remaining=lifetime*speed;
            sniperTrail = volley.spec.profile() == Profile.SNIPER && kind!=Projectile.CHARGE && kind!=Projectile.SEEKER
                    && kind!=Projectile.MIRROR ? new SniperTrail(speed) : null;
            sprite.setClip(clip);
            revealTrail();
        }
        void useSprite(Image image) {
            customSprite = true;
            sprite.setImage(image);
            sprite.setViewport(null);
            sprite.setFitWidth(image.getWidth());
            sprite.setFitHeight(image.getHeight());
            sprite.setX(-image.getWidth()*.5);
            sprite.setY(-image.getHeight()*.5);
            sprite.setClip(null);
        }
        void setFrame(Rectangle2D frame) {
            if (customSprite) return;
            if (sniperTrail == null) {
                sprite.setViewport(frame);
            } else {
                double width = sprite.getViewport().getWidth();
                sprite.setViewport(new Rectangle2D(
                        frame.getMaxX() - width, frame.getMinY(), width, frame.getHeight()));
            }
        }
        void revealTrail() {
            double left=Math.max(sprite.getX(),-straightDistance);
            clip.setX(left);clip.setY(sprite.getY());
            clip.setWidth(sprite.getX()+sprite.getFitWidth()-left);clip.setHeight(sprite.getFitHeight());
        }
        double radius() {
            return (kind==Projectile.BEE || kind==Projectile.SHRAPNEL?.75:1)*volley.spec.radius();
        }
        int bounceLimit() {
            return switch(kind) {
                case MAIN, SHRAPNEL -> volley.spec.bounces();
                case RICOCHET -> 1;
                default -> 0;
            };
        }
    }

    void useResonances(Predicate<WeaponMod.Theme> active) { resonance=active; }
    void setResonances(Set<WeaponMod.Theme> active) {
        resonances.clear();
        if(active!=null) resonances.addAll(active);
        resonance=theme -> resonances.contains(theme);
    }
    void setMirrorResonance(boolean enabled) { mirrorResonance=enabled; }
    void setLaunchVelocity(Point2D velocity) { launchVelocity=velocity==null?Point2D.ZERO:velocity; }
    void onResonanceEnergy(DoubleConsumer restore) { resonanceEnergy=restore==null?amount -> {}:restore; }
    void onBurstFire(Runnable callback) { burstFire=callback==null?()->{}:callback; }
    boolean resonance(WeaponMod.Theme theme) { return resonance.test(theme); }
    boolean burning(Object owner) {
        return targets.stream().anyMatch(target->target.owner==owner && target.burn!=null);
    }
    void cancelBurst() {
        for (BurstRound round : burstRounds)
            for (int i=0; i<round.volley.spec.branches(); i++) round.volley.finishMainRound();
        burstRounds.clear();
    }
    private record Defeat(Point2D at, Point2D direction, boolean fire, boolean hive) {}
    private static final class Flash {
        final Node node;
        final int frames;
        final PixelFxLayer.Strip strip;
        double age;
        Flash(Node node,int frames) { this.node=node; this.frames=frames; this.strip=null; }
        Flash(ImageView view,PixelFxLayer.Strip strip) {
            this.node=view; this.frames=strip.frames().length; this.strip=strip;
        }
    }
    private static void place(Node node,Point2D p) {
        node.setTranslateX(Math.rint(p.getX()));node.setTranslateY(Math.rint(p.getY()));
    }
    private ImageView sprite(PixelFxLayer.Strip strip,double scale,int heightAboveGround,double angle,Point2D p) {
        ImageView v=new ImageView(strip.image());
        v.setSmooth(false);
        Rectangle2D frame=strip.frames()[0];
        v.setViewport(frame);
        v.setFitWidth(frame.getWidth()*scale);v.setFitHeight(frame.getHeight()*scale);
        v.setX(-strip.originX()*scale);v.setY((heightAboveGround-strip.originY())*scale);
        v.getTransforms().add(new Rotate(Math.toDegrees(angle),0,0));
        place(v,p);layer.getChildren().add(v);return v;
    }

    void fire(Profile profile,boolean practice,Point2D feet,Point2D muzzle,double angle,SolidBounds door) {
        fire(ShotSpec.plain(profile),practice,feet,muzzle,angle,door);
    }
    void emitMuzzleResidue(boolean shotgun, Point2D muzzle, double barrelAngle) {
        if (visuals != null && visuals.get(VisualOptions.Channel.PARTICLES) == 0) return;
        var strip = PixelFxLayer.strip(shotgun ? "projectiles/muzzle-shotgun-residue" : "projectiles/muzzle-pistol-residue");
        var view = sprite(strip,HeldWeapon.FLASH_SCALE,HeldWeapon.SOURCE_BARREL_HEIGHT,barrelAngle,muzzle);
        view.setId("muzzle-residue");
        if (visuals != null) view.opacityProperty().bind(visuals.particlesProperty());
        addFlash(new Flash(view,strip));
    }
    void emitSniperMuzzleFlash(Point2D muzzle, double barrelAngle) {
        double flash = visuals == null ? 1 : visuals.get(VisualOptions.Channel.FLASH);
        if (flash > 0) sniperFlash(muzzle, barrelAngle, 1, flash);
    }
    void fire(ShotSpec spec,boolean practice,Point2D feet,Point2D muzzle,double angle,SolidBounds door) {
        fire(spec, practice, feet, muzzle, angle, door, false);
    }
    void fire(ShotSpec spec,boolean practice,Point2D feet,Point2D muzzle,double angle,SolidBounds door,
              boolean sniperScoped) {
        var move = spec.move();
        boolean sniperMove = move != null && spec.profile() == Profile.SNIPER;
        Target locked = spec.uses(SwitchCombo.Skill.RIPOSTE) || spec.uses(SwitchCombo.Skill.MARK)
                ? findTarget(move.target()) : null;
        if (locked != null) {
            Point2D delta = locked.center().subtract(muzzle);
            angle = Math.atan2(delta.getY(), delta.getX());
        }
        if(visuals!=null && shake!=null) {
            double strength=visuals.get(VisualOptions.Channel.SHAKE)*(spec.profile()==Profile.SHOTGUN ? 6 : 2.5);
            if(strength>0) shake.accept(angle,strength);
        }
        double beforeSpread = angle;
        if (spec.profile() == Profile.SMG
                || (spec.profile() == Profile.SNIPER && !sniperScoped && !sniperMove)) {
            angle += Math.toRadians((rolls.nextDouble() - .5) * spec.profile().spread);
        }
        int[] rolledDamage = new int[spec.profile().pellets];
        double weaponBasis = 0;
        for (int i = 0; i < rolledDamage.length; i++) {
            rolledDamage[i] = spec.profile().pelletDamage(rolls.nextDouble() - (move == null ? 0 : move.critBonus()));
            weaponBasis += rolledDamage[i] * spec.power();
        }
        double mainDamageMultiplier = spec.mainDamageMultiplier();
        weaponBasis *= mainDamageMultiplier * spec.burstCount() * spec.burstShare();
        VolleyBudget volley = new VolleyBudget(spec, weaponBasis, practice, mirrorResonance,
                sniperMove ? Point2D.ZERO : launchVelocity, overflowRetention);
        volley.shooter = feet.add(0,-10);
        if (spec.round() != null && spec.round().route() == SwitchCombo.Skill.RING) {
            // Check the threat at trigger pull. The sniper round itself may miss.
            for (Target enemy : targets) {
                if (enemy.enemy && enemy.center().distance(volley.shooter) <= 4*TILE
                        && visible(volley.shooter,enemy.center(),door)) {
                    spec.round().nearbyOnLaunch(enemy.owner);
                    break;
                }
            }
        }
        volley.scoped = sniperScoped && spec.profile() == Profile.SNIPER;
        if (!practice && battleSlot != null && spec.profile() != Profile.EMERGENCY) {
            volley.arcReady = battleSlot.active(BattleSlot.Result.ARC);
            if (battleSlot.launchBee()) launchHivePrize(feet,muzzle,angle,spec,door);
        }
        fireRolled(volley,feet,muzzle,angle,door,rolledDamage,locked);
        if (echo != null && spec.profile() != Profile.EMERGENCY) {
            var copy = volley.echo(echo.practice);
            copy.shooter = echo.feet.add(0,-10);
            var source = echo.muzzle();
            double direction = aimPoint == null ? echo.angle() : echo.shotAngle(aimPoint);
            if (locked != null) {
                var delta = locked.center().subtract(source);
                direction = Math.atan2(delta.getY(),delta.getX());
            }
            fireRolled(copy,echo.feet,source,direction+angle-beforeSpread,door,rolledDamage,locked);
            echo.flash();
        }
    }

    private void fireRolled(VolleyBudget volley, Point2D feet, Point2D muzzle, double angle,
                            SolidBounds door, int[] rolledDamage, Target locked) {
        ShotSpec spec = volley.spec;
        boolean practice = volley.practice;
        double mainDamageMultiplier = spec.mainDamageMultiplier();
        releaseRounds(volley,feet.add(0,-10),angle,door);
        if (locked != null && spec.uses(SwitchCombo.Skill.RIPOSTE)) {
            mods.launch(volley,feet.add(0,-10),muzzle,aimPoint,angle,door,null);
            // Resolve exactly one hit on the attacker. No ray test against walls or intervening bodies.
            Point2D at = locked.center();
            var pellet = createPellet(volley, practice, rolledDamage[0] > Profile.SNIPER.damage,
                    volley.basis * spec.bulletPower() * spec.directPower(), 0, muzzle, angle,
                    Projectile.MAIN, spec.flightDistance(), false);
            pellet.point = at;
            beam(muzzle, at, SNIPER_SILVER);
            contact(pellet, new Contact(1, locked, null, null), door);
            removePellet(pellet);
            return;
        }
        Contact barrel=trace(feet,muzzle.subtract(feet),practice,door,Set.of(),spec.radius(),spec.profile());
        Point2D start=barrel.fraction<=1?feet.interpolate(muzzle,barrel.fraction):muzzle;
        mods.launch(volley,feet.add(0,-10),start,aimPoint,angle,door,null);
        var move = spec.move();
        if (move != null) switch (move.skill()) {
            case FOCUS, MARK, STEADY, PIERCE -> SwitchComboFx.play(bodyCues,move,start,angle);
            default -> { }
        }
        for (int i = 0; i < rolledDamage.length; i++) {
            boolean critical = rolledDamage[i] > spec.profile().damage;
            double weaponDamage = rolledDamage[i] * spec.power() * spec.bulletPower()
                    * spec.directPower() * mainDamageMultiplier * spec.burstShare();
            if (spec.action()==WeaponMod.SHORT_BURST) {
                launchMainRound(volley,rolledDamage[i],start,angle,barrel,door);
                burstRounds.add(new BurstRound(time+.07,volley,rolledDamage[i],start,angle,barrel));
                burstRounds.add(new BurstRound(time+.14,volley,rolledDamage[i],start,angle,barrel));
            } else {
                for (int branch = 0; branch < spec.branches(); branch++) {
                    double dir = angle + Math.toRadians(spec.direction(i, branch));
                    var pellet = createPellet(volley, practice, critical, weaponDamage * spec.share(branch),
                            i, start, dir, Projectile.MAIN, spec.flightDistance(), false);
                    launch(pellet, barrel, door);
                }
            }
        }
        launchCompanions(volley,start,angle,barrel,door);
    }
    private void launchCompanions(VolleyBudget volley, Point2D start, double angle,
                                  Contact barrel, SolidBounds door) {
        var spec = volley.spec;
        boolean practice = volley.practice;
        for(int bee=0;bee<spec.extraBees();bee++) {
            launchBee(volley,practice,.30,start,angle+Math.toRadians((bee-1)*12*spec.spreadMultiplier()),barrel,door,false);
        }
        if(spec.launchesHomingBee()) launchBee(volley,practice,.50,start,angle,barrel,door,true);
        for(int bee=0;bee<spec.scheduledBees();bee++) {
            double offset=spec.profile()==Profile.SHOTGUN
                    ? spec.profile().offsetDegrees(bee)*spec.spreadMultiplier() : 0;
            launchBee(volley,practice,.25,start,angle+Math.toRadians(offset),barrel,door,false);
        }
    }
    private void launchMainRound(VolleyBudget volley,int roll,Point2D start,double angle,
                                 Contact barrel,SolidBounds door) {
        ShotSpec spec=volley.spec;
        boolean critical=roll>spec.profile().damage;
        double damage=roll*spec.power()*spec.bulletPower()*spec.directPower()
                *spec.mainDamageMultiplier()*spec.burstShare();
        for(int branch=0;branch<spec.branches();branch++) {
            double dir=angle+Math.toRadians(spec.direction(0,branch));
            var pellet=createPellet(volley,volley.practice,critical,damage*spec.share(branch),
                    0,start,dir,Projectile.MAIN,spec.flightDistance(),false);
            launch(pellet,barrel,door);
        }
    }
    private SwitchCombo.Move lastPursuit;

    // The burst shares a single proc budget. Its rounds do not start another technique.
    VolleyBudget automaticVolley(SwitchCombo.Move move, ShotSpec spec, boolean practice,
                                 VolleyBudget.AutomaticEffects effects) {
        double basis = move.skill().to == Profile.SHOTGUN ? (move.perfect() ? 8 : 5)
                : (move.skill() == SwitchCombo.Skill.EXECUTE ? 6 : spec.profile().damage);
        var volley = new VolleyBudget(spec, basis * spec.power() * spec.directPower(), practice,
                mirrorResonance, Point2D.ZERO, overflowRetention);
        volley.automatic = effects;
        return volley;
    }

    boolean fireAutomatic(SwitchCombo.Move move, VolleyBudget volley, Point2D feet, Point2D muzzle,
                          double angle, SolidBounds door) {
        boolean fired = automaticRound(move,volley,feet,muzzle,angle,door);
        if (fired && echo != null && automaticRound(move,volley.echo(echo.practice),echo.feet,echo.muzzle(),echo.angle(),door))
            echo.flash();
        return fired;
    }

    private boolean automaticRound(SwitchCombo.Move move, VolleyBudget volley, Point2D feet, Point2D muzzle,
                                   double angle, SolidBounds door) {
        var skill = move.skill();
        var spec = volley.spec;
        boolean practice = volley.practice;
        if (skill.to == Profile.SHOTGUN) {
            releaseRounds(volley,feet.add(0,-10),angle,door);
            mods.launch(volley,feet.add(0,-10),muzzle,aimPoint,angle,door,move);
            shockwave(move, volley, feet, angle, door);
            return true;
        }
        Target lock = findTarget(move.target());
        if (skill == SwitchCombo.Skill.EXECUTE) {
            double threshold = SwitchCombo.EXECUTE_HEALTH;
            lock = targets.stream().filter(t -> t.enemy && t.healthFraction.getAsDouble() <= threshold
                            && t.center().distance(muzzle) <= spec.flightDistance() && visible(muzzle,t.center(),door))
                    .min(Comparator.comparingDouble(t -> t.owner == move.target() ? 0 : t.center().distance(muzzle)))
                    .orElse(null);
            if (lock == null) return false;
        }
        releaseRounds(volley,feet.add(0,-10),angle,door);
        boolean pursuit = skill == SwitchCombo.Skill.PURSUIT;
        if (lock != null && skill != SwitchCombo.Skill.BURST) {
            var aim = lock.center().subtract(muzzle);
            angle = Math.atan2(aim.getY(),aim.getX());
        }
        double damage = volley.basis * spec.bulletPower();
        Contact barrel = trace(feet,muzzle.subtract(feet),practice,door,Set.of(),spec.radius(),skill.to);
        Point2D start = barrel.fraction <= 1 ? feet.interpolate(muzzle,barrel.fraction) : muzzle;
        mods.launch(volley,feet.add(0,-10),start,aimPoint,angle,door,null);
        switch (skill) {
            case BURST, COUNTER -> SwitchComboFx.play(bodyCues,move,start,angle);
            case PURSUIT -> {
                if (lock != null && move != lastPursuit) {
                    SwitchComboFx.play(bodyCues,move,lock.center(),angle);
                    lastPursuit = move;
                }
            }
            default -> { }
        }
        for (int branch=0; branch<spec.branches(); branch++) {
            // Fixed technique counts replace the short-burst action. Keep the centerline.
            double dir = angle + Math.toRadians(spec.direction(0,branch,spec.burstCount()/2));
            var pellet = createPellet(volley,practice,false,damage*spec.share(branch),-1,start,dir,
                    Projectile.MAIN,spec.flightDistance(),false);
            if (pursuit) pellet.pursuit = lock;
            if (skill == SwitchCombo.Skill.EXECUTE) pellet.impactMove = move;
            launch(pellet,barrel,door);
        }
        launchCompanions(volley,start,angle,barrel,door);
        return true;
    }

    private void shockwave(SwitchCombo.Move move, VolleyBudget volley, Point2D feet, double angle, SolidBounds door) {
        SwitchComboFx.play(cues,move,feet,angle);
        boolean ring = move.skill() == SwitchCombo.Skill.RING;
        boolean parry = move.skill() == SwitchCombo.Skill.WAVE;
        double radius = move.radiusTiles() * TILE * volley.spec.range() / Profile.SHOTGUN.range;
        double halfAngle = Math.toRadians(move.angle() * .5);
        Point2D origin = feet.add(0,-10);
        Point2D forward = new Point2D(Math.cos(angle),Math.sin(angle));
        double damage = volley.basis * volley.spec.bulletPower();
        for (Target target : List.copyOf(targets)) {
            Point2D at = target.center();
            Point2D delta = at.subtract(origin);
            if (delta.magnitude() > radius || delta.dotProduct(forward) < delta.magnitude()*Math.cos(halfAngle)
                    || !visible(origin,at,door) || !targets.contains(target)) continue;
            var direction = delta.normalize();
            if (target.deflects.test(direction, volley)) continue;
            // Area damage applies in full to every victim. Only the ancillary effects share a budget.
            if (applyAllocated(volley,target,modifiedDamage(volley,target,damage),direction,false) <= 0) continue;
            mods.impact(volley,target,at,direction,origin,door);
            onImpact(new Impact(volley,origin,at,direction),target,door);
            if (target.owner instanceof GrassEnemy mob)
                mob.pushMagnetic(direction.multiply(TILE * (parry ? 2 : 1) * (move.perfect() ? 1 : .6)));
            spark(at,hitSpark,direction);
        }
        int rays = ring ? 24 : 13;
        for (int i=0; i<rays; i++) {
            double a=angle-halfAngle+2*halfAngle*i/(ring ? rays : rays-1);
            Point2D ray=new Point2D(Math.cos(a), Math.sin(a)).multiply(radius);
            double fraction=door == null ? 1 : Math.min(1,door.hit(origin.getX(),origin.getY(),ray.getX(),ray.getY()));
            for (SolidBounds wall : walls)
                fraction=Math.min(fraction,wall.hit(origin.getX(),origin.getY(),ray.getX(),ray.getY()));
            beam(origin,origin.add(ray.multiply(fraction)),move.perfect()?Color.web("#ffce70"):SNIPER_BLUE);
        }
    }

    void switchAfterimage(Point2D muzzle, double angle) {
        double strength = visuals == null ? 1 : visuals.get(VisualOptions.Channel.FLASH);
        if (strength <= 0) return;
        var streak = new Group();
        for (int i=0; i<3; i++) {
            var trace = new Rectangle(-16+i*3, -2-i*3, 19-i*4, 2);
            trace.setFill(Color.web(i==0 ? "#fff7d1" : "#ffbd58",strength*(1-.3*i)));
            streak.getChildren().add(trace);
        }
        streak.getTransforms().add(new Rotate(Math.toDegrees(angle),0,0));
        place(streak,muzzle);
        layer.getChildren().add(streak);
        addFlash(new Flash(streak,5));
    }

    void beam(Point2D from, Point2D to, Color color) {
        if (visuals != null && visuals.get(VisualOptions.Channel.PARTICLES) == 0) return;
        var line = new javafx.scene.shape.Line(from.getX(),from.getY(),to.getX(),to.getY());
        line.setStroke(color);
        line.setOpacity(.75);
        layer.getChildren().add(line);
        addFlash(new Flash(line,5));
    }
    // The bonus bee has its own damage budget and never consumes an attachment proc.
    private void launchHivePrize(Point2D feet, Point2D muzzle, double angle, ShotSpec spec, SolidBounds door) {
        double damage = spec.baseDamage() * .5;
        var beeSpec = new ShotSpec(Profile.PISTOL,null,null,1,320,false);
        var budget = budget(beeSpec, damage, false);
        var barrel = trace(feet,muzzle.subtract(feet),false,door,Set.of(),1,Profile.PISTOL);
        var start = barrel.fraction <= 1 ? feet.interpolate(muzzle,barrel.fraction) : muzzle;
        var bee = createPellet(budget,false,false,damage,-1,start,angle,Projectile.BEE,220,true);
        bee.sprite.setImage(tracerImage(WeaponMod.HOMING_BEE));
        bee.pursuit = nearbyEnemies(start,220,door).stream().findFirst().orElse(null);
        launch(bee,barrel,door);
    }

    private void launchBee(VolleyBudget volley,boolean practice,double ratio,Point2D start,double angle,
                           Contact barrel,SolidBounds door,boolean homing) {
        var spec=volley.spec;
        var pellet=createPellet(volley,practice,false,spec.baseDamage()*ratio*spec.bulletPower(),-1,start,angle,
                Projectile.BEE,spec.flightDistance(),homing);
        pellet.source=homing?WeaponMod.HOMING_BEE:spec.trajectory();
        pellet.useSprite(AttachmentIcons.BEE);
        launch(pellet,barrel,door);
    }
    private Pellet createPellet(VolleyBudget volley,boolean practice,boolean critical,double damage,int pelletIndex,
                                Point2D start,double angle,Projectile kind,double range,boolean homing) {
        return createPellet(volley,practice,critical,damage,pelletIndex,start,angle,kind,range,homing,Double.NaN);
    }
    private Pellet createPellet(VolleyBudget volley,boolean practice,boolean critical,double damage,int pelletIndex,
                                Point2D start,double angle,Projectile kind,double range,boolean homing,double flightTime) {
        double scale=kind==Projectile.BEE || kind==Projectile.SHRAPNEL?.75:volley.spec.radius();
        ImageView view=sprite(tracer,scale*.5,0,angle,start);
        if (volley.spec.profile() == Profile.SNIPER) {
            view.setImage(sniperTracer());
            double xScale = scale * .48, yScale = scale * .15;
            Rectangle2D frame = tracer.frames()[0];
            double left = tracer.originX() - SNIPER_HEAD_PIXELS_BEHIND;
            double width = frame.getWidth() - left;
            view.setViewport(new Rectangle2D(frame.getMinX() + left, frame.getMinY(), width, frame.getHeight()));
            view.setFitWidth(width * xScale);
            view.setFitHeight(frame.getHeight() * yScale);
            view.setX(-SNIPER_HEAD_PIXELS_BEHIND * xScale);
            view.setY(-tracer.originY() * yScale);
        } else {
            view.setImage(tracerImage(volley.spec.burning() ? WeaponMod.LAST_CHAMBER : volley.spec.trajectory()));
        }
        Point2D direction=new Point2D(Math.cos(angle),Math.sin(angle));
        var pellet=new Pellet(volley,practice,critical,damage,view,start,direction,pelletIndex,kind,range,homing,flightTime);
        if (kind==Projectile.MAIN && volley.spec.trajectory()==WeaponMod.RETURN_PRISM) {
            pellet.damage *= .8;
            pellet.useSprite(AttachmentIcons.PRISM);
        }
        if (volley.spec.action()==WeaponMod.ALTERNATOR) {
            view.setScaleY(volley.spec.power()>=1?1.6:.65);
            if (volley.spec.power()<1) view.setOpacity(.55);
        }
        if (volley.spec.thirdCharge()) view.setImage(tracerImage(WeaponMod.PIERCE));
        if (volley.isEcho()) view.setOpacity(view.getOpacity()*.65);
        pellet.delayedSplit = kind==Projectile.MAIN && volley.spec.splitsInFlight();
        return pellet;
    }
    private void launch(Pellet pellet,Contact barrel,SolidBounds door) {
        if(pellet.kind==Projectile.BEE) GameSound.HIVE_BEE.play();
        deflectOnLaunch(pellet,door);
        if(barrel.fraction<=1 && (barrel.target==null || targets.contains(barrel.target))
                && !contact(pellet,barrel,door)) {
            removePellet(pellet);
            return;
        }
        pellets.add(pellet);
    }
    private void removePellet(Pellet pellet) {
        layer.getChildren().remove(pellet.sprite);
        if (pellet.pelletIndex >= 0) pellet.volley.finishMainRound();
    }

    private record Contact(double fraction,Target target,SolidBounds wall, Runnable wallAction) {}
    private static SolidBounds padded(SolidBounds b,double r) {
        return r==0?b:new SolidBounds(b.x()-r,b.y()-r,b.width()+2*r,b.height()+2*r);
    }
    private Contact trace(Point2D from,Point2D delta,boolean practice,SolidBounds door,Set<Object> skip,double r,Profile profile) {
        double x=from.getX(),y=from.getY(),dx=delta.getX(),dy=delta.getY();
        double nearest=practice?RANGE.exit(x,y,dx,dy):Double.POSITIVE_INFINITY;
        SolidBounds surface=null;
        Runnable wallAction=null;
        if(door!=null) {
            SolidBounds b=padded(door,r);
            double t=b.hit(x,y,dx,dy);
            if(t<nearest) { nearest=t; surface=b; }
        }
        for(SolidBounds wall:walls) {
            double t=wall.x()-r>Math.max(x,x+dx) || wall.x()+wall.width()+r<Math.min(x,x+dx)
                    || wall.y()-r>Math.max(y,y+dy) || wall.y()+wall.height()+r<Math.min(y,y+dy)
                    ? Double.POSITIVE_INFINITY : padded(wall,r).hit(x,y,dx,dy);
            if(t<nearest) { nearest=t; surface=padded(wall,r); wallAction=reactiveWalls.get(wall); }
        }
        for (var plate : shootablePlates.entrySet()) {
            double t = padded(plate.getKey(),r).hit(x,y,dx,dy);
            if (t < nearest) {
                nearest=t;
                surface=null;
                wallAction=() -> plate.getValue().accept(profile);
            }
        }
        Target hit=null;
        for(Target target:targets) {
            if(skip.contains(target.owner) || target.owner instanceof PenetrationGroup g && g.penetrationGroup()!=null && skip.contains(g.penetrationGroup())) continue;
            double t=padded(target.box.get(),r).hit(x,y,dx,dy);
            if(t<nearest) { nearest=t; hit=target; surface=null; }
        }
        return new Contact(nearest,hit,surface,hit==null?wallAction:null);
    }
    boolean visible(Point2D a,Point2D b,SolidBounds door) {
        double dx=b.getX()-a.getX(),dy=b.getY()-a.getY();
        if(door!=null && door.hit(a.getX(),a.getY(),dx,dy)<=1) return false;
        for(SolidBounds wall:walls) if(wall.hit(a.getX(),a.getY(),dx,dy)<=1) return false;
        return true;
    }
    private Target nearestVisible(Pellet pellet,SolidBounds door) {
        double range=pellet.kind==Projectile.SEEKER ? pellet.remaining : Math.min(pellet.remaining,TRACKING_RADIUS);
        double nearest=Double.POSITIVE_INFINITY;
        Target found=null;
        for(Target t:targets) {
            if(pellet.struck.contains(t.owner) || pellet.kind==Projectile.SEEKER && !pellet.practice && !t.enemy) continue;
            Point2D center=t.center();
            double distance=pellet.point.distance(center);
            if(distance<=range && distance<nearest && visible(pellet.point,center,door)) {
                nearest=distance;
                found=t;
            }
        }
        return found;
    }
    private void deflectOnLaunch(Pellet pellet,SolidBounds door) {
        if(pellet.kind==Projectile.BEE || pellet.volley.spec.trajectory()!=WeaponMod.SEEK) return;
        Target target=nearestVisible(pellet,door);
        if(target==null) return;
        double angle=Math.atan2(pellet.direction.getY(),pellet.direction.getX());
        Point2D delta=target.center().subtract(pellet.point);
        double turn=Math.atan2(delta.getY(),delta.getX())-angle;
        turn=Math.atan2(Math.sin(turn),Math.cos(turn));
        double direction=angle+Math.clamp(turn,-Math.PI/9,Math.PI/9);
        orient(pellet,new Point2D(Math.cos(direction),Math.sin(direction)));
    }

    void update(double dt,SolidBounds door) {
        time+=dt;
        mods.update(time,dt,playerCenter,door);
        if (echo != null && !echo.advance(dt)) clearEcho();
        firePatches.removeIf(patch -> {
            patch.remaining -= dt;
            patch.nextDamage -= dt;
            if (patch.nextDamage <= 1e-9) {
                patch.nextDamage += .5;
                for (Target target : List.copyOf(targets)) {
                    Point2D center = target.center();
                    if (target.enemy && center.distance(patch.point) <= 7 + RoomLandscape.TILE / 4.0
                            && visible(patch.point, center, door))
                        target.apply(2, Point2D.ZERO, false, null, DamageSource.TRAP);
                }
            }
            patch.view.setOpacity(Math.max(0, patch.remaining / 1.5));
            if (patch.remaining > 1e-9) return false;
            layer.getChildren().remove(patch.view);
            return true;
        });
        while(!burstRounds.isEmpty() && burstRounds.peek().at<=time+1e-9) {
            BurstRound round=burstRounds.remove();
            launchMainRound(round.volley,round.damage,round.start,round.angle,round.barrel,door);
            if (!round.volley.isEcho()) burstFire.run();
        }
        feedback.update(dt);
        effects.update(dt);
        cues.update(dt);
        bodyCues.update(dt);
        slotCues.update(dt);
        for (var ritual : List.copyOf(altarRituals)) {
            if (!ritual.advance(dt)) altarRituals.remove(ritual);
        }
        for (var toll : List.copyOf(trialTolls)) {
            if (!toll.advance(dt)) trialTolls.remove(toll);
        }
        for (var forge : List.copyOf(forgeRituals)) {
            if (!forge.advance(dt)) forgeRituals.remove(forge);
        }
        numbers.update(dt);
        flashes.removeIf(f->{
            f.age+=dt;
            int frame=(int)(f.age*(f.strip==null?30:f.strip.fps()));
            if(frame>=f.frames) {layer.getChildren().remove(f.node);return true;}
            if(f.strip!=null) ((ImageView)f.node).setViewport(f.strip.frames()[frame]);
            else f.node.setOpacity(1-frame/(double)f.frames);
            return false;
        });
        for(Target target:List.copyOf(targets)) {
            if(target.burn!=null && time+1e-9>=target.burnAt) {
                VolleyBudget burn=target.burn;
                if (target.burnRatio>0) {
                    attachmentDamage(burn,target,burn.spec.baseDamage()*target.burnRatio,Point2D.ZERO);
                    target.burn=null;
                    target.burnRatio=0;
                } else if (burn.spec.burning()) {
                    // Keep the marker visible to fire resonance during lethal burn damage.
                    attachmentDamage(burn,target,burn.spec.profile().damage*burn.spec.profile().pellets
                            *(burn.isEcho() ? .4 : 1)*.2,Point2D.ZERO);
                    target.burn=null;
                } else {
                    target.burn=null;
                    deal(burn,target,burn.spec.baseDamage()*.10,Point2D.ZERO,false);
                }
            }
        }
        pellets.addAll(spawned);
        spawned.clear();
        pellets.removeIf(p->{
            boolean keep=advance(p,dt,door);
            if(!keep) removePellet(p);
            return !keep;
        });
        attachments.update(time,dt,door);
        sniperTrails.removeIf(trail -> {
            if (trail.redraw(time)) return false;
            layer.getChildren().remove(trail);
            return true;
        });
    }

    private record BurstRound(double at, VolleyBudget volley, int damage, Point2D start,
                              double angle, Contact barrel) {}
    void updateMagneticField(double dt,Point2D feet,SolidBounds door,boolean equipped) {
        if(!equipped) {
            if(magneticRing!=null) {
                layer.getChildren().remove(magneticRing);
                magneticRing=null;
            }
            magneticClock=0;
            return;
        }
        if(magneticRing==null) {
            int radius = 3*TILE;
            var orbit = new Circle(radius,Color.TRANSPARENT);
            orbit.setStroke(ModFx.GOLD);
            orbit.getStrokeDashArray().setAll(3.0,5.0);
            magneticRing = new Group(orbit);
            for (int y : new int[]{-radius,radius}) {
                var pole = new Rectangle(-4,y-1,8,2);
                pole.setFill(Color.WHITE);
                magneticRing.getChildren().add(pole);
            }
            var positive = new Rectangle(-1,-radius-4,2,8);
            positive.setFill(Color.WHITE);
            magneticRing.getChildren().add(positive);
            layer.getChildren().addFirst(magneticRing);
        }
        place(magneticRing,feet);
        magneticClock+=dt;
        if(magneticClock+1e-9>=1) {
            magneticClock%=1;
            boolean pushed=false;
            for(Target target:targets) {
                if(target.owner instanceof GrassEnemy mob && !mob.elite && mob.feet.distance(feet)<=3*TILE
                        && visible(feet,mob.feet,door)) {
                    Point2D away=mob.feet.subtract(feet);
                    mob.pushMagnetic(away.normalize().multiply(TILE*2));
                    if(away.magnitude()>EPS) pushed=true;
                }
            }
            if(pushed) {
                GameSound.MAGNET_PULSE.play();
                mods.fx.spray(feet,ModFx.GOLD,3*TILE);
                cues.play("explosions/implosion",feet.getX(),feet.getY(),88,.32,0,.55);
            }
        }
        magneticRing.setOpacity(.20+.45*Math.pow(magneticClock,4));
    }
    void modBeam(VolleyBudget volley,Point2D from,Point2D sight,double offset,double ratio,ModLink link,SolidBounds door) {
        var aim=sight.subtract(from);
        var dir=ModFx.unit(Math.atan2(aim.getY(),aim.getX())+offset);
        double length=volley.spec.flightDistance();
        for (int bounce=0;bounce<=2 && length>EPS;bounce++) {
            var ray=dir.multiply(length);
            var hit=trace(from,ray,volley.practice,door,Set.of(),0,volley.spec.profile());
            var at=from.add(ray.multiply(Math.min(1,hit.fraction)));
            if (link==ModLink.MATRIX) arc(from,at);
            else beam(from,at,link==ModLink.KALEIDOSCOPE?ModFx.JADE:ModFx.ICE);
            if (hit.fraction>1) return;
            mods.fx.spray(at,ModFx.ICE,9);
            if (hit.target!=null) {
                if (!attachmentDamage(volley,hit.target,volley.spec.baseDamage()*ratio,dir)) return;
                if (link==ModLink.MATRIX) mods.thunder(volley,at);
                if (link==ModLink.JUDGE && bounce>0 && !nearby(at,hit.target,3*TILE,door).isEmpty()) {
                    mods.discovered.accept(link);
                    arcBurst(new Impact(volley,from,at,dir),hit.target,door);
                }
                return;
            }
            if (link!=ModLink.JUDGE || hit.wall==null) return;
            double x=Math.min(Math.abs(at.getX()-hit.wall.x()),Math.abs(at.getX()-hit.wall.x()-hit.wall.width()));
            dir=x<EPS?new Point2D(-dir.getX(),dir.getY()):new Point2D(dir.getX(),-dir.getY());
            from=at.add(dir.multiply(EPS));
            length*=1-hit.fraction;
        }
    }
    void orbit(VolleyBudget v,Point2D at,double angle,Point2D sight) {
        var p=createPellet(v,v.practice,false,v.spec.baseDamage()*.25,-1,at,angle,Projectile.SATELLITE,
                v.spec.flightDistance(),false);
        p.useSprite(AttachmentIcons.SHARD);
        p.orbitDirection=p.direction;
        if (v.spec.linked(ModLink.TWIN) && at.distance(sight)>EPS) {
            p.splitDistance=at.distance(sight);
            p.orbitDirection=sight.subtract(at).normalize();
        }
        spawned.add(p);
    }
    void needles(VolleyBudget v,Point2D at,Object original) {
        var hits=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
        if (original!=null) hits.add(original);
        mods.fx.spray(at,ModFx.GOLD,26);
        for (int i=0;i<8;i++) {
            var p=createPellet(v,v.practice,false,v.spec.baseDamage()*.15,-1,at,i*Math.PI/4,
                    Projectile.NEEDLE,3*TILE,false);
            p.useSprite(AttachmentIcons.SHARD);
            p.needleHits=hits;
            if (original!=null) p.struck.add(original);
            spawned.add(p);
        }
    }

    private void releaseRounds(VolleyBudget volley, Point2D from, double angle, SolidBounds door) {
        int count = volley.spec.storedRounds();
        for (int i=0;i<count;i++)
            seeker(volley,from,angle+(i-(count-1)*.5)*.18,.4,WeaponMod.REVERSAL,door);
    }

    void seeker(VolleyBudget volley, Point2D from, double angle, double ratio, WeaponMod mod, SolidBounds door) {
        double radius = Math.max(6*TILE,volley.spec.flightDistance());
        var shot = createPellet(volley,volley.practice,false,volley.spec.baseDamage()*ratio,-1,from,angle,
                Projectile.SEEKER,radius,true);
        shot.source=mod;
        shot.useSprite(mod.theme==WeaponMod.Theme.HIVE ? AttachmentIcons.BEE : AttachmentIcons.SHARD);
        var close = seekerTargets(from,radius,door,volley.practice);
        if (!close.isEmpty()) shot.pursuit = mod==WeaponMod.PREDATORY
                ? close.stream().min(Comparator.comparingDouble(t -> t.healthFraction.getAsDouble())).orElseThrow()
                : close.getFirst();
        if (mod==WeaponMod.HIGH_FREQUENCY) {
            shot.orbitUntil=.12;
            shot.orbitDirection=ModFx.unit(angle);
        }
        spawned.add(shot);
    }

    private boolean turnBack(Pellet p) {
        if (p.returning) return false;
        p.returning = true;
        p.refraction = false;
        p.pursuit = null;
        p.struck.clear();
        if (p.kind == Projectile.MAIN) p.damage *= .60/.80;
        p.remaining = p.volley.spec.flightDistance()+12*TILE;
        p.straightDistance = 0;
        if (p.kind == Projectile.MAIN) impactSpark(p,wallSpark);
        return steerHome(p);
    }

    private Point2D home(Pellet p) {
        return playerCenter == null ? p.origin : playerCenter;
    }

    private boolean steerHome(Pellet p) {
        var back = home(p).subtract(p.point);
        if (back.magnitude() <= EPS) return false;
        orient(p,back.normalize());
        return true;
    }

    private List<Target> seekerTargets(Point2D from,double radius,SolidBounds door,boolean practice) {
        if (!practice) return nearbyEnemies(from,radius,door);
        return targets.stream().filter(t -> t.center().distance(from)<=radius && visible(from,t.center(),door))
                .sorted(Comparator.comparingDouble(t -> t.center().distance(from))).toList();
    }

    private void mirrorFromWall(Pellet p, SolidBounds door) {
        Point2D start = p.point.subtract(p.direction.multiply(EPS));
        var close = seekerTargets(start,6*TILE,door,p.practice);
        if (close.isEmpty()) return;
        var delta = close.getFirst().center().subtract(start);
        var mirror = createPellet(p.volley,p.practice,false,p.damage*.60,-1,start,
                Math.atan2(delta.getY(),delta.getX()),Projectile.MIRROR,6*TILE,false);
        mirror.useSprite(AttachmentIcons.SHARD);
        mirror.refraction = false;
        orient(mirror,delta.normalize());
        mirror.remaining = 6*TILE;
        spawned.add(mirror);
        GameSound.RICOCHET.play();
    }

    private boolean advance(Pellet p,double dt,SolidBounds door) {
        if (p.returning && !steerHome(p)) return false;
        if (p.kind==Projectile.MAIN) {
            var adjusted=mods.steer(p.volley,p.point,p.direction,door);
            if (adjusted!=p.direction) orient(p,adjusted);
        }
        if (p.kind==Projectile.SEEKER && p.age<p.orbitUntil) {
            p.age+=dt;
            var offset=ModFx.unit(p.age*32).multiply(10*p.orbitDirection.getX());
            var next=p.origin.add(offset);
            if (visible(p.point,next,door) && visible(p.origin,next,door)) p.point=next;
            place(p.sprite,p.point);
            return true;
        }
        if (p.kind==Projectile.SATELLITE && p.orbitDirection!=null) {
            double distance=p.straightDistance+p.speed*dt;
            if (p.volley.orbitTarget!=null) p.struck.add(p.volley.orbitTarget);
            if (p.splitDistance>0 && distance>=p.splitDistance && p.splitDistance<=p.straightDistance+p.remaining) {
                var at=p.origin.add(p.orbitDirection.multiply(p.splitDistance));
                if (visible(p.point,at,door)) {
                    mods.discovered.accept(ModLink.TWIN);
                    mods.fx.spray(at,ModFx.GOLD,15);
                    for (double a:new double[]{-.35,.35}) {
                        var child=createPellet(p.volley,p.practice,false,p.damage,-1,at,
                                Math.atan2(p.orbitDirection.getY(),p.orbitDirection.getX())+a,
                                Projectile.SATELLITE,p.remaining,false);
                        child.struck.addAll(p.struck);
                        child.useSprite(AttachmentIcons.SHARD);
                        spawned.add(child);
                    }
                    return false;
                }
            }
            if (p.volley.orbitTarget==null) {
                var side=new Point2D(-p.orbitDirection.getY(),p.orbitDirection.getX());
                var next=p.origin.add(p.orbitDirection.multiply(distance)).add(side.multiply(6*Math.sin(distance*.12)));
                orient(p,next.subtract(p.point).normalize());
                beam(p.point,next,ModFx.GOLD);
            } else orient(p,p.orbitDirection);
        }
        Target guidance=null;
        if (p.pursuit != null && targets.contains(p.pursuit) && visible(p.point,p.pursuit.center(),door))
            guidance = p.pursuit;
        double trackingRange=Math.min(p.remaining,TRACKING_RADIUS);
        if(p.kind==Projectile.BEE && p.volley.spec.impact()==WeaponMod.QUEEN_MARK && markedTarget!=null
                && time<markedUntil && p.point.distance(markedTarget.center())<=trackingRange
                && visible(p.point,markedTarget.center(),door)) guidance=markedTarget;
        boolean refracting=p.refraction && guidance==null;
        p.refraction=false;
        if(guidance==null && (refracting || p.homing)) guidance=nearestVisible(p,door);
        if(guidance!=null) {
            Point2D direction=guidance.center().subtract(p.point).normalize();
            if(direction.magnitude()>0) {
                if(refracting && p.direction.distance(direction)>1e-9) GameSound.RICOCHET.play();
                orient(p,direction);
            }
        }
        double step=p.speed*dt;
        double segmentStart = time - dt;
        while(step>EPS && p.remaining>EPS) {
            double length = Math.min(step,p.remaining);
            if (p.returning) length = Math.min(length,p.point.distance(home(p)));
            Point2D delta=p.direction.multiply(length);
            Contact hit=trace(p.point,delta,p.practice,door,p.struck,p.radius(),p.volley.spec.profile());
            double travel=length*Math.min(1,hit.fraction);
            Point2D next = p.point.add(p.direction.multiply(travel));
            if (p.sniperTrail != null && travel > EPS) {
                double segmentEnd = segmentStart + travel / p.speed;
                if (p.sniperTrail.getParent() == null) {
                    layer.getChildren().add(p.sniperTrail);
                    sniperTrails.add(p.sniperTrail);
                }
                p.sniperTrail.record(p.point, next, segmentStart, segmentEnd);
                segmentStart = segmentEnd;
            }
            if (p.kind==Projectile.MAIN && travel>EPS)
                p.trail = attachments.path(p.volley,p.trail,p.point,next,time,door);
            p.point=next;
            p.remaining-=travel; step-=travel; p.straightDistance+=travel;
            if (p.delayedSplit && p.straightDistance>=4*TILE) {
                splitDelayed(p,door);
                return false;
            }
            if(hit.fraction<=1 && !contact(p,hit,door)) return false;
            if (p.returning && p.point.distance(home(p)) <= EPS) return false;
            if (p.remaining<=EPS && p.returns() && !turnBack(p)) return false;
        }
        if(p.remaining<=EPS) return false;
        if (p.customSprite && p.sprite.getImage()==AttachmentIcons.BEE) {
            p.sprite.setScaleY(.87+.23*Math.cos(p.age*80));
            if ((int)(p.age*30)!=(int)((p.age+dt)*30))
                mods.fx.fan(p.point,ModFx.HIVE,5,Math.atan2(-p.direction.getY(),-p.direction.getX()),1.2,false);
        }
        p.age+=dt;p.revealTrail();
        p.setFrame(tracer.frames()[(int)(p.age*tracer.fps())%tracer.frames().length]);
        place(p.sprite,p.point);
        return true;
    }
    private boolean contact(Pellet p,Contact hit,SolidBounds door) {
        ShotSpec spec=p.volley.spec;
        if(hit.target!=null) {
            Target target=hit.target;
            SolidBounds body = target.box.get();
            SolidBounds surface=padded(body,p.radius());
            if (p.kind != Projectile.BEE && spec.impact() == WeaponMod.FUSE
                    && p.origin.distance(target.center()) <= 3 * TILE) {
                target.shieldBreak.run();
            }
            // Intercept before claiming resonance, character damage or volley headroom.
            if (target.deflects.test(p.direction, p.volley)) return false;
            p.struck.add(target.owner);
            double damage=p.damage;
            boolean resonanceCritical=resonance(WeaponMod.Theme.PRISM)
                    && (spec.trajectory()==WeaponMod.SPLITTER || p.kind==Projectile.SHRAPNEL)
                    && p.volley.markResonanceHit(target.owner);
            if(resonanceCritical) damage*=2;
            if (p.kind==Projectile.SATELLITE || p.kind==Projectile.NEEDLE) {
                if (p.needleHits==null || p.needleHits.add(target.owner)) {
                    attachmentDamage(p.volley,target,damage,p.direction);
                    mods.fx.spray(p.point,ModFx.GOLD,8);
                }
                return false;
            }
            if(p.kind!=Projectile.BEE && spec.impact()==WeaponMod.PRECISION && spec.profile()==Profile.PISTOL
                    && p.origin.distance(target.center())<=spec.profile().range*.20) damage*=.60;
            int sniperBonus = p.volley.impactClaimed() ? 0 : spec.sniperImpactBonus(p.bounces > 0);
            damage *= 1 + sniperBonus / 100.0;
            if (p.kind==Projectile.SEEKER || p.kind==Projectile.CHARGE || p.kind==Projectile.MIRROR) {
                double actual = applyAllocated(p.volley,target,modifiedDamage(p.volley,target,damage),p.direction,false);
                if (actual > 0) {
                    impactSpark(p,hitSpark);
                    if (p.source!=null && p.source.theme==WeaponMod.Theme.HIVE) {
                        mods.fx.spray(p.point,ModFx.HIVE,11);
                        mods.beeHit(p.volley,target,p.point,p.source,door);
                    }
                }
                return p.kind == Projectile.CHARGE;
            }
            double characterDamage = p.returning ? 0 : p.volley.claimCharacterDamage(target.owner, p.pelletIndex, p.critical);
            double actual=deal(p.volley,target,damage,p.direction,p.critical || resonanceCritical,characterDamage);
            if (actual <= 0) return false;
            var impact = p.volley.comboImpactShown ? null : p.impactMove;
            if (p.pelletIndex >= 0 && !p.volley.comboImpactShown
                    && (spec.uses(SwitchCombo.Skill.FINISHER) || spec.uses(SwitchCombo.Skill.RIPOSTE)))
                impact = spec.move();
            if (impact != null) {
                SwitchComboFx.play(bodyCues,impact,p.point,Math.atan2(p.direction.getY(),p.direction.getX()));
                p.volley.comboImpactShown = true;
                p.impactMove = null;
            }
            if (p.pelletIndex >= 0 && !p.volley.isEcho() && !p.returning) {
                p.volley.recordMainHit(target.owner, p.critical || resonanceCritical);
                if (target.enemy && spec.round() != null) {
                    var center = new Point2D(body.x()+body.width()/2,body.y()+body.height()/2);
                    p.volley.comboHit(target.owner,p.pelletIndex,p.critical || resonanceCritical,
                            center,target.healthFraction.getAsDouble(),target.boss);
                }
                if (target.enemy && p.volley.arcReady) {
                    p.volley.arcReady = false;
                    chainLightning(target,p.point,spec.profile(),door);
                }
            }
            if (spec.impact()==WeaponMod.COLLAPSE_CORE && p.kind==Projectile.MAIN && spec.extras().needles())
                attachments.hit(p.volley,target,p.point,time,door);
            if (p.kind==Projectile.MAIN || p.kind==Projectile.SPLIT) {
                if (p.volley.orbitTarget==null && spec.trajectory()==WeaponMod.MAGNET_NOZZLE)
                    p.volley.orbitTarget=target.owner;
                mods.impact(p.volley,target,p.point,p.direction,p.origin,door);
            }
            if (p.kind==Projectile.BEE) mods.beeHit(p.volley,target,p.point,p.source,door);
            if (sniperBonus > 0) p.volley.claimImpact();
            impactSpark(p, p.critical ? critSpark : hitSpark);
            if(p.kind==Projectile.RESONANCE_BEE) {
                resonanceBlast(p.point,p.volley,door);
                return false;
            }
            if(p.kind==Projectile.MAIN && spec.profile()!=Profile.SNIPER
                    && spec.impact()==WeaponMod.WALL_CATALYST && p.bounces>0
                    && (p.volley.automatic == null || p.volley.claimImpact())) {
                splitRicochet(p,target,surface,door);
                return false;
            }
            if (spec.impact()==WeaponMod.SCATTER_COMBO && spec.profile()==Profile.SHOTGUN
                    && p.pelletIndex>=0 && targets.contains(target)
                    && p.volley.repeatPelletHit(target.owner,p.pelletIndex)) {
                deal(p.volley,target,spec.baseDamage()*.10,p.direction,false);
            }
            if (p.kind != Projectile.BEE)
                onImpact(new Impact(p.volley,p.origin,p.point,p.direction),target,door);
            if (p.returns()) return p.returning || ++p.penetrations<3 || turnBack(p);
            if(p.bounces<p.bounceLimit()) {
                p.struck.clear();
                p.struck.add(target.owner);
                bounce(p,surface);
                return true;
            }
            if(p.kind==Projectile.BEE || p.penetrations>=spec.penetrations()) return false;
            mods.fx.fan(p.point,ModFx.ARC,16,Math.atan2(p.direction.getY(),p.direction.getX()),1.3,false);
            p.penetrations++;
            if(target.owner instanceof PenetrationGroup g && g.penetrationGroup()!=null) p.struck.add(g.penetrationGroup());
            if(spec.trajectory()!=WeaponMod.SUPER_PIERCE && !spec.uses(SwitchCombo.Skill.PIERCE)) p.damage*=.50;
            return true;
        }
        if (hit.wallAction != null) hit.wallAction.run();
        impactSpark(p, wallSpark);
        if(hit.wall==null) return false;
        if (p.returns()) {
            p.point = p.point.subtract(p.direction.multiply(EPS));
            return turnBack(p);
        }
        if(p.bounces>=p.bounceLimit()) {
            if(p.kind==Projectile.MAIN && spec.trajectory()==WeaponMod.MIRROR_BULLET)
                mirrorFromWall(p,door);
            else if(!p.practice && hit.wallAction==null)
                GameSound.BULLET_WALL.play();
            return false;
        }
        p.struck.clear();
        bounce(p,hit.wall);
        return true;
    }
    private void bounce(Pellet p,SolidBounds b) {
        GameSound.RICOCHET.play();
        mods.fx.spray(p.point,ModFx.ICE,13);
        if (p.volley.spec.thirdCharge() && p.volley.spec.linked(ModLink.MIRROR) && !p.volley.bouncedThunder) {
            p.volley.bouncedThunder=true;
            mods.discovered.accept(ModLink.MIRROR);
            mods.thunder(p.volley,p.point);
        }
        orient(p,reflection(p,b));
        p.bounces++;
        p.damage*=p.volley.spec.trajectory()==WeaponMod.DOUBLE_BOUNCE?.50:.70;
        p.straightDistance=0;
        p.point=p.point.add(p.direction.multiply(EPS));
    }
    private Point2D reflection(Pellet p,SolidBounds b) {
        double nx=Math.min(Math.abs(p.point.getX()-b.x()),Math.abs(p.point.getX()-b.x()-b.width()));
        double ny=Math.min(Math.abs(p.point.getY()-b.y()),Math.abs(p.point.getY()-b.y()-b.height()));
        return new Point2D(nx<=ny?-p.direction.getX():p.direction.getX(),ny<=nx?-p.direction.getY():p.direction.getY());
    }
    private void splitRicochet(Pellet p,Target target,SolidBounds surface,SolidBounds door) {
        GameSound.RICOCHET.play();
        Point2D reflected=reflection(p,surface);
        double angle=Math.atan2(reflected.getY(),reflected.getX());
        for(int sign:new int[]{-1,1}) {
            var fragment=createPellet(p.volley,p.practice,p.critical,p.damage*.50,-1,p.point,
                    angle+sign*Math.toRadians(14),Projectile.RICOCHET,p.remaining,false,p.remaining/p.speed);
            spawnFragment(fragment,target,door);
        }
    }

    private void splitDelayed(Pellet p,SolidBounds door) {
        mods.fx.fan(p.point,ModFx.JADE,17,Math.atan2(p.direction.getY(),p.direction.getX()),1.6,false);
        p.delayedSplit=false;
        p.volley.addSplitRounds(2);
        double angle=Math.atan2(p.direction.getY(),p.direction.getX());
        for(int sign:new int[]{-1,1}) {
            var fragment=createPellet(p.volley,p.practice,p.critical,p.damage*.50,p.pelletIndex,p.point,
                    angle+sign*Math.toRadians(12),Projectile.SPLIT,p.remaining,false,p.remaining/p.speed);
            fragment.struck.addAll(p.struck);
            spawned.add(fragment);
        }
        impactSpark(p,wallSpark);
    }
    private void spawnFragment(Pellet fragment,Target source,SolidBounds door) {
        fragment.struck.add(source.owner);
        deflectOnLaunch(fragment,door);
        spawned.add(fragment);
    }
    private void orient(Pellet p,Point2D direction) {
        p.direction=direction;
        ((Rotate)p.sprite.getTransforms().getFirst()).setAngle(Math.toDegrees(Math.atan2(p.direction.getY(),p.direction.getX())));
    }
    void pullPelletsToward(Point2D center,double radius,double turnRate,double dt) {
        pullPelletList(pellets,center,radius,turnRate,dt);
        pullPelletList(spawned,center,radius,turnRate,dt);
    }
    private void pullPelletList(List<Pellet> list,Point2D center,double radius,double turnRate,double dt) {
        for(Pellet p:list) {
            Point2D curved=GravityVortex.curveDirection(center,radius,p.point,p.direction,turnRate,dt);
            if(curved.distance(p.direction)>1e-9) orient(p,curved);
        }
    }
    private double deal(VolleyBudget volley,Target target,double damage,Point2D direction,boolean critical) {
        if (target.deflects.test(direction, volley)) return 0;
        return deal(volley,target,damage,direction,critical,0);
    }
    private double deal(VolleyBudget volley, Target target, double weaponDamage, Point2D direction,
                        boolean critical, double characterDamage) {
        if(!targets.contains(target)) return 0;
        double totalDamage = characterDamage + volley.allocate(target.owner, modifiedDamage(volley,target,weaponDamage));
        return applyAllocated(volley,target,totalDamage,direction,critical);
    }

    void attachmentBurst(Point2D at,double radius,Color tint) {
        GameSound.EXPLOSION.play();
        if (tint.getBlue()<tint.getRed()) mods.flame(at);
        mods.fx.explosion(at,radius,tint.getBlue()>tint.getRed());
    }

    // Deflection can consume a shield: check it once before allowing a beam's follow-up effects.
    boolean attachmentDamage(VolleyBudget volley, Target target, double damage, Point2D direction) {
        if (!targets.contains(target) || target.deflects.test(direction, volley)) return false;
        target.apply(modifiedDamage(volley,target,damage),direction,false,volley,DamageSource.WEAPON);
        return true;
    }

    private double modifiedDamage(VolleyBudget volley, Target target, double damage) {
        return target.overheated ? damage*1.20 : damage;
    }

    private double applyAllocated(VolleyBudget volley, Target target, double totalDamage, Point2D direction, boolean critical) {
        if (!targets.contains(target)) return 0;
        double actual=target.apply(totalDamage,direction,critical,volley,DamageSource.WEAPON);
        if(actual>0 && targets.contains(target)) {
            if(volley.spec.impact()==WeaponMod.OVERHEAT_STRIKE) {
                if (!volley.claimHeatHit()) return actual;
                if(heatTarget!=target) { heatTarget=target; heatStreak=0; }
                if(!target.overheated && ++heatStreak>=7) {
                    target.overheated=true;
                    bodyCues.anchored("fire/flame-pillar",target.center().add(0,6),42,.48,.9);
                }
            } else {
                heatTarget=null;
                heatStreak=0;
            }
        }
        return actual;
    }
    boolean embers(Point2D at,SolidBounds door) {
        return firePatches.stream().anyMatch(p -> p.point.distance(at)<=2*TILE && visible(at,p.point,door));
    }
    boolean isolated(Target target) {
        Point2D center=target.center();
        for(Target other:targets) {
            if(other.enemy==target.enemy && other!=target && other.center().distance(center)<=2*TILE) return false;
        }
        return true;
    }

    private List<Target> nearby(Point2D point,Target original,double radius,SolidBounds door) {
        return targets.stream().filter(t->t.owner!=original.owner && t.center().distance(point)<=radius
                && visible(point,t.center(),door)).sorted(Comparator.comparingDouble(t->t.center().distance(point))).toList();
    }

    private List<Target> nearbyEnemies(Point2D point,double radius,SolidBounds door) {
        return targets.stream().filter(t->t.enemy && t.center().distance(point)<=radius
                && visible(point,t.center(),door)).sorted(Comparator.comparingDouble(t->t.center().distance(point))).toList();
    }

    private void chainLightning(Target original, Point2D from, Profile profile, SolidBounds door) {
        double damage = profile.damage;
        // Keep prize damage independent of the main shot's budget and sniper refund.
        var visited = new HashSet<Target>();
        visited.add(original);
        bodyCues.anchored("lightning/zap-hit",from,20,.24,.8);
        for (double ratio : new double[]{.5,.25}) {
            Target next = nearbyEnemies(from,3*TILE,door).stream()
                    .filter(t -> !visited.contains(t)).findFirst().orElse(null);
            if (next == null) break;
            visited.add(next);
            Point2D to = next.center();
            next.apply(damage*ratio,to.subtract(from).normalize(),false,null,DamageSource.WEAPON);
            arc(from,to);
            bodyCues.anchored("lightning/zap-hit",to,20,.24,.8);
            from = to;
        }
    }

    void parryResonance(Point2D at) {
        if (!resonance(WeaponMod.Theme.ARC)) return;
        ShotSpec spec=ShotSpec.plain(Profile.PISTOL);
        VolleyBudget volley=budget(spec,spec.baseDamage(),false);
        for (Target target:nearbyEnemies(at,2*TILE,null).stream().limit(2).toList()) {
            var bounds = target.box.get();
            bodyCues.anchored("lightning/lightning-strike",
                    new Point2D(bounds.x()+bounds.width()/2,bounds.y()+bounds.height()),96,.45,.88);
            discharge(volley,at,target,.25);
        }
    }

    void enemyDefeated(Point2D at,boolean burning) {
        if (resonance(WeaponMod.Theme.HIVE)) spawnResonanceBee(at);
        if (resonance(WeaponMod.Theme.FIRE) && burning) fireResonance(at);
    }

    private void spawnResonanceBee(Point2D at) {
        GameSound.HIVE_BEE.play();
        ShotSpec spec=new ShotSpec(Profile.PISTOL,null,null,1,300,false);
        VolleyBudget volley=budget(spec,spec.baseDamage(),false);
        var bee=createPellet(volley,false,false,spec.baseDamage()*.50,-1,at,0,Projectile.RESONANCE_BEE,220,true);
        bee.useSprite(AttachmentIcons.BEE);
        // A kill can occur while update() is iterating the active pellets.
        spawned.add(bee);
    }

    private void fireResonance(Point2D at) {
        GameSound.FIRE_BURST.play();
        ShotSpec spec=ShotSpec.plain(Profile.PISTOL);
        VolleyBudget volley=budget(spec,spec.baseDamage(),false);
        for(Target target:nearbyEnemies(at,2*TILE,null)) {
            target.shieldBreak.run();
            deal(volley,target,spec.baseDamage()*.50,target.center().subtract(at).normalize(),false);
        }
        fireRing(at,2*TILE,.50);
    }

    private void resonanceBlast(Point2D at,VolleyBudget volley,SolidBounds door) {
        GameSound.EXPLOSION.play();
        for(Target target:nearbyEnemies(at,2*TILE,door)) {
            target.shieldBreak.run();
            deal(volley,target,volley.spec.baseDamage()*.50,target.center().subtract(at).normalize(),false);
        }
        bodyCues.anchored("explosions/plasma-explosion",at,76,.42,.80);
    }

    private void fireRing(Point2D at,double radius,double seconds) {
        mods.flame(at);
        // The exported front reaches 92 source pixels from its floor pivot.
        cues.playAtOrigin("fire/fire-ring",at.getX(),at.getY(),radius/92,seconds,.82,false);
    }

    void dashResonance(Point2D from,Point2D to,SolidBounds door) {
        if (!resonance(WeaponMod.Theme.MAGNET) || from.distance(to)<EPS) return;
        dashResonanceCooldown=Math.max(0,dashResonanceCooldown-.05);
        boolean hit=false;
        for(Target target:nearbyEnemies(from,2*TILE,door)) {
            if (distanceToSegment(target.center(),from,to)<=TILE) {
                if(target.owner instanceof GrassEnemy mob && !mob.elite) {
                    Point2D away=target.center().subtract(from);
                    if(away.magnitude()<EPS) away=to.subtract(from);
                    mob.pushMagnetic(away.normalize().multiply(TILE*.8));
                    hit=true;
                }
            }
        }
        if(hit && dashResonanceCooldown<=0) {
            GameSound.MAGNET_PULSE.play();
            cues.anchored("explosions/implosion",from.midpoint(to),96,.45,.78);
            resonanceEnergy.accept(.5);
            dashResonanceCooldown=.30;
        }
    }

    static double distanceToSegment(Point2D point,Point2D from,Point2D to) {
        Point2D delta=to.subtract(from);
        double lengthSquared=delta.dotProduct(delta);
        if(lengthSquared<EPS) return point.distance(from);
        double projection=point.subtract(from).dotProduct(delta)/lengthSquared;
        projection=Math.clamp(projection,0,1);
        return point.distance(from.add(delta.multiply(projection)));
    }
    private record Impact(VolleyBudget volley, Point2D origin, Point2D point, Point2D direction) {}

    private void blast(Impact p,Target original,double ratio,SolidBounds door) {
        double damage=p.volley.spec.baseDamage()*ratio;
        original.shieldBreak.run();
        deal(p.volley,original,damage,p.direction,false);
        for(Target t:nearby(p.point,original,2*TILE,door)) {
            t.shieldBreak.run();
            deal(p.volley,t,damage,t.center().subtract(p.point).normalize(),false);
            spark(t.center(),hitSpark,p.direction);
        }
        mods.flame(p.point);
        mods.fx.explosion(p.point,2*TILE,false);
    }

    private void onImpact(Impact p,Target original,SolidBounds door) {
        ShotSpec spec=p.volley.spec;
        WeaponMod mod=spec.impact();
        if (spec.trajectory()==WeaponMod.FIRE_BURST && p.volley.claimTrajectoryEffect()) {
            GameSound.FIRE_BURST.play();
            blast(p,original,.20,door);
        }
        if ((spec.burning() || spec.trajectory()==WeaponMod.TRACER) && original.burn==null && targets.contains(original)
                && (spec.burning() || p.volley.claimTrajectoryEffect())) {
            original.burnRatio=0;
            original.burn=p.volley;
            original.burnAt=time+1;
        }
        if (mod==WeaponMod.DELAYED_IGNITION || mod==WeaponMod.PARASITE || mod==WeaponMod.POLARITY
                || mod==WeaponMod.COLLAPSE_CORE) {
            attachments.hit(p.volley,original,p.point,time,door);
            return;
        }
        if (mod==WeaponMod.QUEEN_MARK && targets.contains(original) &&
                (p.volley.automatic == null || p.volley.claimImpact())) {
            mods.fx.spray(p.point,ModFx.HIVE,12);
            markedTarget=original;
            markedUntil=time+1;
        }
        if (mod==WeaponMod.SCATTER_COMBO || (mod==WeaponMod.WALL_CATALYST && p.volley.automatic != null)) return;
        if(spec.profile()==Profile.SNIPER
                && (mod==WeaponMod.SHRAPNEL || mod==WeaponMod.WALL_CATALYST)) return;
        if(mod==WeaponMod.FUSE && p.origin.distance(original.center())>3*TILE) return;
        if(mod==null || !p.volley.claimImpact()) return;
        switch(mod) {
            case SHRAPNEL -> {
                for(int i=0;i<4;i++) {
                    var fragment=createPellet(p.volley,p.volley.practice,false,spec.baseDamage()*.15*spec.bulletPower(),-1,p.point,
                            rolls.nextDouble()*2*Math.PI,Projectile.SHRAPNEL,spec.flightDistance()*.50,false);
                    spawnFragment(fragment,original,door);
                }
            }
            case COIL -> nearby(p.point,original,3*TILE,door).stream().findFirst()
                    .ifPresent(target->discharge(p.volley,p.point,target,.25));
            case ARC_BURST -> arcBurst(p,original,door);
            case PRECISION -> {
                if(spec.profile()==Profile.PISTOL && p.origin.distance(original.center())>spec.profile().range*.60)
                    deal(p.volley,original,spec.baseDamage()*.30,p.direction,false);
            }
            case DOUBLE_CHAIN -> GameSound.ARC_ZAP.play();
            case FUSE -> {
                GameSound.EXPLOSION.play();
                blast(p,original,.10,door);
            }
            case THIRD, PREDATORY, FOCUS_HEAT, RESONANCE -> mods.effect(p.volley,original,p.point,door);
            default -> { }
        }
    }
    private void arcBurst(Impact p,Target original,SolidBounds door) {
        var first=nearby(p.point,original,3*TILE,door).stream().limit(2).toList();
        var visited=new HashSet<>(first);
        visited.add(original);
        record ArcHop(Point2D from,Target to,double ratio) {}
        var hops=new ArrayList<ArcHop>(4);
        for(Target target:first) hops.add(new ArcHop(p.point,target,.50));
        for(Target target:first) {
            Point2D from=target.center();
            nearby(from,target,3*TILE,door).stream().filter(t->!visited.contains(t)).findFirst()
                    .ifPresent(t->{visited.add(t);hops.add(new ArcHop(from,t,.20));});
        }
        hops.removeIf(hop -> hop.to().deflects.test(hop.to().center().subtract(hop.from()).normalize(), p.volley));
        Object[] owners = new Object[hops.size()];
        double[] damage = new double[hops.size()];
        for (int i=0; i<hops.size(); i++) {
            var hop = hops.get(i);
            owners[i] = hop.to().owner;
            damage[i] = modifiedDamage(p.volley, hop.to(), hop.ratio() * p.volley.spec.baseDamage());
        }
        p.volley.allocateBatch(owners, damage);
        for (int i=0; i<hops.size(); i++) {
            var hop = hops.get(i);
            Point2D to = hop.to().center(), direction = to.subtract(hop.from()).normalize();
            applyAllocated(p.volley, hop.to(), damage[i], direction, false);
            dischargeEffect(hop.from(), to, direction);
        }
    }
    private void discharge(VolleyBudget volley,Point2D from,Target target,double ratio) {
        Point2D to=target.center(), direction=to.subtract(from).normalize();
        deal(volley,target,volley.spec.baseDamage()*ratio,direction,false);
        dischargeEffect(from, to, direction);
    }

    private void dischargeEffect(Point2D from, Point2D to, Point2D direction) {
        arc(from,to);
        effects.play("lightning/zap-hit",to.getX(),to.getY(),20,.24,
                Math.toDegrees(Math.atan2(direction.getY(),direction.getX())));
    }
    void arc(Point2D from,Point2D to) {
        GameSound.ARC_ZAP.play();
        flashArc(from,to,5);
    }
    void flashArc(Point2D from,Point2D to,int frames) {
        var glow=new javafx.scene.shape.Polyline();
        ModFx.zigzag(glow,from,to,time,frames*.66);
        glow.setStroke(ModFx.ARC);
        glow.setStrokeWidth(3);
        glow.setOpacity(.58);
        var core=new javafx.scene.shape.Polyline();
        core.getPoints().setAll(glow.getPoints());
        core.setStroke(Color.WHITE);
        core.setStrokeWidth(1.2);
        var line=new Group(glow,core);
        layer.getChildren().add(line);
        if (visuals!=null) {
            double intensity=.25+.75*visuals.get(VisualOptions.Channel.FLASH);
            glow.setOpacity(glow.getOpacity()*intensity);
            core.setOpacity(intensity);
        }
        addFlash(new Flash(line,frames));
    }
    private void impactSpark(Pellet pellet, PixelFxLayer.Strip strip) {
        if (pellet.sniperTrail == null) {
            spark(pellet.point, strip, pellet.direction);
            return;
        }
        double angle = Math.atan2(pellet.direction.getY(), pellet.direction.getX());
        double flash = visuals == null ? 1 : .4 + .6 * visuals.get(VisualOptions.Channel.FLASH);
        sniperFlash(pellet.point, angle + Math.PI, strip == critSpark ? 1.3 : .85, flash);
    }

    private void sniperFlash(Point2D point, double angle, double scale, double opacity) {
        var core = new Polygon(-2, 0, .4, -.95, 7, 0, .4, .95);
        core.setFill(SNIPER_SILVER);
        var upper = new Polygon(0, -.35, 3, -2.2, 6.5, -2.65, 3.5, -1.55);
        upper.setFill(SNIPER_VIOLET);
        var lower = new Polygon(.25, .4, 3.3, 1.05, 5.2, 2.45, 2.25, 1.7);
        lower.setFill(SNIPER_BLUE);
        var glint = new Polygon(-.7, 0, .25, -.65, 3.5, 0, .25, .65);
        glint.setFill(Color.WHITE);
        var flash = new Group(upper, lower, core, glint);
        flash.setId("sniper-flash");
        flash.setMouseTransparent(true);
        flash.getTransforms().addAll(new Rotate(Math.toDegrees(angle), 0, 0), new Scale(scale, scale, 0, 0));
        place(flash, point);
        layer.getChildren().add(flash);
        // Keep the configured opacity while the group fades.
        for (Node part : flash.getChildren()) part.setOpacity(opacity);
        addFlash(new Flash(flash, 3));
    }

    private void spark(Point2D point,PixelFxLayer.Strip strip,Point2D direction) {
        double angle=Math.atan2(direction.getY(),direction.getX());
        // PixelFX measures the impact above the ground origin of each scene.
        int elevation=strip==hitSpark?20:strip==critSpark?26:24;
        ImageView core=sprite(strip,.5,elevation,angle,point);
        // The small impact silhouette remains visible when flashes are turned down.
        if(visuals!=null) core.setOpacity(.4+.6*visuals.get(VisualOptions.Channel.FLASH));
        addFlash(new Flash(core,strip));
        if(visuals==null || flashes.size()>85) return;
        int count=(int)Math.round(visuals.get(VisualOptions.Channel.PARTICLES)*(strip==critSpark?5:3));
        for(int i=0;i<count;i++) {
            double a=decor.nextDouble()*Math.PI*2;
            double radius=3+decor.nextDouble()*7;
            var bit=new Rectangle(2,1,strip==critSpark?Color.web("#f8c679"):Color.web("#90ccba"));
            bit.setRotate(Math.toDegrees(a));
            place(bit,point.add(Math.cos(a)*radius,Math.sin(a)*radius));
            layer.getChildren().add(bit);
            addFlash(new Flash(bit,3+i%2));
        }
    }
    void coinDrop(Point2D feet) {
        ImageView burst=sprite(coinBurst,.5,0,0,feet);
        addFlash(new Flash(burst,coinBurst));
    }
    void trapKillReward(Point2D feet) {
        numbers.emitCoinReward(feet.add(0,-8),2);
    }
}
