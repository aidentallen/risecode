package dev.riserecode.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Rewrites the plain tiles older versions left in one world folder as deflated ones, a little at a time.
 * Only the map IO worker calls step, so it never races a tile write. A marker file ends the work for good.
 */
final class TileCompactor {
    private final Path terrain, marker;
    private Deque<Path> folders;
    private final Deque<Path> files = new ArrayDeque<>();
    private boolean failed;
    private volatile boolean done;

    TileCompactor(Path worldDirectory) { terrain = worldDirectory.resolve("terrain"); marker = terrain.resolve("deflated"); }
    boolean done() { return done; }

    void step(long budgetNanos) throws IOException {
        if (done) { return; }
        long end = System.nanoTime() + budgetNanos;
        if (folders == null) {
            if (!Files.isDirectory(terrain) || Files.exists(marker)) { done = true; return; }
            done = true; // stays set when the folder cannot be listed
            try (var walk = Files.walk(terrain)) { folders = new ArrayDeque<>(walk.filter(Files::isDirectory).toList()); }
            done = false;
        }
        while (System.nanoTime() < end) {
            if (files.isEmpty()) {
                if (folders.isEmpty()) {
                    // A tile that could not be rewritten is tried again next session.
                    if (!failed) { Files.createFile(marker); }
                    done = true; return;
                }
                files.addAll(tiles(folders.removeFirst()));
                continue;
            }
            Path file = files.removeFirst();
            SurfaceTile tile;
            try { if (!SurfaceTile.plain(file)) { continue; } tile = SurfaceTile.read(file); }
            catch (IOException damaged) { continue; }
            try { tile.write(file); } catch (IOException full) { failed = true; }
        }
    }
    private static List<Path> tiles(Path folder) throws IOException {
        try (var list = Files.list(folder)) { return list.filter(path -> path.getFileName().toString().endsWith(".rsm")).toList(); }
    }
}
