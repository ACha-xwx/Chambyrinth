package com.chambyrinth;

import com.chambyrinth.map.RoomShape;
import org.junit.jupiter.api.Test;
import java.util.EnumSet;
import java.util.List;
import static com.chambyrinth.MeadowStudyLayout.*;
import static org.junit.jupiter.api.Assertions.*;

class MillStoryTest {
    @Test void theLessonLeadsFromTheFamilyToTheSealAndOnlyOffersUnclaimedAbilities() {
        var intro = MillStory.workshop(1,false);
        assertEquals(List.of(MillStory.Picture.FAMILY,MillStory.Picture.FORGE,MillStory.Picture.LINE,
                MillStory.Picture.SEAL),intro.stream().map(MillStory.Beat::picture).toList());
        assertTrue(intro.getFirst().scene().contains("学徒"));
        assertTrue(intro.get(2).words().contains("改枪券"));
        assertTrue(intro.getLast().words().contains("阿禾"));
        assertEquals(MillStory.Picture.HIVE,MillStory.workshop(4,true).getFirst().picture());
        for (int stage : new int[]{4,5}) {
            assertEquals(MillStory.Picture.ABILITY,MillStory.workshop(stage,true).getLast().picture());
            assertTrue(MillStory.workshop(stage,false).stream().noneMatch(b -> b.picture()==MillStory.Picture.ABILITY));
        }
    }

    @Test void spiritSetsTheChallengeAndRecallsTheOarOnlyIfItWasAnswered() {
        var challenge = MillStory.trialChallenge(false);
        assertTrue(MillStory.trialChallenge(true).getFirst().text().contains("钟"));
        assertFalse(challenge.getFirst().text().contains("钟"));
        assertTrue(challenge.getFirst().text().contains(DealerBattle.NAME));
        assertTrue(challenge.stream().anyMatch(l -> l.text().contains("靶盘") && l.text().contains("故障")));
        var story = new MillStory();
        var normal = story.slotSpiritDialogue();
        assertFalse(normal.stream().anyMatch(l -> l.text().contains("敲")));
        assertTrue(story.crossing(3).words().contains("工坊"));
        assertTrue(story.crossing(3).words().contains("磨轮"));
        story.keep(MillStory.Paper.FERRY);
        assertEquals(normal, story.slotSpiritDialogue());
        story.answeredKnock = true;
        var replay = MillStory.restore(story.save()).slotSpiritDialogue();
        assertTrue(replay.stream().anyMatch(l -> l.text().contains("船底敲了三下")));
        assertEquals(normal.getLast(), replay.getLast());
    }

    @Test void gateLeadsToTheCellarEvenWhenTheLetterAndOarAreMissed() {
        var story = new MillStory();
        var end=story.crossing(5);
        assertTrue(end.title().contains("初现转机"));
        assertTrue(end.scene().contains("侧门"));
        assertTrue(end.words().contains("阿禾还活着"));
        assertTrue(story.papers().isEmpty());
        assertTrue(MillStory.Paper.LAST.text.contains("铁门"));
        assertFalse(story.shared);
    }

    @Test void crossingsRecallOptionalDiscoveriesWithoutRequiringThem() {
        var story = new MillStory();
        var first = story.crossing(1);
        assertTrue(first.scene().contains("桥下"));
        assertTrue(first.words().contains("阿禾"));
        assertTrue(MillStory.page(2,campaign(17,2)).story().contains("金盖箱从桥下拖上岸"));
        story.keep(MillStory.Paper.PACKING);
        assertNotEquals(first.scene(),story.crossing(1).scene());
        assertEquals(first.words(),story.crossing(1).words());
        var second = story.crossing(2);
        story.keep(MillStory.Paper.TAG);
        assertNotEquals(second.scene(),story.crossing(2).scene());
        var third = story.crossing(3);
        story.answeredKnock = true;
        assertNotEquals(third.scene(),story.crossing(3).scene());
        assertEquals(List.of(MillStory.Paper.PACKING,MillStory.Paper.TAG),story.papers());
    }

    @Test void propGuideTracksRoomsAndOnlyIntroducesEachPropOncePerRun() {
        assertEquals(EnumSet.of(RiverProp.MUSHROOM,RiverProp.STONE),RiverProp.inRoom(MUSHROOM_GARDEN));
        assertTrue(RiverProp.inRoom(null).isEmpty());
        var seen = EnumSet.noneOf(RiverProp.class);
        for (int seed=0;seed<12;seed++) {
            var story = new MillStory();
            var previous = EnumSet.noneOf(RiverProp.class);
            for (int stage=1;stage<=5;stage++) {
                var map = campaign(seed+stage-1,stage);
                story.enterFloor(map);
                var props = story.props;
                assertEquals(props.all().stream().filter(p -> !previous.contains(p)).toList(),props.fresh());
                for (var room : map.rooms()) assertTrue(props.all().containsAll(RiverProp.inRoom(forRoom(room))));
                if (stage==1) assertTrue(props.fresh().contains(RiverProp.FLOUR));
                if (stage==2) assertEquals(props.all().contains(RiverProp.MUSHROOM),story.localTip(stage).question().contains("紫菇"));
                if (stage==3) assertEquals(props.all().contains(RiverProp.FERRY),story.localTip(stage).answer().contains("拉杆"));
                previous.addAll(props.all());
            }
            seen.addAll(previous);
        }
        assertEquals(EnumSet.allOf(RiverProp.class),seen);
    }

    @Test void rosterIntroducesEveryKindOnce() {
        var seen = EnumSet.noneOf(EnemyKind.class);
        for (int stage=1;stage<=5;stage++) {
            for (var kind : GrassRoster.introduced(stage)) {
                assertTrue(seen.add(kind));
                assertFalse(MillStory.entry(kind).advice().isBlank());
            }
            assertEquals(seen,EnumSet.copyOf(GrassRoster.available(stage)));
        }
        assertEquals(EnumSet.allOf(EnemyKind.class),seen);
        assertEquals(List.of(EnemyKind.SCOUT,EnemyKind.MOLE_GOBLIN,EnemyKind.RED_BUD),GrassRoster.introduced(1));
        for (var type : GrassEnemy.EliteType.values())
            if (type!=GrassEnemy.EliteType.NONE) assertFalse(MillStory.eliteEntry(type).advice().isBlank());
    }

    @Test void eachBriefingMatchesLandmarksAndEnemyUnlocks() {
        var enemies = List.of(EnemyKind.RED_BUD,EnemyKind.AXEMAN,EnemyKind.BLUE_BUD,EnemyKind.GUARD,EnemyKind.VIOLET_BUD);
        var boats = EnumSet.noneOf(MeadowStudyLayout.class);
        for (int seed=0; seed<48; seed++) {
            for (int stage=1; stage<=5; stage++) {
                var map = campaign(seed+stage-1,stage);
                var page = MillStory.page(stage,map);
                assertEquals(enemies.get(stage-1),page.enemy());
                assertNotNull(getClass().getResource("/art/story/river-"+stage+".png"));
                if (stage == 2) assertEquals(map.rooms().stream().anyMatch(r -> forRoom(r)==MUSHROOM_GARDEN),
                        page.landmark().equals(MUSHROOM_GARDEN.title));
                if (stage == 3) {
                    var room = MillStory.ferryRoom(map);
                    assertTrue(map.mustPass(room));
                    boats.add(forRoom(room));
                    assertTrue(page.landmark().contains(forRoom(room).title));
                    for (var boat : List.of(CHANNEL_MEADOW,SHUTTLE_YARD)) {
                        boolean present = map.rooms().stream().anyMatch(r -> forRoom(r)==boat);
                        assertEquals(present, page.route().contains(boat==CHANNEL_MEADOW ? "拉杆" : "横移船"));
                    }
                }
                var exit = map.room(map.exitId()).template();
                assertEquals(stage==3 || stage==4 || stage==5, exit.shape()==RoomShape.CIRCLE);
                if (stage==3 || stage==4 || stage==5) {
                    assertTrue(exit.obstacles().isEmpty());
                    assertEquals(stage==5 ? 32 : 26, exit.widthTiles());
                }
            }
        }
        assertEquals(EnumSet.of(CHANNEL_MEADOW,SHUTTLE_YARD),boats);
    }

    @Test void optionalPapersOnlyAlterDialogueAndAreUniquePerRun() {
        var story = new MillStory();
        var page = MillStory.page(5,campaign(14,5));
        String before = story.reply(5,page);
        story.keep(MillStory.Paper.FERRY);
        story.keep(MillStory.Paper.FERRY);
        assertNotEquals(before,story.reply(5,page));
        assertEquals(List.of(MillStory.Paper.FERRY),story.papers());
        assertEquals(before,new MillStory().reply(5,page));
        assertTrue(new MillStory().papers().isEmpty());
    }
}
