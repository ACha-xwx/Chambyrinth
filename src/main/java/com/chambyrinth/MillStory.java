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
                    "听你说河里出了怪物，师父撂下锤子，掀开炉边的粗布。底下是台九格老虎机，他投进去一张铜签。",
                    "「救人要紧，等不及我一件件打了。这台叫“转机”，里头住着个挑嘴的小机灵，认主才肯出全力。先拉一把试试手。」", "试拉摇杆"),
                new Beat(Picture.LINE, "一张券，九个格子",
                    "你拉下摇杆。咔、咔、咔。三个蜂纹排成一行，炉口掉出一件枪械配件。",
                    "「那张铜签叫改枪券，路上记得捡。一张转一次。三个相同的图案连成一线就出配件，斜着也算。」", "伸出手"),
                new Beat(Picture.SEAL, "把「转机」带上",
                    "师父把九格铜印按在你掌心，只有中间一排亮了。「先借你用。哪天九格都亮了，就是那小家伙认你当主人了。」",
                    "老麦站在门口，攥着围裙的一角。\n「带上转机，替我沿河找找阿禾。你俩那份饼，我留着。」", "我去找她"));
            case 4 -> List.of(
                new Beat(Picture.HIVE, "转机认主了",
                    "你把手往改枪机上一搭，九盏灯全亮了。师父从案底摸出一枚蜂群晶芯，笑着塞进槽里。",
                    "「连千手庄家都难不倒你！拿券试试这台吧。宝箱房里的主题转机最多能免费转三次，哪系晶芯亮，就出哪系配件。」", "再听一句"),
                new Beat(Picture.ABILITY, "能力老虎机",
                    "「既然它肯听你的，摊开手，看看它还藏着什么本事。」三个光纹从轮上落进你掌心。",
                    "「挑一项能力，这一路都能用，不花改枪券。上游磨坊动静不对，把枪改顺手再出发。」", "选择能力"));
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
            case 2 -> new Crossing("空船与微光",
                    papers.contains(Paper.TAG)
                        ? "老麦把货签翻过来，又读了一遍：\n「爹，谷子没坏，是水出了问题。千万别开闸。」\n前头河面变宽，一条空船正拴在浅渠岸边。"
                        : "水里的铁锈味越来越重。前头河面变宽，暮色里只见一条空船孤零零拴在渠口。",
                    "你刚踏上木栈道，掌心的九格印记突然发烫发亮。\n老麦急了：「那是阿禾的船！前面渠里怎么立起几根发光的铜柱？」");
            case 3 -> new Crossing("转机认主",
                    answeredKnock
                        ? "千手庄家停了，桥边的铜柱泛起金光。\n笃、笃、笃。跟船底传来的那三声一样。\n这回，响的是你掌心的铜印。"
                        : "千手庄家停了，桥边的铜柱泛起金光。\n机灵跳回你掌心，九格铜印全亮了。",
                    "机灵：「我认你啦！回工坊改枪去。」\n上游传来一声闷响。老麦抬起头：\n「磨轮怎么倒着转了？」");
            case 4 -> new Crossing("磨坊解围",
                    "逆水磨偶停了，漆黑的渠水慢慢转清。你擦净红布上的机油，认出阿禾的字：\n「爹，我让磨偶倒着转，好把脏水挡在村外。我去上游看看。」",
                    "水闸远处亮着一盏孤灯，你掌心的印记再次亮起。\n老麦稳住声音：「先回工坊整备好。今晚，咱们接她回家。」");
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
            case 3 -> "那是阿禾的船，船是空的！\n你掌心的印记亮得扎眼，前头铜柱怕是冲你来的。";
            case 4 -> "转机认了你这个主，我心里踏实多了。\n等等，轮轴上缠着的……那是阿禾的红布！";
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
    enum Speaker { MILLER, PLAYER, SPIRIT }
    record DialogueLine(Speaker speaker, String text) {}

    static List<DialogueLine> trialChallenge(boolean rangBell) {
        return List.of(
                new DialogueLine(Speaker.SPIRIT, rangBell
                        ? "那口钟是你敲的吧？震得我差点从炉子里掉出来！来，把千手庄家打停，我就认你这个主。"
                        : "桥边的灯是我点的。看见千手庄家了吗？让它停下来，我就认你这个主。"),
                new DialogueLine(Speaker.PLAYER, "跟工坊的转机一样，也是九个格子。可这么高，我怎么够得着摇杆？"),
                new DialogueLine(Speaker.SPIRIT, "用你的枪呀！打亮起的靶盘，转轮就会停。中间那排有两个「故障」，炉子就会炸膛。"),
                new DialogueLine(Speaker.PLAYER, "趁它炸膛，打炉心。来吧！")
        );
    }

    List<DialogueLine> slotSpiritDialogue() {
        return List.of(
                new DialogueLine(Speaker.SPIRIT, "停了，停了！手伸过来。瞧，九格全亮了。"),
                new DialogueLine(Speaker.PLAYER, "连桥边的铜柱也变成金色了。你一直跟着我？"),
                new DialogueLine(Speaker.SPIRIT, answeredKnock
                        ? "你敲了两遍桨，老麦在岸上答你。我怕你听不见，也在船底敲了三下。"
                        : "你上船的时候，我就躲在船底。你光顾着看对岸，哪会发现我？"),
                new DialogueLine(Speaker.PLAYER, "那你见过阿禾吗？"),
                new DialogueLine(Speaker.SPIRIT, "没见着。可你听，上游的磨轮响得不对。走，回工坊，我帮你改枪。"),
                new DialogueLine(Speaker.PLAYER, "好。麦叔，咱们改好枪就去磨坊！")
        );
    }

    private boolean hasProp(RiverProp prop) {
        return props != null && props.all().contains(prop);
    }

    /** Alternating Lao Mai and apprentice conversation tailored to each stage, clues and props. */
    List<DialogueLine> dialogue(int stage, Page page) {
        return switch (stage) {
            case 1 -> List.of(
                    new DialogueLine(Speaker.MILLER, "炉子都添了两回柴了，还不见阿禾回来。她送谷子从没这么晚过，怕是半路出了事。"),
                    new DialogueLine(Speaker.PLAYER, "麦叔，我带上师父借我的转机，沿河去找她。她那条船怎么认？"),
                    new DialogueLine(Speaker.MILLER, "船头系着块红布，从我旧围裙上撕的。她小时候总嫌围裙难看，偏把那块布留到了现在。"),
                    new DialogueLine(Speaker.PLAYER, "我记住了。晒谷坪堆着那么多面袋，打起来弄破了怎么办？"),
                    new DialogueLine(Speaker.MILLER, "破了再补，扬起的面粉正好能糊住红芽的眼。它一回吐两颗种弹，挡住第一颗可别急着收盾。"),
                    new DialogueLine(Speaker.PLAYER, "绿皮斥候跑得快，我正好借着面粉甩开它。麦叔，我先去晒谷坪。")
            );
            case 2 -> {
                boolean hasPacking = papers.contains(Paper.PACKING);
                boolean hasMushroom = hasProp(RiverProp.MUSHROOM);
                yield List.of(
                        new DialogueLine(Speaker.MILLER, "还好你捞得快，差点让这箱谷子漂走了。你闻闻，河水里怎么有股铁锈味？"),
                        new DialogueLine(Speaker.PLAYER, hasPacking
                                ? "装箱台的纸条上说，金盖箱里都是新谷。箱底都湿透了，谷子还能吃吗？"
                                : "箱底泡得发紫了，里面的谷子还能吃吗？"),
                        new DialogueLine(Speaker.MILLER, "谷子闻着还香，没坏。倒是这股铁锈味，我以前只在磨坊地窖里闻过。"),
                        new DialogueLine(Speaker.PLAYER, hasMushroom
                                ? "水边还长了一片紫蘑菇，能碰吗？"
                                : "那得去磨坊看看。咦，箱子上的货签呢？"),
                        new DialogueLine(Speaker.MILLER, hasMushroom
                                ? "离远点！上回阿禾拿桨一戳，紫烟就漫了整片林子。等怪靠近再开枪打蘑菇。碰上投斧手，他一抬手你就往旁边闪。"
                                : "箱子打了个转，货签就漂走了。去前头出口找找。路上留神投斧手，他一抬手你就往旁边闪。"),
                        new DialogueLine(Speaker.PLAYER, "麦叔，你看好这箱谷子。我从河口往上游找，看看这股铁锈味是从哪儿来的。")
                );
            }
            case 3 -> {
                boolean hasTag = papers.contains(Paper.TAG);
                boolean hasFerry = hasProp(RiverProp.FERRY);
                boolean hasShuttle = hasProp(RiverProp.SHUTTLE);
                String boatHint = hasFerry
                        ? "拉一下岸边拉杆叫渡船，上甲板按 E 开船" + (hasShuttle ? "；横移船不用叫，等它靠岸直接走上去。" : "。")
                        : "横移船自己来回跑，等它靠岸直接走上去就行。";
                yield List.of(
                        new DialogueLine(Speaker.MILLER, "船是空的，阿禾肯定往磨坊去了。你瞧，河边的铜柱怎么跟你掌心的印记一起亮了？"),
                        new DialogueLine(Speaker.PLAYER, hasTag
                                ? "师父说转机里的小机灵要考我，八成就是这儿。麦叔，阿禾在货签背面留了句话：水有问题，千万别开闸。"
                                : "师父说转机里的小机灵认了主才肯出全力。这一路铜柱，八成是它在给我引路。"),
                        new DialogueLine(Speaker.MILLER, "对岸有把旧桨，刻着我和阿禾的暗号。你过了渠，帮我看看她留了什么话。"),
                        new DialogueLine(Speaker.PLAYER, "好。这渠这么宽，我怎么坐船过去？"),
                        new DialogueLine(Speaker.MILLER, boatHint + "当心蓝芽，它一口气能吐三颗冰种。过桥看看铜柱，中间那排灯，跟你手上的一模一样。"),
                        new DialogueLine(Speaker.PLAYER, "麦叔，帮我把船拴稳。我过了试炼就回工坊改枪，再去磨坊找阿禾。")
                );
            }
            case 4 -> {
                boolean hasFerry = papers.contains(Paper.FERRY);
                boolean hasTag = papers.contains(Paper.TAG);
                yield List.of(
                        new DialogueLine(Speaker.MILLER, "转机认了主，枪也改好了，这下我放心了。等等，轮轴上缠着的那块红布，是阿禾船头的！"),
                        new DialogueLine(Speaker.PLAYER, hasTag
                                ? "阿禾在货签上说水有问题，千万别开闸。你看这渠水越往里越黑，磨轮倒着转，该不会是她自己动的？"
                                : hasFerry
                                ? "刚才那把断桨上还刻着你们的暗号，阿禾一定是冲着磨坊来的。你看这渠水越往里越浑，磨轮怎么在倒着转？"
                                : "你看这渠水越往里越黑，磨轮还在往外倒喷谷子，把水闸的路全堵死了。这大家伙怎么停？"),
                        new DialogueLine(Speaker.MILLER, "她八成想把脏水挡在村外。别碰水闸，先让逆水磨偶停下来。脚下冒红圈就躲，哪根轴亮就打哪根。等它卡住了，再打肚子。"),
                        new DialogueLine(Speaker.PLAYER, "那前面竖着的五根大轴呢？"),
                        new DialogueLine(Speaker.MILLER, "开枪打那五根轴，让它们一起转，才能去北边的轴座。小心刀片。重刀卫也会连砍两刀，躲过第一刀先别靠近。"),
                        new DialogueLine(Speaker.PLAYER, "我去停下磨偶，看看渠水能不能变清。麦叔，那块红布我也会带回来。")
                );
            }
            case 5 -> {
                boolean hasFerry = papers.contains(Paper.FERRY);
                boolean hasOrder = papers.contains(Paper.ORDER);
                yield List.of(
                        new DialogueLine(Speaker.MILLER, "灯罩还是热的，绳结也是阿禾打的。她刚走不久。你看，灯下还压着张饼纸。"),
                        new DialogueLine(Speaker.PLAYER, hasFerry
                                ? "阿禾在断桨上刻了句“爹耳背，得敲两遍”。麦叔，你第一遍就听见了吧？"
                                : hasOrder
                                ? "麦叔，五轴工单上写着给装箱的人留块饼，阿禾这回是不是偷偷替你装的箱？"
                                : "这盏灯我认得，是阿禾常提着的那盏吧？"),
                        new DialogueLine(Speaker.MILLER, hasFerry
                                ? "听见了……就是想多听她敲两声。咦，岸上只有一盏灯，水里怎么有三道影子？"
                                : hasOrder
                                ? "可不是，那丫头嘴上不说，心里惦记着呢。今晚怪了，岸上只有一盏灯，水里怎么晃着三道影？"
                                : "可不是。你小时候在工坊学手艺晚归，天一黑她就提着这灯去接你。今晚怪了，一盏灯怎么在水里照出三道影？"),
                        new DialogueLine(Speaker.PLAYER, "一道青，一道紫，还有一道金的，都在水里绕圈。阿禾跟你提过吗？"),
                        new DialogueLine(Speaker.MILLER, "提过。青影会结冰，紫影带毒，金影会起火。还得当心紫芽，一回吐四颗种弹，死后地上也有毒。你盯着水面，我守闸绳。"),
                        new DialogueLine(Speaker.PLAYER, "麦叔，守好闸绳。我去对付水里那家伙，拿回饼纸，咱们就去接阿禾回家。")
                );
            }
            default -> throw new IllegalArgumentException("Unknown stage: " + stage);
        };
    }
    Topic localTip(int stage) {
        return switch (stage) {
            case 1 -> new Topic("面袋能打破吗？", "打吧，袋子破了还能补。面粉一扬，红芽就瞄不着你了。\n趁这五秒赶紧走，别让怪物近身。");
            case 2 -> props.all().contains(RiverProp.MUSHROOM)
                    ? new Topic("紫菇能碰吗？", "上回阿禾拿桨碰了一朵，整片林子都冒紫烟。\n等怪物凑过去再打，你自己可得站远点。")
                    : new Topic("货签去哪儿了？", "刚才箱子在水里打了个转，货签就漂走了。到出口找找，兴许还认得出字。");
            case 3 -> new Topic("这渠怎么过？", props.all().contains(RiverProp.FERRY)
                    ? "岸上有拉杆，拉一下就能叫船。上了甲板，按 E 开船。" + (props.all().contains(RiverProp.SHUTTLE) ? "\n横移船不用叫，等它靠岸就行。" : "")
                    : "横移船自己来回跑。等它靠岸，走上甲板就行。");
            case 4 -> new Topic("五根轴有什么用？", "哪根轴没转，阿禾一听就知道。你开枪让五根轴一起转，再去北边的轴座看看。\n离刀片远点，扫着你也得挨一下。");
            case 5 -> new Topic("水里怎么会有三道影子？", "阿禾说过，青色的会结冰，紫色的带毒，金色的会起火。\n你盯紧水面，我去看着闸绳。");
            default -> throw new IllegalArgumentException("Unknown stage: " + stage);
        };
    }

    String question(int stage, Page page) {
        if (stage == 2 && papers.contains(Paper.PACKING)) return "金盖箱进水了？";
        if (stage == 3 && papers.contains(Paper.TAG)) return "这是谁写的？";
        if (stage == 4 && papers.contains(Paper.FERRY)) return "断桨上刻了啥？";
        if (stage == 5 && papers.contains(Paper.FERRY)) return "真要敲两遍？";
        if (stage == 5 && papers.contains(Paper.ORDER)) return "给谁留的饼？";
        return page.question();
    }

    String reply(int stage, Page page) {
        if (stage == 2 && papers.contains(Paper.PACKING))
            return "还记得纸条上怎么写的吧？金盖箱装新谷。你看，水都从箱底渗上来了。";
        if (stage == 3 && papers.contains(Paper.TAG))
            return "阿禾的字，我认得。她说水有问题别开闸。先过眼前这关，咱们直奔磨坊！";
        if (stage == 4 && papers.contains(Paper.FERRY))
            return "那是阿禾小时候跟我定下的敲船暗号。她人就在上游，先把眼前这磨偶停了。";
        if (stage == 5 && papers.contains(Paper.FERRY))
            return "第一遍我就听见了。只是想让她再敲一遍……多听一会儿。";
        if (stage == 5 && papers.contains(Paper.ORDER))
            return "阿禾非让我在工单上添一句：“给装箱的人留块饼。”你猜谁装的箱？她自己。";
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
            case 3 -> {
                var ferry = forRoom(ferryRoom(map));
                boolean both = map.rooms().stream().map(MeadowStudyLayout::forRoom)
                        .anyMatch(r -> r != null && r.hasBoat() && r != ferry);
                yield new Page("空船与试炼", "阿禾的船拴在渠口，船上没人。\n桥边的铜柱上亮起一排蓝灯。你掌心的铜印也亮了。\n对岸响起转轮声。有人在你手心里喊：「这边！」",
                        "过渠，打停千手庄家，通过机灵的试炼。", EnemyKind.BLUE_BUD,
                        (both ? "浅渠货场、渠口草场" : ferry.title) + "与试炼台",
                        both ? "横移船靠岸就能上。坐渡船要先拉杆叫船，上船后按 E 出发。" :
                        ferry == SHUTTLE_YARD ? "等横移船靠岸，直接走上甲板就行。" : "先拉动拉杆把船叫过来，上船后按 E 开船。",
                        "对岸的炉子怎么也会转？", "听师父说，机灵用它考人。等你手上九格全亮了，咱们就回工坊改枪。");
            }
            case 4 -> new Page("倒转的磨坊", "转机认主后，你刚改好枪赶到上游，磨轮果然在倒着转。\n越靠近磨坊，渠水越发漆黑浑浊，逆水磨偶正堵在水闸前。\n轮轴上缠着一块红布。是阿禾的！",
                    "穿过五轴场，让逆水磨偶停下来。", EnemyKind.GUARD,
                    "五轴场和磨坊", "打转五根轴。磨偶重碾时，集中打那根发亮的轮轴。",
                    "怎么让它停下来？", "脚下冒红圈就躲。盯着磨偶两边，哪根轴亮了就打哪根。等它卡住，照着肚子打！");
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
