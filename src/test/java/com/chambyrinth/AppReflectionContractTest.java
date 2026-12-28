package com.chambyrinth;

import com.almasb.fxgl.entity.Entity;
import com.chambyrinth.map.ExplorationState;
import com.chambyrinth.map.GameMap;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AppReflectionContractTest {
    @Test void playthroughEntryPoints() throws Exception {
        method("addFixture", String.class, double.class, double.class, String.class, String.class, Color.class);
        method("equip", WeaponState.Profile.class);
        method("loadTrainingArea", WorkshopTraining.Area.class);
        method("result", boolean.class);
        method("setMode", RunMode.class);
        method("startLevel", long.class);
        for (String name : List.of("advanceStage", "bindCameraToPlayer", "checkRoomTransition",
                "handleEscape", "refreshStats", "showWorkshop", "startCampaignStage")) method(name);
        assertEquals(List.of("id", "x", "y", "title", "description", "sprite", "entity", "captionEntity",
                "prompt", "paper"), java.util.Arrays.stream(ChambyrinthApp.Fixture.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).toList());
    }

    private void method(String name, Class<?>... args) throws Exception {
        var method = ChambyrinthApp.class.getDeclaredMethod(name, args);
        assertEquals(void.class, method.getReturnType(), name);
        assertFalse(Modifier.isStatic(method.getModifiers()), name);
    }

    private void field(String name, Class<?> type) throws Exception {
        var field = ChambyrinthApp.class.getDeclaredField(name);
        assertEquals(type, field.getType(), name);
        assertEquals(0, field.getModifiers() & (Modifier.PRIVATE | Modifier.PUBLIC | Modifier.PROTECTED | Modifier.STATIC), name);
    }

    @Test void reflectedStateLivesOnApp() throws Exception {
        field("runSeed", long.class);
        field("loop", CampaignLoop.class);
        field("dailyRun", boolean.class);
        field("dailyDate", LocalDate.class);
        field("lastReportText", String.class);
        field("economy", RunEconomy.class);
        field("machine", SlotMachine.class);
        field("mimic", MimicFight.class);
        field("noticeText", Label.class);
        field("switchPrompt", SwitchPrompt.class);
        field("tutorialCue", Label.class);
        field("trainingGuide", TrainingGuideOverlay.class);
        field("noticeTime", double.class);
        field("settingsStore", SettingsStore.class);
        field("transferLayer", Pane.class);
        field("floorTransfer", FloorTransfer.class);
        field("music", GameMusic.class);
        field("developer", DeveloperOptions.class);
        field("resident", RoomResident.class);
        field("indoorDoor", IndoorDoor.class);
        field("solidBounds", List.class);
        field("uiLayer", Pane.class);
        field("miniMap", Canvas.class);
        field("playerSprite", ImageView.class);
        field("art", PixelArt.class);
        field("player", Entity.class);
        field("equippedGun", HeldWeapon.class);
        field("dash", DashState.class);
        field("iceFreeze", IceFreezeState.class);
        field("vineBinding", PlayerBindingState.class);
        field("weapons", WeaponState.class);
        field("shots", ShotField.class);
        field("studyRooms", List.class);
        field("studyFerries", Map.class);
        field("triggerHeld", boolean.class);
        field("scoped", boolean.class);
        field("workshop", boolean.class);
        field("training", WorkshopTraining.class);
        field("trainingRoomSweep", TrainingRoomSweep.class);
        field("trainingHint", Label.class);
        field("trainingFeedback", Label.class);
        field("trainingMarker", Label.class);
        field("trainingHud", TrainingHud.class);
        field("trainingMeterPanel", VBox.class);
        field("vitals", PlayerVitals.class);
        field("battle", GrassBattle.class);
        field("meadowLighting", MeadowLighting.class);
        field("meadowAtmosphere", MeadowAtmosphere.class);
        field("combatWorld", GrassBattle.World.class);
        field("battleDoors", BattleDoors.class);
        field("boss", BossBattle.class);
        field("story", MillStory.class);
        field("page", MillStory.Page.class);
        field("bossIntroduction", SlimeIntroduction.class);
        field("bossHud", Node.class);
        field("bossDefeated", boolean.class);
        field("reflect", ReflectShield.class);
        field("parryFeedback", ParryFeedback.class);
        field("hitStop", HitStop.class);
        field("combatVitals", CombatVitalsHud.class);
        field("combatLoadout", CombatLoadoutHud.class);
        field("tickets", int.class);
        field("stageNumber", int.class);
        field("clearedRooms", int.class);
        field("chestsTaken", int.class);
        field("gameMap", GameMap.class);
        field("exploration", ExplorationState.class);
        field("mode", RunMode.class);
        field("activeFloor", String.class);
        field("currentRoomId", int.class);
        field("playerX", double.class);
        field("playerY", double.class);
        field("mapExpanded", boolean.class);
        field("fpsLabel", Label.class);
        field("borderlessWindow", BorderlessWindow.class);
        field("menuOverlay", StackPane.class);
        field("modalOverlay", StackPane.class);
        field("interactionTitle", Label.class);
        field("interactables", List.class);
    }
}
