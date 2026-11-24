package com.chambyrinth;

import org.junit.jupiter.api.Test;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import static org.junit.jupiter.api.Assertions.*;

class GameSoundTest {
    @Test void everyCueDecodesWithHeadroomAndHasFadedEnds() throws Exception {
        for (var cue : GameSound.values()) {
            var url=getClass().getResource("/assets/sounds/"+cue.file);
            assertNotNull(url,cue.file);
            var target=new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,44100,16,1,2,44100,false);
            try(var source=AudioSystem.getAudioInputStream(url);
                var stream=AudioSystem.getAudioInputStream(target,source)) {
                var format=stream.getFormat();
                assertEquals(AudioFormat.Encoding.PCM_SIGNED,format.getEncoding());
                assertEquals(44100,format.getSampleRate());
                assertEquals(16,format.getSampleSizeInBits());
                assertEquals(1,format.getChannels());
                byte[] pcm=stream.readAllBytes();
                int peak=0;
                for(int i=0;i<pcm.length;i+=2) {
                    int sample=(short)((pcm[i]&255)|(pcm[i+1]<<8));
                    if(i==0 || i==pcm.length-2) assertTrue(Math.abs(sample)<=16,cue.file);
                    peak=Math.max(peak,Math.abs(sample));
                }
                assertTrue(peak>1000 && peak<16000,cue.file);
            }
        }
    }
    @Test void pelletsShareTheFamilyVoiceWhileOtherCuesRemainAvailable() {
        long now=System.nanoTime();
        assertTrue(GameSound.ORC_HURT.accept(now));
        for(int pellet=0;pellet<12;pellet++) assertFalse(GameSound.ORC_HURT.accept(now));
        assertTrue(GameSound.PLANT_HURT.accept(now));
        assertFalse(GameSound.ORC_HURT.accept(now+219_000_000L));
        assertTrue(GameSound.ORC_HURT.accept(now+220_000_000L));
    }
}
