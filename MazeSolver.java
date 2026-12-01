import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.Set;
import java.util.Stack;
import java.util.Arrays;

/** Generates a square maze and finds a shortest path using breadth-first search. */
public class MazeSolver {
    // Percentage of remaining interior walls opened to create alternative routes.
    static final int EXTRA_OPEN_PERCENT = 10;
    static final byte WALL_NORTH = 1;
    static final byte WALL_EAST  = 2;
    static final byte WALL_SOUTH = 4;
    static final byte WALL_WEST  = 8;
    static final byte ALL_WALLS  = (byte) (WALL_NORTH | WALL_EAST | WALL_SOUTH | WALL_WEST);

    static byte wallMask(Direction direction) {
        return switch (direction) {
            case NORTH -> WALL_NORTH;
            case EAST  -> WALL_EAST;
            case SOUTH -> WALL_SOUTH;
            case WEST  -> WALL_WEST;
        };
    }
    enum Direction {
        NORTH, EAST, SOUTH, WEST;

        Direction opposite() {
            return switch (this) {
                case NORTH -> SOUTH;
                case EAST -> WEST;
                case SOUTH -> NORTH;
                case WEST -> EAST;
            };
        }
    }

    // Path length counts moves, not cells. A length of -1 means no path exists.
    record SearchResult(int cellsExplored, int pathLength) {}

    /** Each cell starts enclosed by four walls. */
    static class Cell {
        final int row;
        final int column;
        boolean northWall = true;
        boolean eastWall = true;
        boolean southWall = true;
        boolean westWall = true;

        Cell(int row, int column) {
            this.row = row;
            this.column = column;
        }

        boolean hasWall(Direction direction) {
            return switch (direction) {
                case NORTH -> northWall;
                case EAST -> eastWall;
                case SOUTH -> southWall;
                case WEST -> westWall;
            };
        }

        void removeWall(Direction direction) {
            switch (direction) {
                case NORTH -> northWall = false;
                case EAST -> eastWall = false;
                case SOUTH -> southWall = false;
                case WEST -> westWall = false;
            }
        }
    }

    /** Stores one Cell object per grid location. Rows increase downward. */
    /** Stores 4 wall bits per cell in a contiguous byte array. */
    static class Maze {
        final int mazeSize;
        final byte[] walls;

        Maze(int mazeSize) {
            this.mazeSize = mazeSize;
            this.walls = new byte[mazeSize * mazeSize];
            Arrays.fill(this.walls, ALL_WALLS);
        }

        /** Return adjacent cell index, or -1 if outside the grid. */
        int neighborIndex(int index, Direction direction) {
            int row = index / mazeSize;
            int col = index % mazeSize;
            switch (direction) {
                case NORTH -> row--;
                case EAST  -> col++;
                case SOUTH -> row++;
                case WEST  -> col--;
            }
            if (row < 0 || row >= mazeSize || col < 0 || col >= mazeSize) {
                return -1;
            }
            return row * mazeSize + col;
        }

        /** Check whether the wall on the given side of a cell is still intact. */
        boolean hasWall(int index, Direction direction) {
            return (walls[index] & wallMask(direction)) != 0;
        }

        /** Clear both sides of a shared wall between adjacent cells. */
        void openPassage(int currentIndex, Direction direction) {
            int neighborIdx = neighborIndex(currentIndex, direction);
            walls[currentIndex] &= (byte) ~wallMask(direction);
            walls[neighborIdx] &= (byte) ~wallMask(direction.opposite());
        }

        void generate(long randomSeed) {
            Random random = new Random(randomSeed);
            carveMaze(random);
            addAlternativeRoutes(random);
        }

        void carveMaze(Random random) {
            int totalCells = mazeSize * mazeSize;
            boolean[] visited = new boolean[totalCells];
            int[] stack = new int[totalCells];
            int stackSize = 0;

            stack[stackSize++] = 0;
            visited[0] = true;

            Direction[] allDirs = Direction.values();
            Direction[] availableDirs = new Direction[4];

            while (stackSize > 0) {
                int currentIdx = stack[stackSize - 1];
                int availableCount = 0;

                for (Direction direction : allDirs) {
                    int nextIdx = neighborIndex(currentIdx, direction);
                    if (nextIdx >= 0 && !visited[nextIdx]) {
                        availableDirs[availableCount++] = direction;
                    }
                }

                if (availableCount == 0) {
                    stackSize--;
                } else {
                    Direction chosenDir = availableDirs[random.nextInt(availableCount)];
                    int nextIdx = neighborIndex(currentIdx, chosenDir);
                    openPassage(currentIdx, chosenDir);
                    visited[nextIdx] = true;
                    stack[stackSize++] = nextIdx;
                }
            }
        }

        void addAlternativeRoutes(Random random) {
            for (int row = 0; row < mazeSize; row++) {
                int rowOffset = row * mazeSize;
                for (int column = 0; column < mazeSize; column++) {
                    int currentIdx = rowOffset + column;
                    if (column + 1 < mazeSize
                            && hasWall(currentIdx, Direction.EAST)
                            && random.nextInt(100) < EXTRA_OPEN_PERCENT) {
                        openPassage(currentIdx, Direction.EAST);
                    }
                    if (row + 1 < mazeSize
                            && hasWall(currentIdx, Direction.SOUTH)
                            && random.nextInt(100) < EXTRA_OPEN_PERCENT) {
                        openPassage(currentIdx, Direction.SOUTH);
                    }
                }
            }
        }

        SearchResult solve() {
            int totalCells = mazeSize * mazeSize;
            int startIdx = 0;
            int goalIdx = totalCells - 1;

            int[] queue = new int[totalCells];
            boolean[] visited = new boolean[totalCells];
            int[] parent = new int[totalCells];
            parent[startIdx] = -1;

            int head = 0;
            int tail = 0;
            queue[tail++] = startIdx;
            visited[startIdx] = true;

            Direction[] directions = Direction.values();
            int cellsExplored = 0;

            while (head < tail) {
                int currentIdx = queue[head++];
                cellsExplored++;
                if (currentIdx == goalIdx) {
                    int pathLength = 0;
                    for (int cur = goalIdx; cur != startIdx; cur = parent[cur]) {
                        pathLength++;
                    }
                    return new SearchResult(cellsExplored, pathLength);
                }

                for (Direction direction : directions) {
                    if (hasWall(currentIdx, direction)) {
                        continue;
                    }
                    int nextIdx = neighborIndex(currentIdx, direction);
                    if (nextIdx >= 0 && !visited[nextIdx]) {
                        visited[nextIdx] = true;
                        parent[nextIdx] = currentIdx;
                        queue[tail++] = nextIdx;
                    }
                }
            }
            return new SearchResult(cellsExplored, -1);
        }
    }

    /** Return cumulative collector-reported GC time in milliseconds. */
    static long getGarbageCollectionTime() {
        long totalValue = 0;
        // The JVM can expose multiple collectors. A negative value means
        // that the statistic is unavailable for that collector.
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (collector.getCollectionTime() >= 0) {
                totalValue += collector.getCollectionTime();
            }
        }
        return totalValue;
    }

    /** Return the cumulative number of reported garbage collections. */
    static long getGarbageCollectionCount() {
        long totalValue = 0;
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (collector.getCollectionCount() >= 0) {
                totalValue += collector.getCollectionCount();
            }
        }
        return totalValue;
    }

    public static void main(String[] arguments) {
        if (arguments.length != 2) {
            System.out.println("Usage: java MazeSolver <maze size> <random seed>");
            return;
        }
        int mazeSize = Integer.parseInt(arguments[0]);
        long randomSeed = Long.parseLong(arguments[1]);
        if (mazeSize < 2 || mazeSize > 10000) {
            throw new IllegalArgumentException("Maze size must be between 2 and 10000.");
        }

        long initialGcTime = getGarbageCollectionTime();
        long initialGcCount = getGarbageCollectionCount();
        long startTime = System.nanoTime();
        Maze maze = new Maze(mazeSize);
        maze.generate(randomSeed);
        long generationEndTime = System.nanoTime();
        SearchResult searchResult = maze.solve();
        long solveEndTime = System.nanoTime();
        long gcTime = getGarbageCollectionTime() - initialGcTime;
        long gcCount = getGarbageCollectionCount() - initialGcCount;

        // Convert nanoseconds to milliseconds. Generation includes cell allocation.
        double generationMilliseconds = (generationEndTime - startTime) / 1_000_000.0;
        double solveMilliseconds = (solveEndTime - generationEndTime) / 1_000_000.0;
        double totalMilliseconds = (solveEndTime - startTime) / 1_000_000.0;
        System.out.printf(Locale.ROOT, "Maze size:        %d x %d%n", mazeSize, mazeSize);
        System.out.printf(Locale.ROOT, "Random seed:      %d%n%n", randomSeed);
        System.out.printf(Locale.ROOT, "Generation time:  %.3f ms%n", generationMilliseconds);
        System.out.printf(Locale.ROOT, "Solving time:     %.3f ms%n", solveMilliseconds);
        System.out.printf(Locale.ROOT, "Total time:       %.3f ms%n%n", totalMilliseconds);
        System.out.printf(Locale.ROOT, "GC time:          %d ms%n", gcTime);
        System.out.printf(Locale.ROOT, "GC collections:   %d%n%n", gcCount);
        System.out.printf(Locale.ROOT, "Cells explored:   %d%n", searchResult.cellsExplored());
        System.out.printf(Locale.ROOT, "Path length:      %d%n", searchResult.pathLength());
    }
}
