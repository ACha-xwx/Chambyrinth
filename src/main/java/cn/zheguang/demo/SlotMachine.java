package cn.zheguang.demo;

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
    List<Prize> prizes() { return List.copyOf(pending); }
    String title() { return theme==null?"工坊改枪机":theme.name+"改枪机"; }
    String pool() { return theme==null?"棱镜 · 镜面 · 电弧 · 磁枢 · 燃点 · 蜂群":theme.name+"专属"; }
    boolean guaranteed() { return starter && spins==2 && !everWon; }
    WeaponMod.Theme symbolTheme(int symbol) {
        return theme!=null?theme:WeaponMod.Theme.values()[Math.floorMod(symbol,WeaponMod.Theme.values().length)];
    }
    boolean hasAvailablePart(WeaponState weapons) {
        var queued=EnumSet.noneOf(WeaponMod.class);
        for(var prize:pending) queued.add(prize.mod());
        for(var mod:WeaponMod.values()) {
            if(mod.availableInDemo() && (theme==null || mod.theme==theme)
                    && weapons.installed(mod.slot)!=mod && !queued.contains(mod)) return true;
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
        if(freeMachine()) {
            if(exhausted()) return false;
        } else {
            if(tickets<1) return false;
            spend.run();
        }
        for(int i=0;i<9;i++) cells[i]=symbol();
        winningLines=lines(cells);
        if(winningLines.isEmpty() && (guaranteed() || random.nextDouble() < (theme==null ? .50 : .60))) {
            int[] l=LINES[random.nextInt(LINES.length)];
            cells[l[1]]=cells[l[0]];
            cells[l[2]]=cells[l[0]];
            winningLines=lines(cells);
        }
        spins++;
        if(winningLines.isEmpty()) return true;
        var pools = new EnumMap<WeaponMod.Theme,List<WeaponMod>>(WeaponMod.Theme.class);
        for (var mod : WeaponMod.values()) {
            if (mod.availableInDemo() && weapons.installed(mod.slot) != mod)
                pools.computeIfAbsent(mod.theme, ignored -> new ArrayList<>()).add(mod);
        }
        for (var prize : pending) pools.get(prize.mod.theme).remove(prize.mod);
        var awardedLines = new ArrayList<Integer>();
        for(int line:winningLines) {
            var pool=pools.get(lineTheme(line));
            if(pool==null || pool.isEmpty()) continue;
            var part=pool.remove(random.nextInt(pool.size()));
            pending.add(new Prize(spins,line,part));
            awardedLines.add(line);
        }
        winningLines=List.copyOf(awardedLines);
        everWon|=!winningLines.isEmpty();
        return true;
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
