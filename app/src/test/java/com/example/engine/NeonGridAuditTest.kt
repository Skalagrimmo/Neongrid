package com.example.engine

import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class NeonGridAuditTest {
    @Test fun terminalCanBeHackedOnlyOnceAndChangesRoundTrip() {
        val level = LevelManager()
        val terminal = GridPos(10,6,1)
        assertEquals(1,level.hackTerminal(terminal))
        assertNull(level.hackTerminal(terminal))
        assertEquals(TileType.FLOOR,level.getLevelMap(1)?.getTile(9,6))
        val restored = LevelManager()
        restored.restoreChanges(level.serializeChanges())
        assertEquals(TileType.FLOOR,restored.getLevelMap(1)?.getTile(10,6))
        assertNull(restored.hackTerminal(terminal))
    }

    @Test fun routeToRoofAfterHacksAndLadders() {
        val level = LevelManager()
        for (terminal in listOf(GridPos(10,6,1),GridPos(21,6,1),GridPos(21,25,1))) {
            assertNotNull(level.hackTerminal(terminal))
        }
        val ai = StealthAiSystem()
        assertTrue(ai.findGridPath(Point3D(2.5f,2.5f,1f),Point3D(4.5f,8.5f,1f),level.getLevelMap(1)).isNotEmpty())
        assertTrue(ai.findGridPath(Point3D(4.5f,8.5f,2f),Point3D(6.5f,6.5f,2f),level.getLevelMap(2)).isNotEmpty())
        assertTrue(ai.findGridPath(Point3D(6.5f,6.5f,3f),Point3D(17.5f,17.5f,3f),level.getLevelMap(3)).isNotEmpty())
    }

    @Test fun blockedDestinationHasNoPath() {
        val map = LevelManager().getLevelMap(1)!!
        val ai = StealthAiSystem()
        assertTrue(ai.findGridPath(Point3D(2.5f,2.5f,1f),Point3D(3.5f,3.5f,1f),map).isEmpty())
        assertFalse(ai.hasLineOfSight(Point3D(2.5f,4.5f,1f),Point3D(4.5f,4.5f,1f),map))
    }

    @Test fun renderMapIsDetached() {
        val level = LevelManager()
        val map = level.getLevelMap(1)!!
        val snapshot = map.detachedCopy()
        level.hackTerminal(GridPos(10,6,1))
        assertEquals(TileType.LASER_GRID,snapshot.getTile(9,6))
        assertEquals(TileType.FLOOR,map.getTile(9,6))
    }
}
