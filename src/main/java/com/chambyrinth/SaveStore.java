package com.chambyrinth;

import java.io.IOException;
import java.nio.file.*;
import java.util.Optional;

import static java.nio.file.StandardCopyOption.*;

final class SaveStore {
    private final Path directory;

    SaveStore() { this(defaultDirectory()); }
    SaveStore(Path directory) { this.directory = directory; }

    private static Path defaultDirectory() {
        String override = System.getProperty("chambyrinth.saveDir");
        if (override != null && !override.isBlank()) return Path.of(override);
        // Test classes are also on the classpath of standalone FXGL playthroughs.
        if (SaveStore.class.getResource("GrassPlaythrough.class") != null
                || System.getProperty("surefire.test.class.path") != null || ChambyrinthApp.ROOM_STUDY)
            return Path.of(System.getProperty("java.io.tmpdir"), "chambyrinth-" + java.util.UUID.randomUUID());
        return Path.of(System.getProperty("user.home"), ".chambyrinth");
    }

    PlayerProfile loadProfile() {
        return read("profile.json", PlayerProfile.State.class).map(PlayerProfile::new).orElseGet(PlayerProfile::new);
    }
    Optional<RunSaveData> loadRun() {
        return read("active_run.json", RunSaveData.class).filter(RunSaveData::validLocation);
    }
    boolean saveProfile(PlayerProfile profile) { return write("profile.json", profile.save()); }
    boolean saveRun(RunSaveData data) { return write("active_run.json", data); }

    boolean deleteRun() {
        try {
            Files.deleteIfExists(directory.resolve("active_run.json"));
            return true;
        } catch (IOException | SecurityException error) {
            return failed("delete active_run.json", error);
        }
    }

    private <T extends Record> Optional<T> read(String name, Class<T> type) {
        try {
            return Optional.of(SaveCodec.decode(Files.readString(directory.resolve(name)), type));
        } catch (NoSuchFileException missing) {
            return Optional.empty();
        } catch (IOException | RuntimeException error) {
            failed("read " + name, error);
            return Optional.empty();
        }
    }

    private synchronized boolean write(String name, Record data) {
        Path target = directory.resolve(name);
        Path tmp = directory.resolve(name + ".tmp");
        try {
            Files.createDirectories(directory);
            Files.writeString(tmp, SaveCodec.encode(data));
            try {
                Files.move(tmp, target, REPLACE_EXISTING, ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(tmp, target, REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | RuntimeException error) {
            try { Files.deleteIfExists(tmp); } catch (IOException | SecurityException ignored) {}
            return failed("write " + name, error);
        }
    }

    private static boolean failed(String action, Exception error) {
        System.getLogger(SaveStore.class.getName()).log(System.Logger.Level.WARNING,
                "Could not " + action + " (" + error + ")");
        return false;
    }
}
