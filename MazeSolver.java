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

/** Generates a square maze and finds a shortest path using breadth-first search. */
public class MazeSolver {
    // Percentage of remaining interior walls opened to create alternative routes.
    static final int EXTRA_OPEN_PERCENT = 10;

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
    static class Maze {
        final int mazeSize;
        final Cell[][] cells;

        Maze(int mazeSize) {
            this.mazeSize = mazeSize;
            cells = new Cell[mazeSize][mazeSize];
            for (int row = 0; row < mazeSize; row++) {
                for (int column = 0; column < mazeSize; column++) {
                    cells[row][column] = new Cell(row, column);
                }
            }
        }

        /** Return the adjacent cell, or null at the boundary, regardless of walls. */
        Cell getNeighbor(Cell currentCell, Direction direction) {
            int neighborRow = currentCell.row;
            int neighborColumn = currentCell.column;
            switch (direction) {
                case NORTH -> neighborRow--;
                case EAST -> neighborColumn++;
                case SOUTH -> neighborRow++;
                case WEST -> neighborColumn--;
            }
            if (neighborRow < 0 || neighborRow >= mazeSize
                    || neighborColumn < 0 || neighborColumn >= mazeSize) {
                return null;
            }
            return cells[neighborRow][neighborColumn];
        }

        /** Remove both sides of a shared wall between adjacent cells. */
        void openPassage(Cell currentCell, Direction direction) {
            Cell neighborCell = getNeighbor(currentCell, direction);
            currentCell.removeWall(direction);
            neighborCell.removeWall(direction.opposite());
        }

        /** Generate passages in a newly constructed, fully walled maze. */
        void generate(long randomSeed) {
            Random random = new Random(randomSeed);
            carveMaze(random);
            addAlternativeRoutes(random);
        }

        /** Randomized depth-first traversal connects every cell to the maze. */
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
                int row = currentIdx / mazeSize;
                int col = currentIdx % mazeSize;
                Cell currentCell = cells[row][col];

                int availableCount = 0;
                for (Direction direction : allDirs) {
                    int nRow = row;
                    int nCol = col;
                    switch (direction) {
                        case NORTH -> nRow--;
                        case EAST -> nCol++;
                        case SOUTH -> nRow++;
                        case WEST -> nCol--;
                    }
                    if (nRow >= 0 && nRow < mazeSize && nCol >= 0 && nCol < mazeSize) {
                        int nextIdx = nRow * mazeSize + nCol;
                        if (!visited[nextIdx]) {
                            availableDirs[availableCount++] = direction;
                        }
                    }
                }

                if (availableCount == 0) {
                    stackSize--;
                } else {
                    Direction chosenDir = availableDirs[random.nextInt(availableCount)];
                    openPassage(currentCell, chosenDir);
                    int nRow = row;
                    int nCol = col;
                    switch (chosenDir) {
                        case NORTH -> nRow--;
                        case EAST -> nCol++;
                        case SOUTH -> nRow++;
                        case WEST -> nCol--;
                    }
                    int nextIdx = nRow * mazeSize + nCol;
                    visited[nextIdx] = true;
                    stack[stackSize++] = nextIdx;
                }
            }
        }

        void addAlternativeRoutes(Random random) {
            for (int row = 0; row < mazeSize; row++) {
                for (int column = 0; column < mazeSize; column++) {
                    Cell currentCell = cells[row][column];
                    if (column + 1 < mazeSize
                            && currentCell.hasWall(Direction.EAST)
                            && random.nextInt(100) < EXTRA_OPEN_PERCENT) {
                        openPassage(currentCell, Direction.EAST);
                    }
                    if (row + 1 < mazeSize
                            && currentCell.hasWall(Direction.SOUTH)
                            && random.nextInt(100) < EXTRA_OPEN_PERCENT) {
                        openPassage(currentCell, Direction.SOUTH);
                    }
                }
            }
        }
        /** Collect adjacent cells accessible through open passages. */
        List<Cell> findReachableNeighbors(Cell currentCell) {
            List<Cell> reachableNeighbors = new ArrayList<>();
            for (Direction direction : Direction.values()) {
                Cell neighborCell = getNeighbor(currentCell, direction);
                if (neighborCell != null && !currentCell.hasWall(direction)) {
                    reachableNeighbors.add(neighborCell);
                }
            }
            return reachableNeighbors;
        }

        /** BFS visits cells in increasing distance from the start. */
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

                int row = currentIdx / mazeSize;
                int col = currentIdx % mazeSize;
                Cell currentCell = cells[row][col];

                for (Direction direction : directions) {
                    if (currentCell.hasWall(direction)) {
                        continue;
                    }
                    int nRow = row;
                    int nCol = col;
                    switch (direction) {
                        case NORTH -> nRow--;
                        case EAST -> nCol++;
                        case SOUTH -> nRow++;
                        case WEST -> nCol--;
                    }
                    if (nRow < 0 || nRow >= mazeSize || nCol < 0 || nCol >= mazeSize) {
                        continue;
                    }
                    int nextIdx = nRow * mazeSize + nCol;
                    if (!visited[nextIdx]) {
                        visited[nextIdx] = true;
                        parent[nextIdx] = currentIdx;
                        queue[tail++] = nextIdx;
                    }
                }
            }
            return new SearchResult(cellsExplored, -1);
        }

        /** Follow predecessor links backward and count the moves in the path. */
        int reconstructPath(Cell startCell, Cell goalCell, Map<Cell, Cell> predecessors) {
            int pathLength = 0;
            Cell pathCell = goalCell;
            while (pathCell != startCell) {
                pathCell = predecessors.get(pathCell);
                pathLength++;
            }
            return pathLength;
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
