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

    /** Each window: two story panes, a bonus, the third story pane and a challenge; Pip is always the very last pane. */
    @Test
    public void slotsAreInTheRightOrder() {
        for (int c = 1; c <= Levels.PLAYABLE_CHAPTERS; c++) {
            assertTrue(Levels.get(c, Levels.BONUS_SLOT).goal != LevelDef.GOAL_NONE);
            int challenges = 0;
            for (int p = 1; p <= Levels.PANES; p++) {
                LevelDef d = Levels.get(c, p);
                if (d.challenge) { challenges++; assertTrue(Levels.isChallenge(c, p)); }
                if (p != Levels.BONUS_SLOT) assertEquals(LevelDef.GOAL_NONE, d.goal);
            }
            assertEquals(1, challenges);
        }
        boolean pipLast = false;
        for (String row : Levels.get(7, Levels.PANES).map) pipLast |= row.indexOf('P') >= 0;
        assertTrue(pipLast);
        assertEquals(35, Story.FINALE);
        assertEquals("★", Levels.label(3));
        assertEquals("4", Levels.label(5));
    }

    /** Golden drops count, new ones keep appearing, and the clock ends the party. */
    @Test
    public void bonusScoresSpawnsAndTimesOut() {
        World w = new World(Levels.get(1, Levels.BONUS_SLOT));
        int golden = 0;
        for (World.Pickup p : w.pickups) if (p.gold) golden++;
        assertTrue(golden > 0);
        // put the drop on a golden drop: it scores
        World.Pickup g = null;
        for (World.Pickup p : w.pickups) if (p.gold) { g = p; break; }
        w.drops.get(0).x = g.x;
        w.drops.get(0).y = g.y;
        w.step(1 / 60f, 0, 0);
        assertEquals(1, w.score);
        // sit still until the end: more drops fall, then time is up
        for (int i = 0; i < 70 * 60 && w.state == World.PLAYING; i++) w.step(1 / 60f, 0, 0);
        assertEquals(World.LOST, w.state);
        assertEquals(World.LOST_TIME, w.lostReason);
        int alive = 0;
        for (World.Pickup p : w.pickups) if (p.alive && p.gold) alive++;
        assertTrue(alive >= 3);
    }

    /** Growing to the target wins a grow party. */
    @Test
    public void growPartyIsWonBySize() {
        World w = new World(Levels.get(2, Levels.BONUS_SLOT));
        w.drops.get(0).mass = 3.6f;
        w.step(1 / 60f, 0, 0);
        assertEquals(World.WON, w.state);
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
                assertTrue(name + " bad char " + ch, "#.SEoOdhxtfpgkP* ".indexOf(ch) >= 0);
            }
        }
        assertTrue(name + " start", sx >= 0);
        if (d.goal != LevelDef.GOAL_NONE) {
            // bonus panes: no exit, a reachable goal and a clock
            assertTrue(name + " no exit in a bonus", !exit);
            assertTrue(name + " timer", d.timeLimit >= 30);
            assertTrue(name + " target", d.goalTarget > 1 && (d.goal != LevelDef.GOAL_GROW || d.goalTarget < Drop.MAX_MASS));
            return;
        }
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
