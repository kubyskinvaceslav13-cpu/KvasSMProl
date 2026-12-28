package ru.kvassmp.rol;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

import org.bukkit.configuration.file.YamlConfiguration;

public class RoleManager {

    private final KvasSMPRolPlugin plugin;
    private final Map<String, RoleDefinition> roles = new LinkedHashMap<>();
    private final Map<UUID, String> overrides = new HashMap<>();
    private final File playersFile;
    private final YamlConfiguration playersConfig;

    public RoleManager(KvasSMPRolPlugin plugin) {
        this.plugin = plugin;
        this.playersFile = new File(plugin.getDataFolder(), "players.yml");
        this.playersConfig = YamlConfiguration.loadConfiguration(playersFile);
        loadRoles();
        loadPlayers();
    }

    public void loadRoles() {
        roles.clear();
        FileConfiguration cfg = plugin.getConfig();
        ConfigurationSection sec = cfg.getConfigurationSection("roles");
        if (sec == null) return;

        for (String id : sec.getKeys(false)) {
            ConfigurationSection r = sec.getConfigurationSection(id);
            if (r == null) continue;
            roles.put(id.toLowerCase(Locale.ROOT), new RoleDefinition(
                    id.toLowerCase(Locale.ROOT),
                    r.getString("tag", "『 Игрок』"),
                    r.getInt("priority", 0),
                    r.getDouble("speed", 0.06),
                    r.getString("permission", "kvassmp.role." + id),
                    r.getStringList("colors")
            ));
        }
    }

    private void loadPlayers() {
        overrides.clear();
        for (String key : playersConfig.getKeys(false)) {
            try {
                overrides.put(UUID.fromString(key), playersConfig.getString(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void setOverride(UUID uuid, String roleId) {
        if (roleId == null) {
            overrides.remove(uuid);
            playersConfig.set(uuid.toString(), null);
        } else {
            String clean = roleId.toLowerCase(Locale.ROOT);
            overrides.put(uuid, clean);
            playersConfig.set(uuid.toString(), clean);
        }
        try {
            playersConfig.save(playersFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить players.yml: " + e.getMessage());
        }
    }

    public RoleDefinition getRole(String id) {
        if (id == null) return null;
        return roles.get(id.toLowerCase(Locale.ROOT));
    }

    public Collection<RoleDefinition> getAllRoles() {
        return roles.values();
    }

    public RoleDefinition resolveRole(Player player) {
        String overrideId = overrides.get(player.getUniqueId());
        if (overrideId != null && roles.containsKey(overrideId)) {
            return roles.get(overrideId);
        }

        RoleDefinition best = null;
        for (RoleDefinition def : roles.values()) {
            if (player.hasPermission(def.permission())) {
                if (best == null || def.priority() > best.priority()) {
                    best = def;
                }
            }
        }
        if (best != null) return best;

        String defId = plugin.getConfig().getString("settings.default-role", "player");
        return roles.getOrDefault(defId, roles.values().stream().findFirst().orElse(null));
    }
}
