package dev.riserecode.map;

import dev.riserecode.config.JsonStorage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.zip.InflaterInputStream;

/** Tile format migration and size, unchanged tiles, and recovery from a damaged waypoint file. */
public final class MapStorageChecks {
    private static int checks;
    private static void check(boolean value, String message) { checks++; if (!value) { throw new AssertionError(message); } }
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("risecode-map-storage-");
        try { tiles(directory.resolve("tiles")); waypoints(directory.resolve("world")); }
        finally { try (var files = Files.walk(directory)) { for (Path path : files.sorted(Comparator.reverseOrder()).toList()) { Files.deleteIfExists(path); } } }
        System.out.println("Map storage checks passed (" + checks + " assertions).");
    }
    private static SurfaceTile tile(int x, int height) {
        short[] blocks = new short[256], heights = new short[256], edges = new short[32]; int[] tints = new int[256], colors = new int[256], detail = new int[4096];
        for (int i = 0; i < 256; i++) { blocks[i] = (short) (i % 3); heights[i] = (short) (height + i % 5); tints[i] = 0x91BD59; colors[i] = 0xFF406030 + i % 3; }
        for (int i = 0; i < 4096; i++) { detail[i] = 0xFF406030 + i % 7; }
        return new SurfaceTile(x, 2, List.of("a", "b", "c"), blocks, heights, tints, new byte[256], colors, detail, edges);
    }
    /** The document version 2 wrote: what version 3 stores after its own version number. */
    private static byte[] plain(byte[] deflated) throws IOException {
        try (var in = new InflaterInputStream(new ByteArrayInputStream(deflated, 4, deflated.length - 4))) { return in.readAllBytes(); }
    }
    private static boolean equal(SurfaceTile a, SurfaceTile b) {
        return a.x() == b.x() && a.z() == b.z() && a.palette().equals(b.palette()) && Arrays.equals(a.blocks(), b.blocks()) && Arrays.equals(a.heights(), b.heights())
                && Arrays.equals(a.tints(), b.tints()) && Arrays.equals(a.colors(), b.colors()) && Arrays.equals(a.detail(), b.detail()) && Arrays.equals(a.edges(), b.edges());
    }
    private static void tiles(Path world) throws Exception {
        Path folder = world.resolve("terrain/overworld/lod0/0_0"), first = folder.resolve("1_2.rsm"), second = folder.resolve("9_2.rsm"), damaged = folder.resolve("5_5.rsm");
        var original = tile(1, 64);
        check(original.write(first) && equal(original, SurfaceTile.read(first)), "a tile round trips");
        byte[] deflated = Files.readAllBytes(first), plain = plain(deflated);
        check(plain.length > 19_000 && deflated.length * 5 < plain.length, "a tile takes under a fifth of its plain size");
        check(!original.write(first) && original.matches(first), "an unchanged tile is not rewritten");
        check(!tile(1, 65).matches(first) && tile(1, 65).write(first) && SurfaceTile.read(first).height(0) == 65, "a changed tile replaces the file");
        Files.write(first, plain); Files.write(second, plain(encoded(world, tile(9, 70)))); Files.write(damaged, new byte[]{0x52, 0x53, 0x4D, 0x32, 1, 2});
        check(SurfaceTile.plain(first) && equal(original, SurfaceTile.read(first)), "a version 2 tile is still readable");
        var compactor = new TileCompactor(world);
        for (int i = 0; i < 1000 && !compactor.done(); i++) { compactor.step(1_000_000); }
        check(compactor.done() && !SurfaceTile.plain(first) && !SurfaceTile.plain(second), "old tiles are deflated");
        check(equal(original, SurfaceTile.read(first)) && SurfaceTile.read(second).height(0) == 70, "deflating keeps the contents");
        check(Files.size(damaged) == 6, "a damaged tile is left alone");
        Files.write(first, plain);
        var again = new TileCompactor(world); again.step(1_000_000_000L);
        check(again.done() && SurfaceTile.plain(first), "a finished folder is not searched again");
        var empty = new TileCompactor(world.resolve("missing")); empty.step(1_000_000); check(empty.done(), "a world without terrain needs no work");
    }
    private static byte[] encoded(Path world, SurfaceTile tile) throws IOException { Path file = world.resolve("sample.rsm"); tile.write(file); return Files.readAllBytes(file); }

    private static void waypoints(Path world) throws Exception {
        Path index = world.resolve("waypoints.json");
        check(WaypointFiles.readOrSetAside(index).isEmpty(), "a missing file is an empty list");
        var store = new WaypointStore(); store.add("Base", 1, 64, 2, "minecraft:overworld"); JsonStorage.write(index, store.snapshot());
        var loaded = new WaypointStore(); loaded.load(WaypointFiles.readOrSetAside(index)); check(loaded.all().equals(store.all()), "a good file is read unchanged");
        JsonStorage.write(world.resolve("deaths/0.json"), WaypointStore.document(List.of())); JsonStorage.write(world.resolve("deaths/3.json"), WaypointStore.document(List.of()));
        for (String broken : List.of("{\"waypoints\": [", "[]", "{\"waypoints\": [{\"id\": 4}]}")) {
            Files.writeString(index, broken);
            var fresh = new WaypointStore(); fresh.load(WaypointFiles.readOrSetAside(index));
            check(fresh.all().isEmpty() && !Files.exists(index), "a damaged file no longer blocks loading: " + broken);
            check(fresh.archivePages() == 4, "new death pages do not overwrite archived ones");
            try (var files = Files.list(world)) {
                Path aside = files.filter(file -> file.getFileName().toString().startsWith("waypoints.damaged-")).findFirst().orElseThrow();
                check(Files.readString(aside).equals(broken), "the damaged file is kept"); Files.delete(aside);
            }
        }
    }
}
