package com.example.game

object TowerLevels {

    fun buildFloor(index: Int): FloorDefinition = when (index) {
        0 -> buildFloor2Bedrooms()
        1 -> buildFloor1LivingKitchen()
        else -> buildBasement()
    }

    /**
     * Piso 2 · Dormitorios (Tutorial de sigilo)
     * Spacious bedroom + connecting hallway + stairs down to Piso 1.
     */
    private fun buildFloor2Bedrooms(): FloorDefinition {
        val rows = listOf(
            "##############",
            "#............#",
            "#..#..#..##..#",
            "#..#..#......#",
            "#..#..###..#.#",
            "#............#",
            "#..###..###..#",
            "#............#",
            "##############",
        )
        return FloorDefinition(
            index = 0,
            isConcrete = false,
            width = rows[0].length,
            height = rows.size,
            rows = rows,
            spawnPos = Vec2(1.6f, 1.8f),
            spawnYaw = 0f,
            elenaStart = Vec2(11.6f, 5.5f),
            elenaPatrol = listOf(
                Vec2(11.6f, 5.5f),
                Vec2(6.5f, 5.5f),
                Vec2(2.2f, 5.5f),
                Vec2(4.6f, 3.2f),
                Vec2(7.6f, 3.2f),
                Vec2(11.6f, 3.2f),
                Vec2(11.6f, 7.2f),
                Vec2(2.2f, 7.2f),
            ),
            props = listOf(
                FloorProp("bed_1", PropKind.BED_HIDE, 2.0f, 1.25f, "Esconderse bajo la cama"),
                FloorProp("closet_1", PropKind.CLOSET_HIDE, 5.2f, 1.25f, "Entrar al clóset"),
                FloorProp("stairs_hide_2", PropKind.STAIRS_HIDE, 9.5f, 1.25f, "Bajo las escaleras"),
                FloorProp("slippers", PropKind.ITEM_SLIPPERS, 4.4f, 4.5f, "Pantuflas suaves"),
                FloorProp("stairs_down_2", PropKind.STAIRS_DOWN, 12.2f, 7.2f, "Bajar al Piso 1"),
            ),
            lamps = listOf(
                CeilingLamp(2.4f, 2.4f, 0.3f, 0.95f),
                CeilingLamp(7.0f, 5.5f, 1.7f, 1.05f),
                CeilingLamp(11.8f, 3.2f, 3.1f, 0.88f),
                CeilingLamp(12.2f, 7.2f, 4.5f, 1.0f),
            ),
            wallBaseTint = 0xFF3E3A2F.toInt(),
        )
    }

    /**
     * Piso 1 · Sala / Cocina
     * Features creaky floorboards ('C'), light breaker switch, dark coat,
     * basement key, locked basement door ('D'), and stairs to basement.
     */
    private fun buildFloor1LivingKitchen(): FloorDefinition {
        val rows = listOf(
            "################",
            "#..............#",
            "#..#..C..#..#..#",
            "#..#..C..#..#..#",
            "#..CCCC..C.....#",
            "#..##..##..##..#",
            "#..C........C..#",
            "#..#..####..#..#",
            "#...........D..#",
            "################",
        )
        return FloorDefinition(
            index = 1,
            isConcrete = false,
            width = rows[0].length,
            height = rows.size,
            rows = rows,
            spawnPos = Vec2(1.7f, 1.6f),
            spawnYaw = 0f,
            elenaStart = Vec2(10.5f, 6.5f),
            elenaPatrol = listOf(
                Vec2(10.5f, 6.5f),
                Vec2(5.2f, 6.5f),
                Vec2(1.8f, 6.5f),
                Vec2(1.8f, 4.3f),
                Vec2(6.5f, 4.3f),
                Vec2(11.5f, 4.3f),
                Vec2(14.1f, 2.0f),
                Vec2(14.1f, 6.5f),
                Vec2(6.5f, 1.6f),
            ),
            props = listOf(
                FloorProp("table_1", PropKind.TABLE_HIDE, 4.8f, 1.4f, "Bajo la mesa"),
                FloorProp("cabinet_1", PropKind.CABINET_HIDE, 8.2f, 1.35f, "Alacena de cocina"),
                FloorProp("closet_2", PropKind.CLOSET_HIDE, 11.4f, 1.35f, "Clóset del pasillo"),
                FloorProp("stairs_hide_1", PropKind.STAIRS_HIDE, 1.8f, 8.2f, "Bajo la escalera"),
                FloorProp("coat", PropKind.ITEM_COAT, 1.8f, 4.2f, "Abrigo oscuro"),
                FloorProp("switch_1", PropKind.LIGHT_SWITCH, 7.6f, 4.2f, "Interruptor de luz"),
                FloorProp("key_basement", PropKind.ITEM_KEY, 14.2f, 1.6f, "Llave del sótano"),
                FloorProp("door_basement", PropKind.BASEMENT_DOOR, 11.8f, 8.5f, "Puerta del sótano"),
                FloorProp("stairs_down_1", PropKind.STAIRS_DOWN, 14.1f, 8.5f, "Bajar al Sótano"),
            ),
            lamps = listOf(
                CeilingLamp(2.0f, 1.8f, 0.5f, 0.92f),
                CeilingLamp(6.5f, 3.8f, 2.1f, 1.0f),
                CeilingLamp(11.8f, 4.2f, 3.6f, 0.85f),
                CeilingLamp(14.2f, 1.8f, 5.2f, 1.05f),
                CeilingLamp(8.2f, 6.5f, 6.0f, 0.9f),
                CeilingLamp(13.8f, 8.5f, 7.1f, 1.05f),
            ),
            wallBaseTint = 0xFF3A3229.toInt(),
        )
    }

    /**
     * Sótano · Clímax
     * Concrete narrow corridor with one flickering central bulb, washer hide spot,
     * shelf alcove, and the glowing Mirror at the far end.
     */
    private fun buildBasement(): FloorDefinition {
        val rows = listOf(
            "##############",
            "#............#",
            "#..###..###..#",
            "#............#",
            "#..#..##..#..#",
            "#............#",
            "##############",
        )
        return FloorDefinition(
            index = 2,
            isConcrete = true,
            width = rows[0].length,
            height = rows.size,
            rows = rows,
            spawnPos = Vec2(1.6f, 3.5f),
            spawnYaw = 0f,
            elenaStart = Vec2(9.2f, 1.6f),
            elenaPatrol = listOf(
                Vec2(9.2f, 1.6f),
                Vec2(4.2f, 1.6f),
                Vec2(4.2f, 5.5f),
                Vec2(10.8f, 5.5f),
                Vec2(10.8f, 3.5f),
            ),
            props = listOf(
                FloorProp("washer", PropKind.WASHER_HIDE, 4.2f, 1.35f, "Esconderse tras la lavadora"),
                FloorProp("cabinet_b", PropKind.CABINET_HIDE, 6.5f, 5.65f, "Detrás del estante"),
                FloorProp("mirror_goal", PropKind.MIRROR_GOAL, 12.45f, 3.5f, "Mirar el espejo"),
            ),
            lamps = listOf(
                CeilingLamp(2.0f, 3.5f, 0.8f, 0.65f),
                CeilingLamp(7.0f, 3.5f, 2.4f, 1.15f),
                CeilingLamp(12.2f, 3.5f, 4.2f, 1.0f),
            ),
            wallBaseTint = 0xFF2E3130.toInt(),
        )
    }
}
