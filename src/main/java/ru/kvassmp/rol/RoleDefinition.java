package ru.kvassmp.rol;

import java.util.List;

public record RoleDefinition(
        String id,
        String tag,
        int priority,
        double speed,
        String permission,
        List<String> colors
) {}
