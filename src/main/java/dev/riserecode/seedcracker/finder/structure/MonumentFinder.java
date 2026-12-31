// Derived from SeedCrackerX 2.16.1 (MIT), commit b72a829f768967fa737a4f1f63b32e37b9619152.
// Copyright (c) 2020 KaptainWutax; SeedCrackerX contributors. See licenses/seedcracker.
package dev.riserecode.seedcracker.finder.structure;

import com.seedfinding.mcfeature.structure.RegionStructure;
import dev.riserecode.seedcracker.Features;
import dev.riserecode.seedcracker.SeedCracker;
import dev.riserecode.seedcracker.cracker.DataAddedEvent;
import dev.riserecode.seedcracker.finder.Finder;
import dev.riserecode.seedcracker.render.Cuboid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MonumentFinder extends Finder {

    protected static List<BlockPos> SEARCH_POSITIONS;
    protected final Vec3i size = new Vec3i(8, 5, 8);
    protected List<PieceFinder> finders = new ArrayList<>();

    public MonumentFinder(Level world, ChunkPos chunkPos) {
        super(world, chunkPos);

        PieceFinder finder = new PieceFinder(world, chunkPos, Direction.NORTH, size);

        finder.searchPositions = SEARCH_POSITIONS;

        buildStructure(finder);
        this.finders.add(finder);
    }

    public static void reloadSearchPositions() {
        SEARCH_POSITIONS = buildSearchPositions(CHUNK_POSITIONS, pos -> pos.getY() != 56);
    }

    public static List<Finder> create(Level world, ChunkPos chunkPos) {
        List<Finder> finders = new ArrayList<>();
        finders.add(new MonumentFinder(world, chunkPos));
        finders.add(new MonumentFinder(world, new ChunkPos(chunkPos.x() - 1, chunkPos.z())));
        finders.add(new MonumentFinder(world, new ChunkPos(chunkPos.x(), chunkPos.z() - 1)));
        finders.add(new MonumentFinder(world, new ChunkPos(chunkPos.x() - 1, chunkPos.z() - 1)));
        return finders;
    }

    @Override
    public List<BlockPos> findInChunk() {
        // A monument only generates where the biomes around it are ocean or river, so other chunks need no scan.
        var biome = this.world.getNoiseBiome((this.chunkPos.x() << 2) + 2, 63 >> 2, (this.chunkPos.z() << 2) + 2);
        if (!biome.is(BiomeTags.REQUIRED_OCEAN_MONUMENT_SURROUNDING)) return new ArrayList<>();
        Map<PieceFinder, List<BlockPos>> result = this.findInChunkPieces();
        List<BlockPos> combinedResult = new ArrayList<>();

        result.forEach((pieceFinder, positions) -> {
            positions.removeIf(pos -> {
                //Figure this out, it's not a trivial task.
                return false;
            });

            combinedResult.addAll(positions);

            positions.forEach(pos -> {
                ChunkPos monumentStart = new ChunkPos(this.chunkPos.x() + 1, this.chunkPos.z() + 1);
                RegionStructure.Data<?> data = Features.MONUMENT.at(monumentStart.x(), monumentStart.z());

                if (SeedCracker.get().getDataStorage().observeForOutline(data, DataAddedEvent.POKE_STRUCTURES)) {
                    this.cuboids.add(new Cuboid(pos, pieceFinder.getLayout(), ARGB.color(0, 0, 255)));
                    this.cuboids.add(new Cuboid(monumentStart.getWorldPosition().offset(0, pos.getY(), 0), ARGB.color(0, 0, 255)));
                }
            });
        });

        return combinedResult;
    }

    public Map<PieceFinder, List<BlockPos>> findInChunkPieces() {
        Map<PieceFinder, List<BlockPos>> result = new HashMap<>();

        this.finders.forEach(pieceFinder -> {
            result.put(pieceFinder, pieceFinder.findInChunk());
        });

        return result;
    }

    @Override
    public boolean isValidDimension(DimensionType dimension) {
        return this.isOverworld(dimension);
    }

    public void buildStructure(PieceFinder finder) {
        BlockState prismarine = Blocks.PRISMARINE.defaultBlockState();
        BlockState prismarineBricks = Blocks.PRISMARINE_BRICKS.defaultBlockState();
        BlockState darkPrismarine = Blocks.DARK_PRISMARINE.defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();

        //4 bottom pillars.
        for (int i = 0; i < 4; i++) {
            int x = i >= 2 ? 7 : 0;
            int z = i % 2 == 0 ? 0 : 7;

            for (int y = 0; y < 3; y++) {
                finder.addBlock(prismarineBricks, x, y, z);
            }
        }

        //First bend.
        for (int i = 0; i < 4; i++) {
            int x = i >= 2 ? 6 : 1;
            int z = i % 2 == 0 ? 1 : 6;
            finder.addBlock(prismarineBricks, x, 3, z);
        }

        //Prismarine ring.
        for (int x = 2; x <= 5; x++) {
            for (int z = 2; z <= 5; z++) {
                if (x == 2 || x == 5 || z == 2 || z == 5) {
                    finder.addBlock(prismarine, x, 4, z);
                }
            }
        }

        //Second bend.
        for (int i = 0; i < 4; i++) {
            int x = i >= 2 ? 5 : 2;
            int z = i % 2 == 0 ? 2 : 5;
            finder.addBlock(prismarineBricks, x, 4, z);
            finder.addBlock(seaLantern, x, 3, z);
        }
    }

}
