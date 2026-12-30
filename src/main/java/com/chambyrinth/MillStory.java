package com.chambyrinth;

import com.chambyrinth.map.GameMap;
import com.chambyrinth.map.RoomNode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.chambyrinth.MeadowStudyLayout.*;

/** The main route never depends on an optional discovery. Papers belong to one run. */
final class MillStory {
    record Page(String title, String story, String mission, EnemyKind enemy,
                String landmark, String route, String question, String answer) {}
    record Entry(String name, String advice) {}

    static Entry entry(EnemyKind kind) {
        return switch (kind) {
            case SCOUT -> new Entry("绿皮斥候", "它跑得快。边退边打，别让它近身。");
            case RED_BUD -> new Entry("红芽", "它连吐两颗种子，别急着收盾。");
            case AXEMAN -> new Entry("投斧手", "看它抬手就往旁边闪，躲开飞斧。");
            case BLUE_BUD -> new Entry("蓝芽", "它连吐三颗冰种，往侧面躲。");
            case GUARD -> new Entry("重刀卫", "它有时连砍两刀，别急着上前。");
            case VIOLET_BUD -> new Entry("紫芽", "它连吐四颗种子，死后留下毒液。");
            case THORN_CANNON -> new Entry("荆棘重炮花", "蓄力叮响闪光后发射高伤重核弹：完美弹反直接炸死；普通格挡或弹反会引发拍回，需完美弹反终结。");
            case SCAVENGER -> new Entry("拾荒史莱姆", "专偷地上金币和能量豆，越吃越鼓越闪金光，吃饱会钻地逃跑，趁早打爆可双倍吐出。");
            case BOAR -> new Entry("狂暴冲锋猪", "蓄力扬起尘土路径后高速冲撞，引它撞墙或弹反即可眩晕破防。");
            case SHIELD_ORC -> new Entry("木门盾兽人", "正面木盾挡普通子弹，转向慢；绕背双倍伤，开镜狙击、穿透或爆炸可破盾。");
            case MOLE_GOBLIN -> new Entry("地鼠哥布林", "会遁地钻到你脚下，看到脚底红黄土包预警立刻移开，趁它破土现身时迅速收掉。");
        };
    }

    static Entry eliteEntry(GrassEnemy.EliteType type) {
        return switch (type) {
            case ARMORED_GOBLIN -> new Entry("铁甲哥布林", "近了挨刀，远了也得提防飞斧。");
            case THUNDER_WIZARD -> new Entry("引雷法师", "脚下出现落雷标记，赶紧跑开。");
            case VINE_PLANT -> new Entry("缠藤花", "藤蔓能缠住你的脚，离远些打。");
            case LILY_ACOLYTE -> new Entry("百合祭司", "它能让身边的怪物变强，先打它。");
            case TWIN_HEART -> new Entry("连心双子", "一近一远成对现身（绯心近斩、苍心掷弯月刃），心核脐带碰触会受伤；击倒一只后 4 秒内不击杀另一只，它会半血复活。");
            case VORTEX_PLANT -> new Entry("漩涡花", "定期甩出引力漩涡拉扯角色、怪物和子弹；趁聚怪切穿透或爆炸清场。");
            case BOMB_ORC -> new Entry("炸药背包兽人", "常抛炸弹炸箱破菇；残血冒烟追人3秒自爆，可借它炸怪！");
            case NONE -> throw new IllegalArgumentException("Not an elite");
        };
    }
    enum Paper {
        PACKING("箱缝里的纸条", "空袋放青盖箱，新谷放金盖箱。晒干了就装车。等第一袋面送回来，咱们就在这儿烤饼。"),
        TAG("泡皱的货签", "金盖箱一共十二只。收货人的名字被水泡糊了。背面还有一行字：\n「爹，谷子没坏，是水出了问题。千万别开闸。」"),
        ORDER("五轴工单", "五根轴得一块儿转，才能磨出第一袋面。捎句话去晒谷坪：今晚烤饼，给装箱的人留一块。"),
        BRAKE("轴心里的红布", "擦开红布上的机油，勉强能认出几行字：\n「爹，是我让磨偶倒着转的。把脏水往上游推，村里才有干净水喝。我去上游看看，脏水是从哪儿来的。别等我吃饭了。——阿禾」"),
        FERRY("断桨上的刻痕", "桨背上刻着两行字：\n「一短两长，叫船。三短，叫爹。」\n下面还浅浅地刻了一行：\n「爹耳背，得敲两遍。」"),
        LAST("灯下的饼纸", "爹，脏水从河底的铁门往外涌。我下去顶住插销，没想到门从里头锁死了。\n\n别砸门，去磨坊地窖找侧门。我带了干粮，等你们来接我。\n——阿禾");

        final String title, text;
        Paper(String title, String text) { this.title = title; this.text = text; }
    }
    private final java.util.EnumSet<RiverProp> seen = java.util.EnumSet.noneOf(RiverProp.class);
    RiverProp.Guide props;
    void enterFloor(GameMap map) {
        props = RiverProp.guide(map,seen);
        seen.addAll(props.all());
    }
    boolean shared, answeredKnock;
    private final Set<Paper> papers = new LinkedHashSet<>();
    void keep(Paper paper) { papers.add(paper); }
    List<Paper> papers() { return List.copyOf(papers); }

    // The illustrated lesson never spins a live machine or advances the run's random sequence.
    enum Picture { FAMILY, FORGE, LINE, SEAL, HIVE, ABILITY }
    record Beat(Picture picture, String title, String scene, String words, String action) {}
    boolean introduced;

    static List<Beat> workshop(int stage, boolean abilityPending) {
        if (stage != 1 && !abilityPending) return List.of(new Beat(Picture.SEAL,"记住这枚印记",
                "转轮停了。师父指着你掌心的九格印记。",
                "「选好的能力，这一路你都能用。要是在宝箱房碰见转机，先看看哪种晶芯亮着。」", "记住了"));
        return switch (stage) {
            case 1 -> List.of(
                new Beat(Picture.FAMILY, "运粮河边的家",
                    "你是村口工坊的学徒。从小，你就跟磨坊主老麦和他女儿阿禾相依为命。",
                    "你修磨轮，阿禾撑船。收工后，老麦总把第一张饼掰成三份。今天都过晌午了，河上还不见阿禾的船。", "去找师父"),
                new Beat(Picture.FORGE, "师父的改枪老虎机",
                    "听你说河里出了怪物，师父撂下锤子，掀开炉边的粗布。底下是台九格老虎机。他投进去一张铜签。",
                    "「救人要紧，等不及我一件件打了。这台叫“转机”，轮子里装了六种晶芯。来，拉一下。」", "试拉摇杆"),
                new Beat(Picture.LINE, "一张券，九个格子",
                    "你拉下摇杆。咔、咔、咔。三个蜂纹排成一行，炉口掉出一件枪械配件。",
                    "「那张铜签叫改枪券，路上记得捡。一张转一次。三个相同的图案连成一线就出配件，斜着也算。」", "伸出手"),
                new Beat(Picture.SEAL, "把「转机」带上",
                    "「三声全听准了？好耳朵！这手艺就传给你了。」师父在你掌心烙下转机印记。凭它能回工坊，在野外遇到晶芯也能唤出老虎机。",
                    "老麦站在门口，攥着围裙的一角。\n「带上转机，替我沿河找找阿禾。你俩那份饼，我留着。」", "我去找她"));
            case 3 -> List.of(
                new Beat(Picture.HIVE, "野外的蜂群老虎机",
                    "师父把一枚蜂群晶芯凑到你手边。印记一亮，掌心映出一台小转机，轮上全是蜂纹。",
                    "「要是在宝箱房碰见这种机器，最多能免费转三次。哪一系的晶芯亮着，就只出那一系的配件。」", "再听一句"),
                new Beat(Picture.ABILITY, "能力老虎机",
                    "「拿转机改枪，你已经会了。摊开手，看看它还能改什么。」三个图案从轮上落进你掌心。",
                    "「挑一项能力，这一路都能用。不花改枪券。出了工坊，可就没得挑了。」", "选择能力"));
            case 5 -> List.of(new Beat(Picture.ABILITY, "灯还亮着",
                    "掌心一亮，你又回到了工坊。窗外，水闸边的灯忽明忽暗。师父把能力老虎机推到你面前。",
                    "「再挑一项能力吧。你小时候怕黑，阿禾每回都提着灯来接你。今晚，换你去接她了。」", "选择能力"));
            default -> throw new IllegalArgumentException("No workshop on floor " + stage);
        };
    }

    record Crossing(String title, String scene, String words) {}
    Crossing crossing(int stage) {
        return switch (stage) {
            case 1 -> new Crossing("桥下的响声",
                    papers.contains(Paper.PACKING)
                        ? "咚！一只箱子从桥下漂来，撞上了桥墩。\n你想起装箱台上那张纸条：金盖箱里装的是新谷。"
                        : "咚！一只箱子从桥下漂来，撞上了桥墩。\n老麦一眼就认出了那只金色的箱盖。",
                    "老麦：「这箱谷子，是阿禾今早装上船的！\n快，搭把手，别让它漂走了！」");
            case 2 -> new Crossing("磨坊的声音",
                    papers.contains(Paper.TAG)
                        ? "老麦把货签翻过来，又读了一遍。\n「爹，谷子没坏，是水出了问题。千万别开闸。」"
                        : "水里的铁锈味越来越重。你掌心的印记亮了起来。",
                    "印记把你们带回工坊。隔壁轰的一声。\n老麦停住脚：「不对，磨轮怎么在倒着转？」");
            case 3 -> new Crossing("磨坊解围",
                    "磨偶停了。你认出红布上是阿禾的字：\n「爹，我让磨偶倒着转，好把脏水挡在村外。我去上游看看。」",
                    "老麦放下水闸，指着岸边的缆绳。\n「来，搭把手。咱们把她的船拖回来。」");
            case 4 -> new Crossing("上游孤灯",
                    answeredKnock ? "你把桨搁在岸上。船底下那三声，到底是谁敲的？"
                            : "过了渠，天就黑透了。对岸那条船只剩个模糊的影子。",
                    "上游水闸边亮着一盏灯。你掌心的印记也亮了。\n老麦说：「先回工坊。等你把枪收拾好，咱们就去找她。」");
            case 5 -> new Crossing("第一章 · 初现转机",
                    "河水清了，磨轮又顺着水流转了。水退下去，露出地窖的入口。灯下的饼纸上写着：「爹，去磨坊地窖找侧门。」",
                    "你在入口敲了三下。底下回了三声。停了一会儿，又是三声。老麦一把攥住你的手：「阿禾还活着！快，下去！」");
            default -> throw new IllegalArgumentException("Unknown stage: " + stage);
        };
    }

    String greeting(int stage) {
        return switch (stage) {
            case 1 -> "我添了两回柴，饼炉都烫手了。\n阿禾从没回来这么晚过。怕是出事了。";
            case 2 -> "还好你手快，差点就让它漂走了。\n谷子没坏，怎么水里一股铁锈味？";
            case 3 -> "你师父把转机传给你，我也放心些了。\n等等，轮轴上缠着的……那是阿禾的红布！";
            case 4 -> "船拴好了。趁天还亮，赶紧过渠。\n顺着河往上走，兴许还能追上她。";
            case 5 -> "灯罩还热着。瞧这绳结，是她打的。\n灯底下还压着张纸呢。";
            default -> throw new IllegalArgumentException("Unknown stage: " + stage);
        };
    }

    String warning(int stage) {
        return switch (stage) {
            case 1 -> "绿皮斥候跑得快，别让它追上。红芽一回吐两颗种子。\n挡住头一颗，可别急着收盾。";
            case 2 -> "投斧手隔老远就能把斧子扔过来。他一抬手，你就往旁边闪。";
            case 3 -> "蓝芽一口气吐三颗冰种，能把人冻住。记得往旁边跑。";
            case 4 -> "重刀卫有时一连砍两刀。躲过头一刀，别急着往前冲。";
            case 5 -> "紫芽一回吐四颗种子。打死它也得绕着走，地上有毒。";
            default -> throw new IllegalArgumentException("Unknown stage: " + stage);
        };
    }

    record Topic(String question, String answer) {}
    Topic localTip(int stage) {
        return switch (stage) {
            case 1 -> new Topic("面袋能打破吗？", "打吧，袋子破了还能补。面粉一扬，红芽就瞄不着你了。\n趁这五秒赶紧走，别让怪物近身。");
            case 2 -> props.all().contains(RiverProp.MUSHROOM)
                    ? new Topic("紫菇能碰吗？", "上回阿禾拿桨碰了一朵，整片林子都冒紫烟。\n等怪物凑过去再打，你自己可得站远点。")
                    : new Topic("货签去哪儿了？", "刚才箱子在水里打了个转，货签就漂走了。到出口找找，兴许还认得出字。");
            case 3 -> new Topic("五根轴有什么用？", "哪根轴没转，阿禾一听就知道。你开枪让五根轴一起转，再去北边的轴座看看。\n离刀片远点，扫着你也得挨一下。");
            case 4 -> new Topic("这渠怎么过？", props.all().contains(RiverProp.FERRY)
                    ? "岸上有拉杆，拉一下就能叫船。上了甲板，按 E 开船。" + (props.all().contains(RiverProp.SHUTTLE) ? "\n横移船不用叫，等它靠岸就行。" : "")
                    : "横移船自己来回跑。等它靠岸，走上甲板就行。");
            case 5 -> new Topic("水里怎么会有三道影子？", "阿禾说过，青色的会结冰，紫色的带毒，金色的会起火。\n你盯紧水面，我去看着闸绳。");
            default -> throw new IllegalArgumentException("Unknown stage: " + stage);
        };
    }

    String question(int stage, Page page) {
        if (stage == 2 && papers.contains(Paper.PACKING)) return "金盖箱进水了？";
        if (stage == 3 && papers.contains(Paper.TAG)) return "这是谁写的？";
        if (stage == 4 && papers.contains(Paper.ORDER)) return "给谁留的饼？";
        if (stage == 5 && papers.contains(Paper.FERRY)) return "真要敲两遍？";
        return page.question();
    }

    String reply(int stage, Page page) {
        if (stage == 2 && papers.contains(Paper.PACKING))
            return "还记得纸条上怎么写的吧？金盖箱装新谷。你看，水都从箱底渗上来了。";
        if (stage == 3 && papers.contains(Paper.TAG))
            return "阿禾的字，我认得。她说千万别开闸，咱们就只停磨偶，别动闸。";
        if (stage == 4 && papers.contains(Paper.ORDER))
            return "阿禾非让我在工单上添一句：“给装箱的人留块饼。”你猜谁装的箱？她自己。";
        if (stage == 5 && papers.contains(Paper.FERRY))
            return "第一遍我就听见了。只是想让她再敲一遍……多听一会儿。";
        return page.answer();
    }

    static RoomNode ferryRoom(GameMap map) {
        return map.rooms().stream().filter(r -> forRoom(r) != null && forRoom(r).hasBoat())
                .filter(map::mustPass).findFirst().orElseThrow();
    }

    static Page page(int stage, GameMap map) {
        return switch (stage) {
            case 1 -> new Page("等一袋面", "一早，阿禾载着新谷去了磨坊，说好午前送回第一袋面。\n过了晌午，晒谷坪上只剩几只空箱。\n你带着转机，跟老麦沿河去找她。",
                    "穿过晒谷坪，沿着运粮河找阿禾。", EnemyKind.RED_BUD,
                    "晒谷坪", "装箱台旁有张纸条，走近按 E 就能读。",
                    "阿禾的船怎么认？", "船头那块红布，是从我围裙上撕下来的。阿禾小时候总嫌围裙丑，偏偏把这块布留到了现在。");
            case 2 -> secondPage(map);
            case 3 -> new Page("倒转的磨坊", "你循着响声走出工坊。磨轮果然在倒着转。\n磨偶不停地往外喷谷子，挡住了去水闸的路。\n轮轴上缠着一块红布。是阿禾的！",
                    "穿过五轴场，让逆水磨偶停下来。", EnemyKind.BLUE_BUD,
                    "五轴场和磨坊", "开枪让转轴转起来。磨偶要砸下来时，打那根发亮的轴。",
                    "怎么让它停下来？", "脚下冒红圈就躲。盯着磨偶两边，哪根轴亮了就打哪根。等它卡住，照着肚子打！");
            case 4 -> {
                var ferry = forRoom(ferryRoom(map));
                boolean both = map.rooms().stream().map(MeadowStudyLayout::forRoom)
                        .anyMatch(r -> r != null && r.hasBoat() && r != ferry);
                yield new Page("空船逆流", "你和老麦拉着缆绳，一点点把船拖上岸。\n船是空的。阿禾一个人去了上游。\n老麦把绳子往胳膊上一绕：「你先过渠！」",
                        "坐船过渠，去上游追阿禾。", EnemyKind.GUARD, both ? "浅渠货场和渠口草场" : ferry.title,
                        both ? "横移船靠岸就能上。坐渡船要先拉杆叫船，上船后按 E 出发。" :
                        ferry == SHUTTLE_YARD ? "等横移船靠岸，直接走上甲板就行。" : "先拉动拉杆把船叫过来，上船后按 E 开船。",
                        "过了渠，怎么找她？", "对岸有把旧桨，上头刻着我跟阿禾的暗号。她小时候一找不着我，就拿桨敲船舷。");
            }
            case 5 -> new Page("一盏灯，三道影", "闸绳在木桩上绕了三圈，岸上却不见阿禾。\n灯下压着一张饼纸。你刚伸手去拿，水面就翻腾起来。\n岸上只有一盏灯，水里怎么会有三道影子？",
                    "击败失形之心，看看灯下留了什么。", EnemyKind.VIOLET_BUD,
                    "河水的源头", "盯着水面，看清三道影子各是什么颜色。",
                    "这灯是阿禾的？", "是她的。你小时候在工坊学手艺，天一黑，她就提着这盏灯去接你。");
            default -> throw new IllegalArgumentException("Unknown meadow floor: " + stage);
        };
    }
    private static Page secondPage(GameMap map) {
        var rooms = map.rooms().stream().map(MeadowStudyLayout::forRoom).toList();
        String place = "运粮河道", route = "按 Tab 打开地图。到了出口，找找那张泡湿的货签。";
        if (rooms.contains(MUSHROOM_GARDEN)) {
            place = MUSHROOM_GARDEN.title;
            route = "打中一朵紫菇，旁边的也会跟着喷毒雾。记得躲开。";
        } else if (rooms.contains(CHARCOAL_YARD)) {
            place = CHARCOAL_YARD.title;
            route = "火药桶会爆炸。等敌人靠近再开枪。";
        } else if (rooms.contains(CRATE_LANES)) {
            place = CRATE_LANES.title;
            route = "箱子挡住了去路，就开枪把它打碎。";
        } else if (rooms.contains(RUINS)) {
            place = RUINS.title;
            route = "借断墙挡飞斧，别被近身的敌人堵住。";
        }
        return new Page("金盖下的紫斑", "你和老麦把金盖箱从桥下拖上岸。\n箱底长满紫菇，连麻绳都染紫了。\n老麦掰开一粒谷子：「怪了，里面还是白的。」",
                "沿着箱子漂来的方向去找磨坊。", EnemyKind.AXEMAN, place, route,
                "谷子还能吃吗？", "谷子还挺香。倒是水里这股铁锈味，我以前只在磨坊的地窖里闻到过。");
    }

    record State(boolean introduced, boolean shared, boolean answeredKnock, List<Paper> papers, Set<RiverProp> seenProps) {}

    State save() { return new State(introduced, shared, answeredKnock, papers(), Set.copyOf(seen)); }

    static MillStory restore(State state) {
        var story = new MillStory();
        story.introduced = state.introduced;
        story.shared = state.shared;
        story.answeredKnock = state.answeredKnock;
        story.papers.addAll(state.papers);
        story.seen.addAll(state.seenProps);
        return story;
    }
}
