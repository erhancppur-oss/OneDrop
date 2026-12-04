package com.maximasoft.onedrop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.maximasoft.onedrop.engine.Drop;
import com.maximasoft.onedrop.engine.LevelDef;
import com.maximasoft.onedrop.engine.Levels;
import com.maximasoft.onedrop.engine.World;

import org.junit.Test;

import java.util.ArrayDeque;

public class LevelsTest {

    /** Every pane is 12 wide, closed by frames, has a start and an exit that can be reached. */
    @Test
    public void allPanesAreWellFormedAndSolvable() {
        for (int c = 1; c <= Levels.PLAYABLE_CHAPTERS; c++) {
            for (int p = 1; p <= Levels.PANES; p++) {
                LevelDef d = Levels.get(c, p);
                assertNotNull("missing " + c + "-" + p, d);
                check(d, c + "-" + p);
            }
        }
    }

    @Test
    public void dailyMazesAreSolvable() {
        for (long s = 1; s < 400; s++) check(Levels.daily(s * 7919L, 0.6f), "daily " + s);
    }

    @Test
    public void relaxIsWellFormed() {
        for (long s = 1; s < 50; s++) {
            LevelDef d = Levels.relax(s);
            for (String row : d.map) assertEquals(12, row.length());
        }
    }

    private static void check(LevelDef d, String name) {
        int w = d.width(), h = d.height();
        assertEquals(name, 12, w);
        int sx = -1, sy = -1;
        boolean exit = false;
        for (int y = 0; y < h; y++) {
            String row = d.map[y];
            assertEquals(name + " row " + y, w, row.length());
            assertEquals(name + " left frame row " + y, '#', row.charAt(0));
            assertEquals(name + " right frame row " + y, '#', row.charAt(w - 1));
            for (int x = 0; x < w; x++) {
                char ch = row.charAt(x);
                if ((y == 0 || y == h - 1)) assertEquals(name + " frame", '#', ch);
                if (ch == 'S') { sx = x; sy = y; }
                if (ch == 'E' || ch == 'P') exit = true;
                assertTrue(name + " bad char " + ch, "#.SEoOdhxtfpgkP ".indexOf(ch) >= 0);
            }
        }
        assertTrue(name + " start", sx >= 0);
        assertTrue(name + " exit", exit);
        // flood fill: fog, gates and dust count as eventually open
        boolean[][] seen = new boolean[h][w];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{sx, sy});
        seen[sy][sx] = true;
        boolean reached = false;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            char ch = d.map[c[1]].charAt(c[0]);
            if (ch == 'E' || ch == 'P') { reached = true; break; }
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] dd : dirs) {
                int nx = c[0] + dd[0], ny = c[1] + dd[1];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h || seen[ny][nx]) continue;
                char n = d.map[ny].charAt(nx);
                if (n == '#' || n == 'k') continue;
                seen[ny][nx] = true;
                q.add(new int[]{nx, ny});
            }
        }
        assertTrue(name + " exit unreachable", reached);
    }

    /** A drop tilted straight down in the first pane must slide, hit the frame and stay inside the glass. */
    @Test
    public void physicsKeepsDropInsideTheGlass() {
        World w = new World(Levels.get(1, 1));
        for (int i = 0; i < 600; i++) w.step(1 / 60f, (i / 120) % 2 == 0 ? 1f : -1f, 1f);
        Drop d = w.drops.get(0);
        assertTrue(d.x > 0 && d.x < 12 && d.y > 0 && d.y < w.H);
        assertTrue(!w.solid((int) d.x, (int) d.y));
    }

    /** Tilting into the screw at speed splits a drop of mass 2. */
    @Test
    public void screwSplitsBigDrop() {
        World w = new World(Levels.get(5, 2));
        for (int i = 0; i < 120 && w.drops.size() == 1; i++) w.step(1 / 60f, 0, 1f);
        assertEquals(2, w.drops.size());
    }

    /** Scripted run through the tutorial pane reaches the gutter. */
    @Test
    public void tutorialCanBeWon() {
        World w = new World(Levels.get(1, 1));
        float[][] plan = {{1, 0}, {0, 1}, {-1, 0}, {0, 1}, {1, 0}, {0, 1}, {-1, 0}, {0, 1}, {-1, 1}};
        for (float[] p : plan) for (int i = 0; i < 90; i++) w.step(1 / 60f, p[0], p[1]);
        assertEquals(World.WON, w.state);
    }
}
