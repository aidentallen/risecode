package dev.riserecode.map;

import com.google.gson.JsonObject;
import dev.riserecode.config.JsonStorage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Filesystem boundary only; MapService owns scheduling, snapshots and acknowledgments. */
final class WaypointFiles {
    private static final int LIMIT = 8 * 1024 * 1024;
    private WaypointFiles() { }

    static JsonObject read(Path path) throws IOException {
        return Files.isRegularFile(path) ? JsonStorage.read(path, LIMIT) : new JsonObject();
    }

    /**
     * Reads the index, or sets a damaged one aside and starts an empty one, so a broken file can neither lose data nor
     * keep the map from working. Numbering continues after the archived death pages, which stay on disk.
     */
    static JsonObject readOrSetAside(Path path) throws IOException {
        try {
            if (Files.isRegularFile(path) && Files.size(path) > LIMIT) { throw new IllegalArgumentException("Waypoint file is larger than " + LIMIT + " bytes"); }
            JsonObject json = read(path); new WaypointStore().load(json); return json;
        } catch (RuntimeException damaged) {
            Path aside = path.resolveSibling("waypoints.damaged-" + System.currentTimeMillis() + ".json");
            Files.move(path, aside);
            dev.riserecode.Client.INSTANCE.getLogger().error("The waypoint file is damaged. It was kept as {} and a new list was started", aside, damaged);
            JsonObject fresh = new JsonObject(); fresh.addProperty("deathPages", nextDeathPage(path.resolveSibling("deaths"))); return fresh;
        }
    }
    private static int nextDeathPage(Path deaths) throws IOException {
        if (!Files.isDirectory(deaths)) { return 0; }
        try (var list = Files.list(deaths)) {
            return list.map(file -> file.getFileName().toString()).filter(name -> name.matches("[0-9]{1,6}\\.json"))
                    .mapToInt(name -> Integer.parseInt(name.substring(0, name.length() - 5)) + 1).max().orElse(0);
        }
    }

    static WaypointStore readDeathPage(Path path) throws IOException {
        var history = new WaypointStore();
        history.load(JsonStorage.read(path, 2 * 1024 * 1024));
        return history;
    }

    static void write(Path path, JsonObject snapshot, Map<Integer, JsonObject> archives) throws IOException {
        // Archive pages precede the index that makes them reachable. Owners acknowledge only
        // after this entire operation succeeds; failures leave their immutable snapshot retained.
        for (var archive : archives.entrySet()) {
            JsonStorage.write(path.getParent().resolve("deaths").resolve(archive.getKey() + ".json"), archive.getValue());
        }
        JsonStorage.write(path, snapshot);
    }
}
