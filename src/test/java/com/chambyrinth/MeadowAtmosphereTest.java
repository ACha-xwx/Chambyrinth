package com.chambyrinth;

import com.chambyrinth.map.MapGenerator;
import javafx.application.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class MeadowAtmosphereTest {
    @BeforeAll static void toolkit() { try { Platform.startup(()->{}); } catch(IllegalStateException started) { } }
    private Preferences prefs;

    @BeforeEach void open() { prefs=Preferences.userRoot().node("com/chambyrinth/test/atmosphere/"+UUID.randomUUID()); }
    @AfterEach void close() throws Exception { prefs.removeNode(); }

    @Test void floorParticlesMatchTheFiveFloorAtmosphereAndRespectVisualOptions() {
        var visuals=new VisualOptions(prefs);
        var map=new MapGenerator(1).generate(654184L);
        var lighting=new MeadowLighting(map,654184L,1);
        var morning=new MeadowAtmosphere(lighting,1,654184L,visuals);
        assertEquals(java.util.List.of(MeadowAtmosphere.ParticleKind.DANDELION_SEED),morning.particleKinds());
        assertTrue(morning.particleCount()>0);
        double before=morning.view.getOpacity();
        visuals.set(VisualOptions.Channel.PARTICLES,0);
        assertEquals(0,morning.view.getOpacity());
        visuals.set(VisualOptions.Channel.PARTICLES,before);
        morning.update(1);

        var afternoon=new MeadowAtmosphere(new MeadowLighting(map,654184L,2),2,654184L,visuals);
        var canopy=new MeadowAtmosphere(new MeadowLighting(map,654184L,3),3,654184L,visuals);
        var dusk=new MeadowAtmosphere(new MeadowLighting(map,654184L,4),4,654184L,visuals);
        var blueHour=new MeadowAtmosphere(new MeadowLighting(map,654184L,5),5,654184L,visuals);
        assertEquals(0,afternoon.particleCount());
        assertEquals(0,canopy.particleCount());
        assertTrue(dusk.particleKinds().contains(MeadowAtmosphere.ParticleKind.LEAF));
        assertTrue(dusk.particleKinds().contains(MeadowAtmosphere.ParticleKind.EMBER));
        assertEquals(java.util.List.of(MeadowAtmosphere.ParticleKind.SPORE),blueHour.particleKinds());
        blueHour.update(.5);
    }
}
