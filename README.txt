Maze Solver
===========
Requires Java 21 (tested).

Compile: javac MazeSolver.java
Run:     java MazeSolver 2000 42

The two required arguments are square maze width (2–10000) and random seed.
Each invocation allocates and generates one maze, solves it once using BFS,
and exits. Large mazes may require additional JVM heap space, for example:
    java -Xmx512m MazeSolver 2000 42

Generation uses randomized depth-first traversal, followed by additional
random wall openings. The same size and seed reproduce the same maze.
Generation time includes cell allocation. GC statistics cover generation
and solving together and are collector-reported totals, not necessarily
stop-the-world pause time. Path length counts moves; cells explored counts
cells removed from the BFS queue, including the goal.

Expected results (size, seed, cells explored, path length):
10, 7, 97, 54
100, 123, 9985, 242
500, 42, 249979, 1314
2000, 42, 3999998, 5110
Execution times and GC statistics vary by machine and JVM configuration.
