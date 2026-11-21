package cn.zheguang.demo.map;

import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MovementCollisionTest {
    @Test
    void blocksRectangularWallsAndObstacleButAllowsSliding() {
        var wall = MovementCollision.resolve(240, 0, 20, 0, 10, 512, 384, RoomShape.RECTANGLE, List.of(), 16);
        assertEquals(240, wall.x());
        var obstacle = MovementCollision.resolve(-8, 0, 16, 8, 7, 512, 384, RoomShape.RECTANGLE,
                List.of(new RoomTemplate.Obstacle(0, 0, 2, 2)), 16);
        assertEquals(-8, obstacle.x());
        assertEquals(8, obstacle.y());
    }

    @Test
    void circularRoomAndVariableRoomSizesKeepPlayerInside() {
        var circle = MovementCollision.resolve(0, -224, 0, -12, 8, 480, 480, RoomShape.CIRCLE, List.of(), 16);
        assertEquals(-224, circle.y());
        var smallRectangle = MovementCollision.resolve(0, 80, 0, 20, 8, 256, 192, RoomShape.RECTANGLE, List.of(), 16);
        assertEquals(80, smallRectangle.y());
    }
}
