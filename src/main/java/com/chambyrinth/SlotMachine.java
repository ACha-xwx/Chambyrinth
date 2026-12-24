package com.chambyrinth;

import java.util.*;

/** An individual machine persists through reopened menus and room revisits. */
final class SlotMachine {
    static final int[][] LINES={{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
    final WeaponMod.Theme theme;
    private final Random random;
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

    SlotMachine(WeaponMod.Theme theme, boolean starter,long seed) {
        this(theme,starter,seed,0);
    }
    SlotMachine(WeaponMod.Theme theme, boolean starter,long seed,int freeSpinLimit) {
        this.theme=theme;
        this.starter=starter && theme==null;
        this.freeSpinLimit=Math.max(0,freeSpinLimit);
        random=new Random(seed);
        Arrays.fill(cells,-1);
    }
    static SlotMachine training(long seed) {
        var machine=new SlotMachine(null,false,seed);
        machine.training=true;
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
        return freeMachine()?"免费摇奖（剩余 "+freeSpinsLeft()+" 次）":"投入 1 张券";
    }
    int cell(int i) { return cells[i]; }
    List<Integer> winningLines() { return winningLines; }
    boolean isJackpot() { return winningLines.size() == LINES.length; }

    static boolean isJackpot(int[] cells) {
        if (cells.length != 9 || cells[0] < 0) return false;
        for (int i = 1; i < cells.length; i++) if (cells[i] != cells[0]) return false;
        return true;
    }
    List<Prize> prizes() { return List.copyOf(pending); }
    String title() { return theme==null?"工坊改枪机":theme.name+"改枪机"; }
    String pool() { return theme==null?"棱镜 · 镜面 · 电弧 · 磁枢 · 燃点 · 蜂群":theme.name+"专属"; }
    boolean guaranteed() { return training || starter && spins==2 && !everWon; }
    WeaponMod.Theme symbolTheme(int symbol) {
        return theme!=null?theme:WeaponMod.Theme.values()[Math.floorMod(symbol,WeaponMod.Theme.values().length)];
    }
    boolean hasAvailablePart(WeaponState weapons) {
        var queued=EnumSet.noneOf(WeaponMod.class);
        for(var prize:pending) queued.add(prize.mod());
        for(var mod:WeaponMod.values()) {
            if(mod.availableInDemo() && (theme==null || mod.theme==theme)
                    && !weapons.owns(mod) && !queued.contains(mod) && weapons.compatibleProfile(mod)!=null) return true;
        }
        return false;
    }
    private int symbol() {
        if(theme==null) return random.nextInt(WeaponMod.Theme.values().length);
        return Math.min(3,random.nextInt(100)/31);
    }
    static List<Integer> lines(int[] cells) {
        List<Integer> matches=new ArrayList<>();
        for(int i=0;i<LINES.length;i++) {
            int[] l=LINES[i];
            if(cells[l[0]]>=0 && cells[l[0]]==cells[l[1]] && cells[l[1]]==cells[l[2]]) matches.add(i);
        }
        return List.copyOf(matches);
    }
    boolean spin(WeaponState weapons,int tickets,Runnable spend) {
        if(!hasAvailablePart(weapons)) return false;
        if(freeMachine()) {
            if(exhausted()) return false;
        } else {
            if(tickets<1) return false;
            spend.run();
        }
        var pools = new EnumMap<WeaponMod.Theme,List<WeaponMod>>(WeaponMod.Theme.class);
        var queued=EnumSet.noneOf(WeaponMod.class);
        for(var prize:pending) queued.add(prize.mod());
        for(var mod:WeaponMod.values()) {
            if(mod.availableInDemo() && (theme==null || theme==mod.theme)
                    && !weapons.owns(mod) && !queued.contains(mod) && weapons.compatibleProfile(mod)!=null) {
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
    boolean discard(Prize prize) { return pending.remove(prize); }
    boolean install(Prize prize,WeaponState weapons) {
        if(weapons.installed(prize.mod.slot)==prize.mod || !pending.contains(prize)) return false;
        if(!weapons.installCompatible(prize.mod())) return false;
        return pending.remove(prize);
    }
}
