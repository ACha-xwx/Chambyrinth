package com.chambyrinth;

import java.util.*;

/** An individual machine persists through reopened menus and room revisits. */
final class SlotMachine {
    static final int[][] LINES={{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
    static final int WILD = 6;
    WorkshopStrategy strategy;
    final WeaponMod.Theme theme;
    private final long seed;
    private final BoardRandom random;
    Runnable onSpin = () -> {};

    // Same sequence as java.util.Random, with a checkpointable cursor for variable-length spins.
    private static final class BoardRandom extends Random {
        private long cursor;
        BoardRandom(long seed) { cursor = (seed ^ 0x5DEECE66DL) & ((1L << 48) - 1); }
        @Override protected int next(int bits) {
            cursor = (cursor * 0x5DEECE66DL + 11) & ((1L << 48) - 1);
            return (int)(cursor >>> (48 - bits));
        }
    }
    private final boolean starter;
    private final int freeSpinLimit;
    record Prize(int spin,int line,WeaponMod mod) {
        String lineName() {
            if(line<3) return "横排 "+(line+1);
            if(line<6) return "竖列 "+(line-2);
            return line==6?"左上斜线":"右上斜线";
        }
    }
    private final List<Prize> pending=new ArrayList<>();
    private final int[] cells=new int[9];
    private List<Integer> winningLines=List.of();
    private int spins;
    private boolean everWon;
    private boolean training;
    private ModLink lessonRecipe;

    SlotMachine(WeaponMod.Theme theme, boolean starter,long seed) {
        this(theme,starter,seed,0);
    }
    SlotMachine(WeaponMod.Theme theme, boolean starter,long seed,int freeSpinLimit) {
        this.theme=theme;
        this.starter=starter && theme==null;
        this.freeSpinLimit=Math.max(0,freeSpinLimit);
        this.seed = seed;
        random = new BoardRandom(seed);
        Arrays.fill(cells,-1);
    }
    static SlotMachine workshopStrategy(boolean starter, long seed) {
        var machine = new SlotMachine(null, starter, seed);
        machine.strategy = new WorkshopStrategy(machine, machine.cells, machine.pending, machine.random, starter, seed);
        return machine;
    }

    static SlotMachine training(long seed) {
        var machine=new SlotMachine(null,false,seed);
        machine.training=true;
        return machine;
    }
    static SlotMachine trainingWorkshop(long seed) {
        var machine=workshopStrategy(true,seed);
        machine.training=true;
        machine.lessonRecipe=ModLink.FLAME;
        return machine;
    }
    static SlotMachine chestMachine(long seed) {
        var random=new Random(seed);
        var themes=WeaponMod.Theme.values();
        var theme=themes[random.nextInt(themes.length)];
        return new SlotMachine(theme,false,random.nextLong(),3);
    }

    int spins() { return spins; }
    boolean freeMachine() { return freeSpinLimit>0; }
    int freeSpinsLeft() { return Math.max(0,freeSpinLimit-spins); }
    int freeSpinLimit() { return freeSpinLimit; }
    boolean exhausted() { return freeMachine() && spins>=freeSpinLimit; }
    String spinLabel() {
        if (freeMachine()) return "免费摇奖（剩余 "+freeSpinsLeft()+" 次）";
        return strategy != null && strategy.overclock() ? "投入 2 张券" : "投入 1 张券";
    }
    int cell(int i) { return cells[i]; }
    List<Integer> winningLines() { return winningLines; }
    boolean isJackpot() { return isJackpot(cells); }

    static boolean isJackpot(int[] cells) {
        if (cells.length != 9) return false;
        int theme = WILD;
        for (int cell : cells) {
            if (cell < 0 || cell > WILD) return false;
            if (cell == WILD) continue;
            if (theme != WILD && cell != theme) return false;
            theme = cell;
        }
        return true;
    }
    List<Prize> prizes() { return List.copyOf(pending); }
    String title() { return theme==null?"工坊改枪机":theme.name+"改枪机"; }
    String pool() { return theme==null?"棱镜 / 镜面 / 电弧 / 磁枢 / 燃点 / 蜂群":theme.name+"专属"; }
    boolean guaranteed() { return training || starter && spins==2 && !everWon; }
    WeaponMod.Theme symbolTheme(int symbol) {
        return theme!=null?theme:WeaponMod.Theme.values()[Math.floorMod(symbol,WeaponMod.Theme.values().length)];
    }
    private boolean eligible(WeaponMod mod,WeaponState weapons) {
        return mod.availableInDemo() && (theme==null || mod.theme==theme) && weapons.compatibleProfile(mod)!=null;
    }
    int poolSize(WeaponState weapons) {
        return (int)Arrays.stream(WeaponMod.values()).filter(mod->eligible(mod,weapons)).count();
    }
    boolean hasAvailablePart(WeaponState weapons) { return poolSize(weapons)>0; }
    private int symbol() {
        if(theme==null) return random.nextInt(WeaponMod.Theme.values().length);
        return Math.min(3,random.nextInt(100)/31);
    }
    static List<Integer> lines(int[] cells) {
        List<Integer> matches=new ArrayList<>();
        for(int i=0;i<LINES.length;i++) {
            int[] l=LINES[i];
            if (matchingSymbol(cells, l) >= 0) matches.add(i);
        }
        return List.copyOf(matches);
    }
    static int matchingSymbol(int[] board, int... line) {
        int symbol = WILD;
        for (int index : line) {
            int cell = board[index];
            if (cell < 0 || cell != WILD && symbol != WILD && cell != symbol) return -1;
            if (cell != WILD) symbol = cell;
        }
        return symbol;
    }

    void resolveStrategyBoard(boolean newSpin, WeaponState weapons) {
        var previous = newSpin ? List.<Integer>of() : winningLines;
        if (newSpin) spins++;
        winningLines = lines(cells);
        everWon |= !winningLines.isEmpty();
        strategy.award(weapons, previous);
    }

    ModLink lessonRecipe() { return lessonRecipe; }
    boolean guidedWorkshop() { return lessonRecipe != null; }
    boolean nextLesson(ModLink activated) {
        if (lessonRecipe != ModLink.FLAME || activated != lessonRecipe) return false;
        lessonRecipe = ModLink.KALEIDOSCOPE;
        return true;
    }

    // One horizontal line per part. A retry only replaces a discarded part.
    private boolean spinLesson(WeaponState weapons, int tickets, Runnable spend) {
        if (tickets < 1 || !pending.isEmpty() || AttachmentLesson.assembled(weapons, lessonRecipe)) return false;
        spend.run();
        spins++;
        // Filler symbols are distinct from both recipes, so no extra line can win by accident.
        var filler = List.of(WeaponMod.Theme.MIRROR, WeaponMod.Theme.ARC, WeaponMod.Theme.MAGNET);
        for (int i = 0; i < cells.length; i++) cells[i] = filler.get((i / 3 + i % 3) % 3).ordinal();
        for (int i = 0; i < lessonRecipe.parts.size(); i++) {
            var part = lessonRecipe.parts.get(i);
            if (!AttachmentLesson.fitted(weapons, part)) awardLessonLine(i * 2, part);
        }
        winningLines = lines(cells);
        everWon = true;
        return true;
    }

    private void awardLessonLine(int line, WeaponMod part) {
        for (int cell : LINES[line]) cells[cell] = part.theme.ordinal();
        pending.add(new Prize(spins, line, part));
    }

    boolean spin(WeaponState weapons,int tickets,Runnable spend) {
        if (guidedWorkshop()) return spinLesson(weapons, tickets, spend);
        if (strategy != null) return strategy.spin(weapons, tickets, spend);
        if(!hasAvailablePart(weapons)) return false;
        if(freeMachine()) {
            if(exhausted()) return false;
        } else {
            if(tickets<1) return false;
            spend.run();
        }
        var pools = new EnumMap<WeaponMod.Theme,List<WeaponMod>>(WeaponMod.Theme.class);
        for(var mod:WeaponMod.values()) {
            if(eligible(mod,weapons)) {
                pools.computeIfAbsent(mod.theme,ignored->new ArrayList<>()).add(mod);
            }
        }

        // Preserve ordinary seeded boards while ensuring every displayed payline has stock.
        boolean payable=false;
        for(int attempt=0;attempt<64;attempt++) {
            for(int i=0;i<cells.length;i++) cells[i]=symbol();
            winningLines=lines(cells);
            if(allLinesCanPay(winningLines,pools)) { payable=true; break; }
        }
        if(!payable || winningLines.isEmpty() && (guaranteed() || random.nextDouble() < (theme==null ? .50 : .60))) {
            var stockedThemes=pools.entrySet().stream().filter(entry->!entry.getValue().isEmpty())
                    .map(Map.Entry::getKey).toList();
            var target=stockedThemes.get(random.nextInt(stockedThemes.size()));
            makeGuaranteedBoard(target,random.nextInt(LINES.length),pools);
        }
        spins++;
        if(winningLines.isEmpty()) return true;
        for(int line:winningLines) {
            var pool=pools.get(lineTheme(line));
            var part=pool.remove(random.nextInt(pool.size()));
            pending.add(new Prize(spins,line,part));
        }
        everWon|=!winningLines.isEmpty();
        return true;
    }
    private boolean allLinesCanPay(List<Integer> lines,EnumMap<WeaponMod.Theme,List<WeaponMod>> pools) {
        var needed=new EnumMap<WeaponMod.Theme,Integer>(WeaponMod.Theme.class);
        for(int line:lines) needed.merge(lineTheme(line),1,Integer::sum);
        return needed.entrySet().stream().allMatch(entry->pools.getOrDefault(entry.getKey(),List.of()).size()>=entry.getValue());
    }
    private int symbolFor(WeaponMod.Theme target) {
        return theme==null?target.ordinal():random.nextInt(4);
    }
    private void makeGuaranteedBoard(WeaponMod.Theme target,int line,
                                     EnumMap<WeaponMod.Theme,List<WeaponMod>> pools) {
        int[] winning=LINES[line];
        for(int attempt=0;attempt<20_000;attempt++) {
            for(int i=0;i<cells.length;i++) {
                if(i==winning[0] || i==winning[1] || i==winning[2]) continue;
                int candidate=symbol();
                if(symbolTheme(candidate)==target) candidate=theme==null
                        ? (target.ordinal()+1+random.nextInt(WeaponMod.Theme.values().length-1))%WeaponMod.Theme.values().length
                        : (candidate+1+random.nextInt(3))%4;
                cells[i]=candidate;
            }
            int winningSymbol=symbolFor(target);
            for(int i:winning) cells[i]=winningSymbol;
            winningLines=lines(cells);
            if(allLinesCanPay(winningLines,pools)) return;
        }
        throw new IllegalStateException("Could not construct a payable guaranteed board");
    }
    private WeaponMod.Theme lineTheme(int line) {
        return symbolTheme(cells[LINES[line][0]]);
    }
    boolean discard(Prize prize) {
        if (!pending.remove(prize)) return false;
        if (strategy != null) strategy.claimed(prize);
        return true;
    }
    boolean install(Prize prize,WeaponState weapons) {
        if (!pending.contains(prize)) return false;
        if (guidedWorkshop()) {
            var gun = AttachmentLesson.gunFor(prize.mod());
            if (!weapons.unlocked(gun)) return false;
            weapons.select(gun);
        }
        if (!weapons.receive(prize.mod())) return false;
        if (lessonRecipe == ModLink.KALEIDOSCOPE && AttachmentLesson.assembled(weapons, lessonRecipe))
            weapons.select(WeaponState.Profile.SHOTGUN);
        return discard(prize);
    }

    record State(WeaponMod.Theme theme, boolean starter, long seed, long cursor, int freeSpinLimit,
                 int spins, boolean everWon, List<Integer> cells, List<Integer> winningLines, List<Prize> pending,
                 WorkshopStrategy.State strategy) {
        State {
            if (strategy != null && (theme != null || freeSpinLimit != 0 || spins == 0 && strategy.lockedCells() != 0))
                throw new IllegalArgumentException("Invalid strategy machine");
            int symbols = strategy != null ? WILD + 1 : theme == null ? WeaponMod.Theme.values().length : 4;
            if (cells.size() != 9 || spins < 0 || winningLines.stream().anyMatch(i -> i < 0 || i >= LINES.length)
                    || cells.stream().anyMatch(i -> i < (spins == 0 ? -1 : 0) || i >= symbols)
                    || pending.stream().anyMatch(p -> p.mod == null || p.line < 0 || p.line >= LINES.length))
                throw new IllegalArgumentException("Invalid machine");
        }
    }

    State save() {
        return new State(theme, starter, seed, random.cursor, freeSpinLimit, spins, everWon,
                Arrays.stream(cells).boxed().toList(), List.copyOf(winningLines), prizes(),
                strategy == null ? null : strategy.save());
    }

    static SlotMachine restore(State s) {
        var machine = new SlotMachine(s.theme, s.starter, s.seed, s.freeSpinLimit);
        if (s.strategy != null) {
            machine.strategy = new WorkshopStrategy(machine, machine.cells, machine.pending, machine.random, s.starter, s.seed);
            machine.strategy.restore(s.strategy);
        }
        machine.random.cursor = s.cursor;
        machine.spins = s.spins;
        machine.everWon = s.everWon;
        for (int i=0; i<9; i++) machine.cells[i] = s.cells.get(i);
        machine.winningLines = s.winningLines;
        machine.pending.addAll(s.pending);
        return machine;
    }
}
